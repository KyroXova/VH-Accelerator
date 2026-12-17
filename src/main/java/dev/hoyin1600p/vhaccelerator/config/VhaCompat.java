package dev.hoyin1600p.vhaccelerator.config;

import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

public final class VhaCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("VHAccelerator");
    private static final AtomicBoolean LOGGED_MODERNFIX = new AtomicBoolean(false);

    private VhaCompat() {
    }

    public static boolean isModernFixLoaded() {
        ModList modList = ModList.get();
        return modList != null && modList.isLoaded("modernfix");
    }

    public static boolean shouldYieldDynamicResources() {
        if (isModernFixLoaded()) {
            if (LOGGED_MODERNFIX.compareAndSet(false, true)) {
                LOGGER.info("[VH-Accelerator] ModernFix detected; yielding dynamic model baking ownership to avoid overlap.");
            }
            return true;
        }
        return false;
    }
}
