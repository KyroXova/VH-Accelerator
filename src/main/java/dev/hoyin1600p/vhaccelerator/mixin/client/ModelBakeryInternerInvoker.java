package dev.hoyin1600p.vhaccelerator.mixin.client;

import net.minecraft.client.resources.model.ModelBaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.resources.model.ModelBakery$InternerImpl")
public interface ModelBakeryInternerInvoker {
    @Invoker("<init>")
    static ModelBaker.Interner vhaccelerator$create() {
        throw new AssertionError();
    }
}
