package dev.hoyin1600p.vhaccelerator.mixin.client;

import dev.hoyin1600p.vhaccelerator.client.model.LazyBlockStateModelMap;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(ModelManager.class)
public abstract class ModelManagerMixin {
    @Inject(method = "createBlockStateToModelDispatch", at = @At("HEAD"), cancellable = true)
    private static void vhaccelerator$preserveLazyBlockStateDispatch(
            Map<BlockState, BlockStateModel> blockStateModels,
            BlockStateModel missingModel,
            CallbackInfoReturnable<Map<BlockState, BlockStateModel>> cir
    ) {
        if (blockStateModels instanceof LazyBlockStateModelMap) {
            cir.setReturnValue(blockStateModels);
        }
    }
}
