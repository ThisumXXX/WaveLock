package com.wavelock.shizuku;

interface IWaveLockPrivilegedService {
    int getUid();
    String lockBands(int subId, int slotIndex, in int[] lteBands, in int[] nrBands, int networkModePreset);
    String unlockAllBands(int subId, int slotIndex);
    String launchOemBandScreen(int strategyId);
    void destroy();
}
