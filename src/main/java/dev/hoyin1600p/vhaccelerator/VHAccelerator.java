package dev.hoyin1600p.vhaccelerator;

import com.mojang.brigadier.Command;
import dev.hoyin1600p.vhaccelerator.backport.modernfix.model.PropertyNameCache;
import dev.hoyin1600p.vhaccelerator.backport.modernfix.registry.ResourceKeyCache;
import dev.hoyin1600p.vhaccelerator.backport.modernfix.systeminfo.SharedSystemInfo;
import dev.hoyin1600p.vhaccelerator.client.model.LazyModelMetrics;
import dev.hoyin1600p.vhaccelerator.config.VhaConfig;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

@Mod(VHAccelerator.MOD_ID)
public final class VHAccelerator {
    public static final String MOD_ID = "vhaccelerator";
    private static final Logger LOGGER = LoggerFactory.getLogger("VHAccelerator");

    private final long initStartNs = System.nanoTime();
    private long serverStartNs = 0L;

    public VHAccelerator(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.LOCAL, VhaConfig.SPEC);
        modEventBus.addListener(this::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        SharedSystemInfo.get();
        StartupPhaseProfiler.markPhase("mod_construct", initStartNs);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        long t0 = System.nanoTime();
        StartupPhaseProfiler.markPhase("common_setup", t0);
        LOGGER.info(
                "[VH-Accelerator] 26.3 NeoForge active ({} mods, lazyModels={}, zipIndex={}, compactLang={}, compareMode={})",
                ModList.get().size(),
                VhaConfig.isLazyModelBakingActive(),
                VhaConfig.isIndexedZipPackActive(),
                VhaConfig.isCompactClientLanguageActive(),
                VhaConfig.isCompareMode()
        );
    }

    private void onServerStarting(ServerStartingEvent event) {
        serverStartNs = System.nanoTime();
    }

    private void onServerStarted(ServerStartedEvent event) {
        if (serverStartNs != 0L) {
            StartupPhaseProfiler.markPhase("server_start", serverStartNs);
        }
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("vhaccel")
                        .then(Commands.literal("status").executes(ctx -> {
                            Runtime rt = Runtime.getRuntime();
                            long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
                            long maxMb = rt.maxMemory() / (1024L * 1024L);
                            String msg = String.format(
                                    "[VH-Accelerator] Mods=%d Heap=%d/%d MB LazyBlocks=%d/%d (cached=%d) LazyItems=%d/%d (cached=%d) Evictions=%d BakeTime=%d ms KeyCache=%d PropCache=%d Uptime=%d ms",
                                    ModList.get().size(),
                                    usedMb,
                                    maxMb,
                                    LazyModelMetrics.blockModelsBaked(),
                                    LazyModelMetrics.totalBlockStateCount(),
                                    LazyModelMetrics.cachedBlockCount(),
                                    LazyModelMetrics.itemModelsBaked(),
                                    LazyModelMetrics.totalItemModelCount(),
                                    LazyModelMetrics.cachedItemCount(),
                                    LazyModelMetrics.cacheEvictions(),
                                    LazyModelMetrics.totalBakeMs(),
                                    ResourceKeyCache.size(),
                                    PropertyNameCache.size(),
                                    StartupPhaseProfiler.uptimeMs()
                            );
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("timings").executes(ctx -> {
                            StringBuilder sb = new StringBuilder("[VH-Accelerator] Timings: ");
                            for (Map.Entry<String, Long> e : StartupPhaseProfiler.snapshot().entrySet()) {
                                sb.append(e.getKey()).append('=').append(e.getValue()).append("ms ");
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(sb.toString().trim()), false);
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("gc").executes(ctx -> {
                            LazyModelMetrics.clearCaches();
                            System.gc();
                            ctx.getSource().sendSuccess(() -> Component.literal("[VH-Accelerator] Cleared lazy model caches and requested JVM GC."), false);
                            return Command.SINGLE_SUCCESS;
                        }))
        );
    }
}
