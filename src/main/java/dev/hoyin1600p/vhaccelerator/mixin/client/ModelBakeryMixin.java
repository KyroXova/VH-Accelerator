package dev.hoyin1600p.vhaccelerator.mixin.client;

import dev.hoyin1600p.vhaccelerator.StartupPhaseProfiler;
import dev.hoyin1600p.vhaccelerator.client.model.LazyBlockStateModelMap;
import dev.hoyin1600p.vhaccelerator.client.model.LazyItemModelMap;
import dev.hoyin1600p.vhaccelerator.config.VhaConfig;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.entity.animation.json.AnimationLoader;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(ModelBakery.class)
public abstract class ModelBakeryMixin {
    private static final Logger VHA_LOGGER = LoggerFactory.getLogger("VHAccelerator");

    @Shadow @Final private EntityModelSet entityModelSet;
    @Shadow @Final private SpriteGetter sprites;
    @Shadow @Final private PlayerSkinRenderCache playerSkinRenderCache;
    @Shadow @Final private Map<BlockState, BlockStateModel.UnbakedRoot> unbakedBlockStateModels;
    @Shadow @Final private Map<Identifier, ClientItem> clientInfos;
    @Shadow @Final private ResolvedModel missingModel;
    @Shadow @Final private StandaloneModelLoader.LoadedModels standaloneModels;
    @Shadow @Final private AnimationLoader.PendingAnimations pendingAnimations;

    @Unique
    private static volatile Constructor<?> vhaccelerator$internerCtor;
    @Unique
    private static volatile Constructor<?> vhaccelerator$bakerCtor;

    @Unique
    private static ModelBaker.Interner vhaccelerator$newInterner() {
        try {
            Constructor<?> ctor = vhaccelerator$internerCtor;
            if (ctor == null) {
                Class<?> cls = Class.forName(
                        "net.minecraft.client.resources.model.ModelBakery$InternerImpl",
                        true,
                        ModelBakery.class.getClassLoader()
                );
                ctor = cls.getDeclaredConstructor();
                ctor.setAccessible(true);
                vhaccelerator$internerCtor = ctor;
            }
            return (ModelBaker.Interner) ctor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to construct ModelBakery$InternerImpl", e);
        }
    }

    @Unique
    private static ModelBaker vhaccelerator$newBaker(
            ModelBakery bakery,
            MaterialBaker materials,
            ModelBaker.Interner interner,
            ModelBakery.MissingModels missingModels
    ) {
        try {
            Constructor<?> ctor = vhaccelerator$bakerCtor;
            if (ctor == null) {
                Class<?> cls = Class.forName(
                        "net.minecraft.client.resources.model.ModelBakery$ModelBakerImpl",
                        true,
                        ModelBakery.class.getClassLoader()
                );
                ctor = cls.getDeclaredConstructor(
                        ModelBakery.class,
                        MaterialBaker.class,
                        ModelBaker.Interner.class,
                        ModelBakery.MissingModels.class
                );
                ctor.setAccessible(true);
                vhaccelerator$bakerCtor = ctor;
            }
            return (ModelBaker) ctor.newInstance(bakery, materials, interner, missingModels);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to construct ModelBakery$ModelBakerImpl", e);
        }
    }

    @Inject(method = "bakeModels", at = @At("HEAD"), cancellable = true)
    private void vhaccelerator$bakeModelsLazily(
            MaterialBaker materials,
            Executor executor,
            CallbackInfoReturnable<CompletableFuture<ModelBakery.BakingResult>> cir
    ) {
        if (!VhaConfig.isLazyModelBakingActive()) {
            return;
        }

        long t0 = System.nanoTime();
        ModelBaker.Interner interner = vhaccelerator$newInterner();
        ModelBakery.MissingModels missingModels = ModelBakery.MissingModels.bake(this.missingModel, materials, interner);
        ModelBaker baker = vhaccelerator$newBaker(
                (ModelBakery) (Object) this,
                materials,
                interner,
                missingModels
        );

        Map<?, ?> operationCache = baker instanceof ModelBakerImplAccessor accessor
                ? accessor.vhaccelerator$getOperationCache()
                : null;

        LazyBlockStateModelMap lazyBlocks = new LazyBlockStateModelMap(
                this.unbakedBlockStateModels,
                baker,
                missingModels.block(),
                VhaConfig.lazyBlockModelCacheSize(),
                operationCache
        );

        LazyItemModelMap lazyItems = new LazyItemModelMap(
                this.clientInfos,
                baker,
                this.entityModelSet,
                this.sprites,
                this.playerSkinRenderCache,
                missingModels,
                this.pendingAnimations,
                VhaConfig.lazyItemModelCacheSize()
        );

        Map<Identifier, ClientItem.Properties> itemProperties = new HashMap<>(this.clientInfos.size());
        this.clientInfos.forEach((id, info) -> itemProperties.put(id, info.properties()));

        CompletableFuture<StandaloneModelLoader.BakedModels> standaloneFuture =
                StandaloneModelLoader.bake(this.standaloneModels, baker, executor);

        VHA_LOGGER.info(
                "[VH-Accelerator] Deferred {} blockstate models & {} item models for lazy on-demand baking.",
                this.unbakedBlockStateModels.size(),
                this.clientInfos.size()
        );

        if (VhaConfig.isProfileReloadPhasesActive()) {
            StartupPhaseProfiler.markPhase("model_lazy_setup", t0);
        }

        cir.setReturnValue(standaloneFuture.thenApply(standalone ->
                new ModelBakery.BakingResult(missingModels, lazyBlocks, lazyItems, itemProperties, standalone)
        ));
    }
}
