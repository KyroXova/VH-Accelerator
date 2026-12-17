package dev.hoyin1600p.vhaccelerator.mixin.client;

import dev.hoyin1600p.vhaccelerator.config.VhaConfig;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Map;

@Mixin(ClientLanguage.class)
public abstract class ClientLanguageMixin {
    @Mutable
    @Shadow
    @Final
    private Map<String, String> storage;

    @Inject(method = "<init>(Ljava/util/Map;ZLjava/util/Map;)V", at = @At("RETURN"))
    private void vhaccelerator$compactLanguageStorage(
            Map<String, String> storage,
            boolean defaultRightToLeft,
            Map<String, Component> componentStorage,
            CallbackInfo ci
    ) {
        if (!VhaConfig.isCompactClientLanguageActive() || this.storage == null || this.storage.size() < 256) {
            return;
        }
        Object2ObjectOpenHashMap<String, String> compact = new Object2ObjectOpenHashMap<>(this.storage.size(), 0.9f);
        compact.putAll(this.storage);
        compact.trim();
        this.storage = Collections.unmodifiableMap(compact);
    }
}
