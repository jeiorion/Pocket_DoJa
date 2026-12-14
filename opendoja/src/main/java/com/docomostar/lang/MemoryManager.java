package com.docomostar.lang;

/**
 * Star memory report, taken from the DoJa one.
 */
public final class MemoryManager {
    public static final int JAVA_HEAP = com.nttdocomo.lang.MemoryManager.JAVA_HEAP;
    private static final MemoryManager INSTANCE = new MemoryManager();

    private MemoryManager() {
    }

    public static MemoryManager getMemoryManager() {
        return INSTANCE;
    }

    public long[] totalMemory() {
        return com.nttdocomo.lang.MemoryManager.getMemoryManager().totalMemory();
    }

    public long[] freeMemory() {
        return com.nttdocomo.lang.MemoryManager.getMemoryManager().freeMemory();
    }

    public long[] maxContiguousMemory() {
        return com.nttdocomo.lang.MemoryManager.getMemoryManager().maxContiguousMemory();
    }

    public int getNumPartitions() {
        return com.nttdocomo.lang.MemoryManager.getMemoryManager().getNumPartitions();
    }
}
