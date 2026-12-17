package dev.hoyin1600p.vhaccelerator.client.model;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class LazyBlockStateModelMap extends AbstractMap<BlockState, BlockStateModel> {
    private static final Logger LOGGER = LoggerFactory.getLogger("VHAccelerator");

    private final Map<BlockState, BlockStateModel.UnbakedRoot> unbaked;
    private final ModelBaker baker;
    private final BlockStateModel missingModel;
    private final int maxCacheSize;
    private final Map<?, ?> operationCache;

    private final ConcurrentHashMap<BlockState, BlockStateModel> overrides = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<BlockState, BlockStateModel> bakedCache = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<BlockState> evictionQueue = new ConcurrentLinkedQueue<>();
    private final Set<BlockState> loggedFailures = ConcurrentHashMap.newKeySet();

    public LazyBlockStateModelMap(
            Map<BlockState, BlockStateModel.UnbakedRoot> unbaked,
            ModelBaker baker,
            BlockStateModel missingModel,
            int maxCacheSize,
            Map<?, ?> operationCache
    ) {
        this.unbaked = unbaked;
        this.baker = baker;
        this.missingModel = missingModel;
        this.maxCacheSize = Math.max(512, maxCacheSize);
        this.operationCache = operationCache;
        LazyModelMetrics.setActiveBlockMap(this);
    }

    @Override
    public BlockStateModel get(Object key) {
        if (!(key instanceof BlockState state)) {
            return null;
        }
        BlockStateModel override = overrides.get(state);
        if (override != null) {
            return override;
        }
        BlockStateModel cached = bakedCache.get(state);
        if (cached != null) {
            return cached;
        }
        BlockStateModel.UnbakedRoot root = unbaked.get(state);
        if (root == null) {
            return null;
        }
        return bakeAndCache(state, root);
    }

    private BlockStateModel bakeAndCache(BlockState state, BlockStateModel.UnbakedRoot root) {
        BlockStateModel baked = bakedCache.computeIfAbsent(state, s -> {
            long t0 = System.nanoTime();
            BlockStateModel model;
            try {
                model = root.bake(s, baker);
                if (model == null) {
                    model = missingModel;
                }
            } catch (Throwable t) {
                if (loggedFailures.add(s)) {
                    LOGGER.warn("[VH-Accelerator] Failed lazy block model bake for '{}': {}", s, t.toString());
                }
                model = missingModel;
            }
            LazyModelMetrics.recordBlockBake(System.nanoTime() - t0);
            evictionQueue.offer(s);
            return model;
        });
        evictIfNeeded();
        return baked;
    }

    private void evictIfNeeded() {
        while (bakedCache.size() > maxCacheSize) {
            BlockState oldest = evictionQueue.poll();
            if (oldest == null) {
                break;
            }
            if (bakedCache.remove(oldest) != null) {
                LazyModelMetrics.recordEviction();
            }
        }
        if (operationCache != null && operationCache.size() > maxCacheSize * 2) {
            operationCache.clear();
        }
    }

    @Override
    public boolean containsKey(Object key) {
        if (!(key instanceof BlockState state)) {
            return false;
        }
        return overrides.containsKey(state) || unbaked.containsKey(state);
    }

    @Override
    public int size() {
        return Math.max(unbaked.size(), unbaked.size() + overrides.size());
    }

    @Override
    public boolean isEmpty() {
        return unbaked.isEmpty() && overrides.isEmpty();
    }

    @Override
    public BlockStateModel put(BlockState key, BlockStateModel value) {
        if (key == null) {
            return null;
        }
        if (value == null) {
            return remove(key);
        }
        BlockStateModel prev = overrides.put(key, value);
        if (prev == null) {
            prev = bakedCache.get(key);
        }
        bakedCache.remove(key);
        return prev;
    }

    @Override
    public void putAll(Map<? extends BlockState, ? extends BlockStateModel> m) {
        for (Entry<? extends BlockState, ? extends BlockStateModel> entry : m.entrySet()) {
            put(entry.getKey(), entry.getValue());
        }
    }

    @Override
    public BlockStateModel remove(Object key) {
        if (!(key instanceof BlockState state)) {
            return null;
        }
        BlockStateModel prev = overrides.remove(state);
        BlockStateModel cached = bakedCache.remove(state);
        return prev != null ? prev : cached;
    }

    @Override
    public Set<BlockState> keySet() {
        if (overrides.isEmpty()) {
            return Collections.unmodifiableSet(unbaked.keySet());
        }
        return super.keySet();
    }

    @Override
    public Set<Entry<BlockState, BlockStateModel>> entrySet() {
        return new AbstractSet<>() {
            @Override
            public Iterator<Entry<BlockState, BlockStateModel>> iterator() {
                Iterator<BlockState> keys = unbaked.keySet().iterator();
                return new Iterator<>() {
                    @Override
                    public boolean hasNext() {
                        return keys.hasNext();
                    }

                    @Override
                    public Entry<BlockState, BlockStateModel> next() {
                        BlockState state = keys.next();
                        return new Entry<>() {
                            @Override
                            public BlockState getKey() {
                                return state;
                            }

                            @Override
                            public BlockStateModel getValue() {
                                return LazyBlockStateModelMap.this.get(state);
                            }

                            @Override
                            public BlockStateModel setValue(BlockStateModel value) {
                                return LazyBlockStateModelMap.this.put(state, value);
                            }
                        };
                    }
                };
            }

            @Override
            public int size() {
                return LazyBlockStateModelMap.this.size();
            }
        };
    }

    public int cachedCount() {
        return bakedCache.size() + overrides.size();
    }

    public void clearCache() {
        bakedCache.clear();
        evictionQueue.clear();
        if (operationCache != null) {
            operationCache.clear();
        }
    }
}
