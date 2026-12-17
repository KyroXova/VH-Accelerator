package dev.hoyin1600p.vhaccelerator.mixin.client;

import net.minecraft.client.resources.model.ModelBaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(targets = "net.minecraft.client.resources.model.ModelBakery$ModelBakerImpl")
public interface ModelBakerImplAccessor {
    @Accessor("operationCache")
    Map<ModelBaker.SharedOperationKey<Object>, Object> vhaccelerator$getOperationCache();
}
