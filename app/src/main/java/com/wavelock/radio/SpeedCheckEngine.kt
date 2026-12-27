package com.wavelock.radio

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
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
 * Lightweight 4-second mobile speed & gaming ping/jitter tester (< 5 MB cap)
 * emitting real-time phase updates, instant ping/jitter lock-in, and streaming
 * throughput samples for WaveLock's radial speedometer gauge.
 */
object SpeedCheckEngine {

    private const val PING_URL = "https://connectivitycheck.gstatic.com/generate_204"
    private val DOWNLOAD_URLS = listOf(
        "https://speed.cloudflare.com/__down?bytes=5000000",
        "https://dl.google.com/android/repository/repository2-1.xml"
    )
    private const val MAX_DOWNLOAD_MS = 3200L

    suspend fun runQuickTest(
        bandCode: String?,
        onUpdate: (SpeedTestProgress) -> Unit
    ): SpeedCheckResult? = withContext(Dispatchers.IO) {
        onUpdate(SpeedTestProgress(SpeedTestPhase.PINGING, 0.06f))

        // 1. Measure gaming ping & jitter (4 lightweight HTTP 204 probes)
        val pings = ArrayList<Int>(4)
        for (i in 0 until 4) {
            val ms = probeSinglePing()
            if (ms != null) pings.add(ms)
            val currentAvg = pings.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
            onUpdate(
                SpeedTestProgress(
                    phase = SpeedTestPhase.PINGING,
                    progress = 0.08f + (i + 1) * 0.06f,
                    pingMs = currentAvg
                )
            )
        }
        if (pings.isEmpty()) return@withContext null

        val cleanPings = if (pings.size >= 3 && pings[0] > pings.drop(1).average() * 2.2) {
            pings.drop(1)
        } else {
            pings
        }
        val avgPing = cleanPings.average().roundToInt().coerceAtLeast(1)
        val jitter = if (cleanPings.size >= 2) {
            val diffs = (1 until cleanPings.size).map { abs(cleanPings[it] - cleanPings[it - 1]) }
            diffs.average().roundToInt().coerceAtLeast(0)
        } else {
            0
        }

        onUpdate(
            SpeedTestProgress(
                phase = SpeedTestPhase.DOWNLOADING,
                progress = 0.34f,
                pingMs = avgPing,
                jitterMs = jitter,
                liveMbps = 0.0
            )
        )

        // 2. Measure download speed (capped to 3.2s / 5 MB) with streaming sparkline samples
        var measuredMbps: Double? = null
        val liveSamples = ArrayList<Double>(24)
        for (urlStr in DOWNLOAD_URLS) {
            liveSamples.clear()
            val mbps = measureDownloadMbps(urlStr) { frac, live ->
                liveSamples.add(live)
                onUpdate(
                    SpeedTestProgress(
                        phase = SpeedTestPhase.DOWNLOADING,
                        progress = 0.34f + frac * 0.64f,
                        pingMs = avgPing,
                        jitterMs = jitter,
                        liveMbps = live,
                        samples = liveSamples.toList()
                    )
                )
            }
            if (mbps != null && mbps > 0.0) {
                measuredMbps = mbps
                break
            }
        }

        val finalMbps = measuredMbps ?: return@withContext null
        val rounded = (finalMbps * 10.0).roundToInt() / 10.0
        if (liveSamples.isEmpty() || liveSamples.last() != rounded) {
            liveSamples.add(rounded)
        }

        onUpdate(
            SpeedTestProgress(
                phase = SpeedTestPhase.DONE,
                progress = 1.0f,
                pingMs = avgPing,
                jitterMs = jitter,
                liveMbps = rounded,
                samples = liveSamples.toList()
            )
        )

        SpeedCheckResult(
            downloadMbps = rounded,
            pingMs = avgPing,
            jitterMs = jitter,
            bandCode = bandCode,
            samples = liveSamples.toList()
        )
    }

    private fun probeSinglePing(): Int? {
        var conn: HttpURLConnection? = null
        return try {
            val t0 = SystemClock.elapsedRealtime()
            conn = (URL(PING_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                requestMethod = "HEAD"
                useCaches = false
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

    private fun measureDownloadMbps(
        urlStr: String,
        onSample: (fraction: Float, liveMbps: Double) -> Unit
    ): Double? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3500
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Accept-Encoding", "identity")
            }
            if (conn.responseCode !in 200..299) return null

            val buffer = ByteArray(16 * 1024)
            var totalBytes = 0L
            val startMs = SystemClock.elapsedRealtime()
            var lastUiMs = startMs

            conn.inputStream.use { stream ->
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    totalBytes += read
                    val now = SystemClock.elapsedRealtime()
                    val elapsed = (now - startMs).coerceAtLeast(1L)
                    if (now - lastUiMs >= 150L) {
                        val live = (totalBytes * 8.0) / (elapsed * 1000.0)
                        val frac = (elapsed.toFloat() / MAX_DOWNLOAD_MS.toFloat()).coerceIn(0f, 1f)
                        onSample(frac, (live * 10.0).roundToInt() / 10.0)
                        lastUiMs = now
                    }
                    if (elapsed >= MAX_DOWNLOAD_MS) break
                }
            }

            val totalMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            if (totalBytes < 8192L) return null
            (totalBytes * 8.0) / (totalMs * 1000.0)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
