package dev.hoyin1600p.vhaccelerator.client.model;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicLong;

public final class LazyModelMetrics {
    private static final AtomicLong BLOCK_MODELS_BAKED = new AtomicLong();
    private static final AtomicLong ITEM_MODELS_BAKED = new AtomicLong();
    private static final AtomicLong CACHE_EVICTIONS = new AtomicLong();
    private static final AtomicLong TOTAL_BAKE_NANOS = new AtomicLong();

    private static volatile WeakReference<LazyBlockStateModelMap> activeBlockMap = new WeakReference<>(null);
    private static volatile WeakReference<LazyItemModelMap> activeItemMap = new WeakReference<>(null);

    private LazyModelMetrics() {
    }

    public static void setActiveBlockMap(LazyBlockStateModelMap map) {
        activeBlockMap = new WeakReference<>(map);
    }

    public static void setActiveItemMap(LazyItemModelMap map) {
        activeItemMap = new WeakReference<>(map);
    }

    public static void recordBlockBake(long nanos) {
        BLOCK_MODELS_BAKED.incrementAndGet();
        TOTAL_BAKE_NANOS.addAndGet(nanos);
    }

    public static void recordItemBake(long nanos) {
        ITEM_MODELS_BAKED.incrementAndGet();
        TOTAL_BAKE_NANOS.addAndGet(nanos);
    }

    public static void recordEviction() {
        CACHE_EVICTIONS.incrementAndGet();
    }

    public static long blockModelsBaked() {
        return BLOCK_MODELS_BAKED.get();
    }

    public static long itemModelsBaked() {
        return ITEM_MODELS_BAKED.get();
    }

    public static long cacheEvictions() {
        return CACHE_EVICTIONS.get();
    }

    public static long totalBakeMs() {
        return TOTAL_BAKE_NANOS.get() / 1_000_000L;
    }

    public static int cachedBlockCount() {
        LazyBlockStateModelMap map = activeBlockMap.get();
        return map != null ? map.cachedCount() : 0;
    }

    public static int totalBlockStateCount() {
        LazyBlockStateModelMap map = activeBlockMap.get();
        return map != null ? map.size() : 0;
    }

    public static int cachedItemCount() {
        LazyItemModelMap map = activeItemMap.get();
        return map != null ? map.cachedCount() : 0;
    }

    public static int totalItemModelCount() {
        LazyItemModelMap map = activeItemMap.get();
        return map != null ? map.size() : 0;
    }

    public static void clearCaches() {
        LazyBlockStateModelMap blockMap = activeBlockMap.get();
        if (blockMap != null) {
            blockMap.clearCache();
        }
        LazyItemModelMap itemMap = activeItemMap.get();
        if (itemMap != null) {
            itemMap.clearCache();
        }
    }
}
