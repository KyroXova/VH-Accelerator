package dev.hoyin1600p.vhaccelerator.mixin;

import dev.hoyin1600p.vhaccelerator.config.VhaConfig;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Mixin(FilePackResources.class)
public abstract class FilePackResourcesMixin {
    @Shadow @Final private static Logger LOGGER;
    @Shadow @Final private FilePackResources.SharedZipFileAccess zipFileAccess;
    @Shadow protected abstract String addPrefix(String path);

    @Unique
    private volatile Map<String, List<ZipEntry>> vhaccelerator$dirIndex;

    @Unique
    private Map<String, List<ZipEntry>> vhaccelerator$getOrBuildIndex(ZipFile zipFile) {
        Map<String, List<ZipEntry>> index = this.vhaccelerator$dirIndex;
        if (index != null) {
            return index;
        }
        synchronized (this) {
            index = this.vhaccelerator$dirIndex;
            if (index != null) {
                return index;
            }
            Map<String, List<ZipEntry>> built = new HashMap<>();
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                String bucket = vhaccelerator$bucketKey(name);
                built.computeIfAbsent(bucket, k -> new ArrayList<>()).add(entry);
            }
            this.vhaccelerator$dirIndex = built;
            return built;
        }
    }

    @Unique
    private static String vhaccelerator$bucketKey(String name) {
        int s1 = name.indexOf('/');
        if (s1 < 0) return "";
        int s2 = name.indexOf('/', s1 + 1);
        if (s2 < 0) return name.substring(0, s1);
        int s3 = name.indexOf('/', s2 + 1);
        if (s3 < 0) return name.substring(0, s2);
        return name.substring(0, s3);
    }

    @Inject(method = "listResources", at = @At("HEAD"), cancellable = true)
    private void vhaccelerator$listResourcesIndexed(
            PackType type,
            String namespace,
            String path,
            PackResources.ResourceOutput output,
            CallbackInfo ci
    ) {
        if (!VhaConfig.isIndexedZipPackActive()) {
            return;
        }
        ZipFile zipFile = ((SharedZipFileAccessInvoker) this.zipFileAccess).vhaccelerator$getOrCreateZipFile();
        if (zipFile == null) {
            ci.cancel();
            return;
        }

        String rootPrefix = this.addPrefix(type.getDirectory() + "/" + namespace + "/");
        String fullPrefix = rootPrefix + path;
        Map<String, List<ZipEntry>> index = vhaccelerator$getOrBuildIndex(zipFile);

        int slashInPath = path.indexOf('/');
        String topSubdir = slashInPath >= 0 ? path.substring(0, slashInPath) : path;
        if (!topSubdir.isEmpty()) {
            String bucketKey = vhaccelerator$bucketKey(rootPrefix + topSubdir + "/");
            List<ZipEntry> entries = index.get(bucketKey);
            if (entries != null) {
                vhaccelerator$emitMatching(zipFile, entries, rootPrefix, fullPrefix, namespace, output);
            }
            ci.cancel();
            return;
        }

        String nsPrefix = rootPrefix.endsWith("/") ? rootPrefix.substring(0, rootPrefix.length() - 1) : rootPrefix;
        for (Map.Entry<String, List<ZipEntry>> bucket : index.entrySet()) {
            if (bucket.getKey().startsWith(nsPrefix)) {
                vhaccelerator$emitMatching(zipFile, bucket.getValue(), rootPrefix, fullPrefix, namespace, output);
            }
        }
        ci.cancel();
    }

    @Unique
    private static void vhaccelerator$emitMatching(
            ZipFile zipFile,
            List<ZipEntry> entries,
            String rootPrefix,
            String fullPrefix,
            String namespace,
            PackResources.ResourceOutput output
    ) {
        for (int i = 0, len = entries.size(); i < len; i++) {
            ZipEntry entry = entries.get(i);
            String name = entry.getName();
            if (!name.startsWith(fullPrefix)) {
                continue;
            }
            String subPath = name.substring(rootPrefix.length());
            Identifier id = Identifier.tryBuild(namespace, subPath);
            if (id != null) {
                IoSupplier<InputStream> supplier = IoSupplier.create(zipFile, entry);
                output.accept(id, supplier);
            } else {
                LOGGER.warn("Invalid path in datapack: {}:{}, ignoring", namespace, subPath);
            }
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void vhaccelerator$clearIndexOnClose(CallbackInfo ci) {
        this.vhaccelerator$dirIndex = null;
    }
}
