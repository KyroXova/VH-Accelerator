package dev.hoyin1600p.vhaccelerator.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class VhaConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue COMPARE_MODE;
    public static final ModConfigSpec.BooleanValue LAZY_MODEL_BAKING;
    public static final ModConfigSpec.IntValue LAZY_BLOCK_MODEL_CACHE_SIZE;
    public static final ModConfigSpec.IntValue LAZY_ITEM_MODEL_CACHE_SIZE;
    public static final ModConfigSpec.BooleanValue INDEXED_ZIP_PACK_RESOURCES;
    public static final ModConfigSpec.BooleanValue COMPACT_CLIENT_LANGUAGE;
    public static final ModConfigSpec.BooleanValue PROFILE_RELOAD_PHASES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");
        COMPARE_MODE = builder
                .comment("When true, disables all VH-Accelerator optimizations while keeping timing/status diagnostics active.")
                .define("compareMode", false);
        PROFILE_RELOAD_PHASES = builder
                .comment("Record resource reload and model baking timings in StartupPhaseProfiler.")
                .define("profileReloadPhases", true);
        builder.pop();

        builder.push("resources");
        INDEXED_ZIP_PACK_RESOURCES = builder
                .comment("Index zip/jar resource pack entries by directory prefix to speed up listResources scans.")
                .define("indexedZipPackResources", true);
        COMPACT_CLIENT_LANGUAGE = builder
                .comment("Store client language translations in a compact open-addressed map.")
                .define("compactClientLanguage", true);
        builder.pop();

        builder.push("models");
        LAZY_MODEL_BAKING = builder
                .comment("Bake blockstate and item models lazily on demand instead of eagerly baking all states at startup.")
                .define("lazyModelBaking", true);
        LAZY_BLOCK_MODEL_CACHE_SIZE = builder
                .comment("Maximum number of baked blockstate models retained in the bounded on-demand cache.")
                .defineInRange("lazyBlockModelCacheSize", 16384, 512, 262144);
        LAZY_ITEM_MODEL_CACHE_SIZE = builder
                .comment("Maximum number of baked item models retained in the bounded on-demand cache.")
                .defineInRange("lazyItemModelCacheSize", 8192, 512, 131072);
        builder.pop();

        SPEC = builder.build();
    }

    private VhaConfig() {
    }

    public static boolean isCompareMode() {
        return safeGet(COMPARE_MODE, false);
    }

    public static boolean isLazyModelBakingActive() {
        return !isCompareMode() && safeGet(LAZY_MODEL_BAKING, true) && !VhaCompat.shouldYieldDynamicResources();
    }

    public static int lazyBlockModelCacheSize() {
        return safeGetInt(LAZY_BLOCK_MODEL_CACHE_SIZE, 16384);
    }

    public static int lazyItemModelCacheSize() {
        return safeGetInt(LAZY_ITEM_MODEL_CACHE_SIZE, 8192);
    }

    public static boolean isIndexedZipPackActive() {
        return !isCompareMode() && safeGet(INDEXED_ZIP_PACK_RESOURCES, true);
    }

    public static boolean isCompactClientLanguageActive() {
        return !isCompareMode() && safeGet(COMPACT_CLIENT_LANGUAGE, true);
    }

    public static boolean isProfileReloadPhasesActive() {
        return safeGet(PROFILE_RELOAD_PHASES, true);
    }

    private static boolean safeGet(ModConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value.get();
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    private static int safeGetInt(ModConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }
}
