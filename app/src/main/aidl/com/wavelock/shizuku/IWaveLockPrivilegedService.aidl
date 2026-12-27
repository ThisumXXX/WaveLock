package com.wavelock.shizuku;

interface IWaveLockPrivilegedService {
    void destroy() = 16777114;
    int getUid() = 1;
    String lockBands(int subId, int slotIndex, in int[] lteBands, in int[] nrBands, int networkModePreset) = 2;
    String unlockAllBands(int subId, int slotIndex) = 3;
    String launchOemBandScreen(int strategyId) = 4;
    String setDefaultDataSubId(int subId) = 5;
}
