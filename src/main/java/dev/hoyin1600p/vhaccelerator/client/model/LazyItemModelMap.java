package dev.hoyin1600p.vhaccelerator.client.model;

import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.entity.animation.json.AnimationLoader;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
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

public final class LazyItemModelMap extends AbstractMap<Identifier, ItemModel> {
    private static final Logger LOGGER = LoggerFactory.getLogger("VHAccelerator");
    private static final Matrix4fc IDENTITY = new Matrix4f();

    private final Map<Identifier, ClientItem> clientInfos;
    private final ModelBaker baker;
    private final EntityModelSet entityModelSet;
    private final SpriteGetter sprites;
    private final PlayerSkinRenderCache playerSkinRenderCache;
    private final ModelBakery.MissingModels missingModels;
    private final AnimationLoader.PendingAnimations pendingAnimations;
    private final int maxCacheSize;

    private final ConcurrentHashMap<Identifier, ItemModel> overrides = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Identifier, ItemModel> bakedCache = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<Identifier> evictionQueue = new ConcurrentLinkedQueue<>();
    private final Set<Identifier> loggedFailures = ConcurrentHashMap.newKeySet();

    public LazyItemModelMap(
            Map<Identifier, ClientItem> clientInfos,
            ModelBaker baker,
            EntityModelSet entityModelSet,
            SpriteGetter sprites,
            PlayerSkinRenderCache playerSkinRenderCache,
            ModelBakery.MissingModels missingModels,
            AnimationLoader.PendingAnimations pendingAnimations,
            int maxCacheSize
    ) {
        this.clientInfos = clientInfos;
        this.baker = baker;
        this.entityModelSet = entityModelSet;
        this.sprites = sprites;
        this.playerSkinRenderCache = playerSkinRenderCache;
        this.missingModels = missingModels;
        this.pendingAnimations = pendingAnimations;
        this.maxCacheSize = Math.max(512, maxCacheSize);
        LazyModelMetrics.setActiveItemMap(this);
    }

    @Override
    public ItemModel get(Object key) {
        if (!(key instanceof Identifier id)) {
            return null;
        }
        ItemModel override = overrides.get(id);
        if (override != null) {
            return override;
        }
        ItemModel cached = bakedCache.get(id);
        if (cached != null) {
            return cached;
        }
        ClientItem clientItem = clientInfos.get(id);
        if (clientItem == null) {
            return null;
        }
        return bakeAndCache(id, clientItem);
    }

    private ItemModel bakeAndCache(Identifier id, ClientItem clientItem) {
        ItemModel baked = bakedCache.computeIfAbsent(id, k -> {
            long t0 = System.nanoTime();
            ItemModel model;
            try {
                ItemModel.BakingContext context = new ItemModel.BakingContext(
                        baker,
                        entityModelSet,
                        sprites,
                        playerSkinRenderCache,
                        missingModels.item(),
                        clientItem.registrySwapper(),
                        pendingAnimations
                );
                model = clientItem.model().bake(context, IDENTITY);
                if (model == null) {
                    model = missingModels.item();
                }
            } catch (Throwable t) {
                if (loggedFailures.add(k)) {
                    LOGGER.warn("[VH-Accelerator] Failed lazy item model bake for '{}': {}", k, t.toString());
                }
                model = missingModels.item();
            }
            LazyModelMetrics.recordItemBake(System.nanoTime() - t0);
            evictionQueue.offer(k);
            return model;
        });
        evictIfNeeded();
        return baked;
    }

    private void evictIfNeeded() {
        while (bakedCache.size() > maxCacheSize) {
            Identifier oldest = evictionQueue.poll();
            if (oldest == null) {
                break;
            }
            if (bakedCache.remove(oldest) != null) {
                LazyModelMetrics.recordEviction();
            }
        }
    }

    @Override
    public boolean containsKey(Object key) {
        if (!(key instanceof Identifier id)) {
            return false;
        }
        return overrides.containsKey(id) || clientInfos.containsKey(id);
    }

    @Override
    public int size() {
        return clientInfos.size();
    }

    @Override
    public boolean isEmpty() {
        return clientInfos.isEmpty() && overrides.isEmpty();
    }

    @Override
    public ItemModel put(Identifier key, ItemModel value) {
        if (key == null) {
            return null;
        }
        if (value == null) {
            return remove(key);
        }
        ItemModel prev = overrides.put(key, value);
        if (prev == null) {
            prev = bakedCache.get(key);
        }
        bakedCache.remove(key);
        return prev;
    }

    @Override
    public void putAll(Map<? extends Identifier, ? extends ItemModel> m) {
        for (Entry<? extends Identifier, ? extends ItemModel> entry : m.entrySet()) {
            put(entry.getKey(), entry.getValue());
        }
    }

    @Override
    public ItemModel remove(Object key) {
        if (!(key instanceof Identifier id)) {
            return null;
        }
        ItemModel prev = overrides.remove(id);
        ItemModel cached = bakedCache.remove(id);
        return prev != null ? prev : cached;
    }

    @Override
    public Set<Identifier> keySet() {
        if (overrides.isEmpty()) {
            return Collections.unmodifiableSet(clientInfos.keySet());
        }
        return super.keySet();
    }

    @Override
    public Set<Entry<Identifier, ItemModel>> entrySet() {
        return new AbstractSet<>() {
            @Override
            public Iterator<Entry<Identifier, ItemModel>> iterator() {
                Iterator<Identifier> keys = clientInfos.keySet().iterator();
                return new Iterator<>() {
                    @Override
                    public boolean hasNext() {
                        return keys.hasNext();
                    }

                    @Override
                    public Entry<Identifier, ItemModel> next() {
                        Identifier id = keys.next();
                        return new Entry<>() {
                            @Override
                            public Identifier getKey() {
                                return id;
                            }

                            @Override
                            public ItemModel getValue() {
                                return LazyItemModelMap.this.get(id);
                            }

                            @Override
                            public ItemModel setValue(ItemModel value) {
                                return LazyItemModelMap.this.put(id, value);
                            }
                        };
                    }
                };
            }

            @Override
            public int size() {
                return LazyItemModelMap.this.size();
            }
        };
    }

    public int cachedCount() {
        return bakedCache.size() + overrides.size();
    }

    public void clearCache() {
        bakedCache.clear();
        evictionQueue.clear();
    }
}
