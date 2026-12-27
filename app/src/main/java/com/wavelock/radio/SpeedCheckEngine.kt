package com.wavelock.radio

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SpeedTestPhase {
    IDLE,
    PINGING,
    DOWNLOADING,
    DONE
}

data class SpeedTestProgress(
    val phase: SpeedTestPhase,
    val progress: Float,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val liveMbps: Double? = null,
    val samples: List<Double> = emptyList()
)

data class SpeedCheckResult(
    val downloadMbps: Double,
    val pingMs: Int,
    val jitterMs: Int,
    val bandCode: String?,
    val samples: List<Double> = emptyList()
)

/**
 * Accurate real-time mobile speed & gaming ping/jitter engine using:
 *  - 6 lightweight HTTP 204 latency probes (discarding 1st cold DNS/TLS probe) for true Ping + Jitter.
 *  - 4 parallel HTTP download streams against Cloudflare's global edge CDN (with fallbacks)
 *    to saturate 4G LTE / 5G pipes quickly, discarding the initial 500ms TCP slow-start warmup
 *    and computing true 700ms sliding-window live Mbps every 100ms.
 */
object SpeedCheckEngine {

    private val PING_URLS = listOf(
        "https://speed.cloudflare.com/__down?bytes=0",
        "https://connectivitycheck.gstatic.com/generate_204"
    )
    private val STREAM_ENDPOINTS = listOf(
        "https://speed.cloudflare.com/__down?bytes=25000000",
        "https://dl.google.com/android/repository/repository2-1.xml"
    )
    private const val PARALLEL_STREAMS = 4
    private const val WARMUP_MS = 550L
    private const val MEASURE_DURATION_MS = 5000L
    private const val MAX_TOTAL_BYTES = 26L * 1024L * 1024L // Hard 26 MB safety cap for mobile data
    private const val WINDOW_MS = 700L

    suspend fun runQuickTest(
        bandCode: String?,
        onUpdate: (SpeedTestProgress) -> Unit
    ): SpeedCheckResult? = withContext(Dispatchers.IO) {
        onUpdate(SpeedTestProgress(SpeedTestPhase.PINGING, 0.04f))

        // 1. Measure accurate ping & jitter (6 probes, drop first cold DNS/TLS warmup)
        val activePingUrl = resolveReachablePingUrl() ?: return@withContext null
        val pings = ArrayList<Int>(6)
        for (i in 0 until 6) {
            val ms = probeSinglePing(activePingUrl)
            if (ms != null) pings.add(ms)
            val previewPing = if (pings.size >= 2) {
                pings.drop(1).average().roundToInt()
            } else {
                pings.firstOrNull()
            }
            onUpdate(
                SpeedTestProgress(
                    phase = SpeedTestPhase.PINGING,
                    progress = 0.06f + (i + 1) * 0.035f,
                    pingMs = previewPing
                )
            )
        }
        if (pings.isEmpty()) return@withContext null

        val steadyPings = if (pings.size >= 3) pings.drop(1) else pings
        val sortedPings = steadyPings.sorted()
        // Use trimmed average / median-weighted mean for accurate gaming ping
        val avgPing = if (sortedPings.size >= 4) {
            sortedPings.subList(0, sortedPings.size - 1).average().roundToInt().coerceAtLeast(1)
        } else {
            sortedPings.average().roundToInt().coerceAtLeast(1)
        }
        val jitter = if (steadyPings.size >= 2) {
            val diffs = (1 until steadyPings.size).map { abs(steadyPings[it] - steadyPings[it - 1]) }
            diffs.average().roundToInt().coerceAtLeast(0)
        } else {
            0
        }

        onUpdate(
            SpeedTestProgress(
                phase = SpeedTestPhase.DOWNLOADING,
                progress = 0.28f,
                pingMs = avgPing,
                jitterMs = jitter,
                liveMbps = 0.0
            )
        )

        // 2. Multi-stream real-time sliding-window download measurement
        val downloadOutcome = runMultiStreamDownload(
            avgPing = avgPing,
            jitter = jitter,
            onUpdate = onUpdate
        ) ?: return@withContext null

        val (finalMbps, liveSamples) = downloadOutcome
        val roundedFinal = (finalMbps * 10.0).roundToInt() / 10.0

        onUpdate(
            SpeedTestProgress(
                phase = SpeedTestPhase.DONE,
                progress = 1.0f,
                pingMs = avgPing,
                jitterMs = jitter,
                liveMbps = roundedFinal,
                samples = liveSamples
            )
        )

        SpeedCheckResult(
            downloadMbps = roundedFinal,
            pingMs = avgPing,
            jitterMs = jitter,
            bandCode = bandCode,
            samples = liveSamples
        )
    }

    private fun resolveReachablePingUrl(): String? {
        for (url in PING_URLS) {
            if (probeSinglePing(url) != null) return url
        }
        return null
    }

    private fun probeSinglePing(urlStr: String): Int? {
        var conn: HttpURLConnection? = null
        return try {
            val t0 = SystemClock.elapsedRealtime()
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                requestMethod = "HEAD"
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Connection", "close")
            }
            val code = conn.responseCode
            val dt = (SystemClock.elapsedRealtime() - t0).toInt()
            if (code in 200..399 && dt in 1..4000) dt else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun runMultiStreamDownload(
        avgPing: Int,
        jitter: Int,
        onUpdate: (SpeedTestProgress) -> Unit
    ): Pair<Double, List<Double>>? = coroutineScope {
        for (endpoint in STREAM_ENDPOINTS) {
            val totalBytes = AtomicLong(0L)
            val stopFlag = AtomicBoolean(false)
            val firstByteAt = AtomicLong(0L)
            val samples = ArrayList<Double>(48)
            val historyPoints = ArrayDeque<Pair<Long, Long>>() // (timestampMs, cumulativeBytes)

            val startWall = SystemClock.elapsedRealtime()
            var steadyStartMs = 0L
            var steadyStartBytes = 0L

            // Launch 4 parallel streams to saturate LTE / 5G capacity accurately
            val workers = (0 until PARALLEL_STREAMS).map { workerIdx ->
                async(Dispatchers.IO) {
                    downloadStreamLoop(
                        endpoint = "$endpoint&r=${startWall}_$workerIdx",
                        totalBytes = totalBytes,
                        firstByteAt = firstByteAt,
                        stopFlag = stopFlag
                    )
                }
            }

            // Live 100ms sampler emitting smooth real-time sliding-window Mbps
            val samplerJob = launch(Dispatchers.IO) {
                while (isActive && !stopFlag.get()) {
                    delay(100L)
                    val now = SystemClock.elapsedRealtime()
                    val first = firstByteAt.get()
                    val currentBytes = totalBytes.get()
                    val wallElapsed = now - startWall

                    if (first > 0L) {
                        val sinceFirst = now - first
                        if (steadyStartMs == 0L && sinceFirst >= WARMUP_MS) {
                            steadyStartMs = now
                            steadyStartBytes = currentBytes
                        }

                        historyPoints.addLast(now to currentBytes)
                        while (historyPoints.size > 2 && now - historyPoints.first().first > WINDOW_MS) {
                            historyPoints.removeFirst()
                        }

                        val oldest = historyPoints.firstOrNull()
                        val liveMbps = if (oldest != null && now - oldest.first >= 120L) {
                            val dBytes = (currentBytes - oldest.second).coerceAtLeast(0L)
                            val dMs = (now - oldest.first).coerceAtLeast(1L)
                            ((dBytes * 8.0) / (dMs * 1000.0))
                        } else if (sinceFirst >= 80L) {
                            ((currentBytes * 8.0) / (sinceFirst * 1000.0))
                        } else {
                            0.0
                        }

                        val roundedLive = (liveMbps * 10.0).roundToInt() / 10.0
                        if (roundedLive > 0.0 || samples.isNotEmpty()) {
                            samples.add(roundedLive)
                        }

                        val progressFrac = (sinceFirst.toFloat() / (WARMUP_MS + MEASURE_DURATION_MS).toFloat())
                            .coerceIn(0f, 1f)
                        onUpdate(
                            SpeedTestProgress(
                                phase = SpeedTestPhase.DOWNLOADING,
                                progress = 0.28f + progressFrac * 0.70f,
                                pingMs = avgPing,
                                jitterMs = jitter,
                                liveMbps = roundedLive,
                                samples = samples.toList()
                            )
                        )

                        if (sinceFirst >= WARMUP_MS + MEASURE_DURATION_MS || currentBytes >= MAX_TOTAL_BYTES) {
                            stopFlag.set(true)
                        }
                    } else if (wallElapsed >= 4500L) {
                        // Endpoint unreachable within 4.5s -> abort to try fallback
                        stopFlag.set(true)
                    }
                }
            }

            workers.awaitAll()
            stopFlag.set(true)
            samplerJob.cancel()

            val endMs = SystemClock.elapsedRealtime()
            val finalBytes = totalBytes.get()
            if (finalBytes >= 16_384L) {
                val accurateMbps = if (steadyStartMs > 0L && endMs - steadyStartMs >= 500L) {
                    val steadyBytes = (finalBytes - steadyStartBytes).coerceAtLeast(0L)
                    val steadyMs = (endMs - steadyStartMs).coerceAtLeast(1L)
                    (steadyBytes * 8.0) / (steadyMs * 1000.0)
                } else {
                    val baseStart = firstByteAt.get().takeIf { it > 0L } ?: startWall
                    val elapsed = (endMs - baseStart).coerceAtLeast(1L)
                    (finalBytes * 8.0) / (elapsed * 1000.0)
                }
                val rounded = (accurateMbps * 10.0).roundToInt() / 10.0
                if (samples.isEmpty() || samples.last() != rounded) {
                    samples.add(rounded)
                }
                return@coroutineScope accurateMbps to samples.toList()
            }
        }
        null
    }

    private fun downloadStreamLoop(
        endpoint: String,
        totalBytes: AtomicLong,
        firstByteAt: AtomicLong,
        stopFlag: AtomicBoolean
    ) {
        val cleanUrl = if (endpoint.contains("?")) endpoint else endpoint.replace("&r=", "?r=")
        while (!stopFlag.get()) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3500
                    requestMethod = "GET"
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("Accept-Encoding", "identity")
                }
                if (conn.responseCode !in 200..299) break
                val buffer = ByteArray(32 * 1024)
                conn.inputStream.use { stream ->
                    while (!stopFlag.get()) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        firstByteAt.compareAndSet(0L, SystemClock.elapsedRealtime())
                        val acc = totalBytes.addAndGet(read.toLong())
                        if (acc >= MAX_TOTAL_BYTES) {
                            stopFlag.set(true)
                            break
                        }
                    }
                }
            } catch (_: Exception) {
                break
            } finally {
                conn?.disconnect()
            }
        }
    }
}
