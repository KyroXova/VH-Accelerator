package dev.hoyin1600p.vhaccelerator.mixin.client;

import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.resources.model.ModelBakery$ModelBakerImpl")
public interface ModelBakerImplInvoker {
    @Invoker("<init>")
    static ModelBaker vhaccelerator$create(
            ModelBakery bakery,
            MaterialBaker materials,
            ModelBaker.Interner interner,
            ModelBakery.MissingModels missingModels
    ) {
        throw new AssertionError();
    }
}
