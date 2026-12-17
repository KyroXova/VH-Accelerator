package dev.hoyin1600p.vhaccelerator.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.zip.ZipFile;

@Mixin(targets = "net.minecraft.server.packs.FilePackResources$SharedZipFileAccess")
public interface SharedZipFileAccessInvoker {
    @Invoker("getOrCreateZipFile")
    ZipFile vhaccelerator$getOrCreateZipFile();
}
