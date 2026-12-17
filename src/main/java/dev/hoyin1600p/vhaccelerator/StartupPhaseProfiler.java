package dev.hoyin1600p.vhaccelerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tracks startup and resource-reload phase timings for large NeoForge 26.3 modpacks.
 */
public final class StartupPhaseProfiler {
    private static final Logger LOGGER = LoggerFactory.getLogger("VHAccelerator");
    private static final Map<String, Long> PHASE_DURATIONS_MS = Collections.synchronizedMap(new LinkedHashMap<>());
    private static final long BOOT_NS = System.nanoTime();

    private StartupPhaseProfiler() {
    }

    public static void markPhase(String phaseName, long startNs) {
        long ms = Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
        PHASE_DURATIONS_MS.put(phaseName, ms);
        LOGGER.info("[VH-Accelerator] Phase '{}' completed in {} ms (uptime {} ms)",
                phaseName, ms, (System.nanoTime() - BOOT_NS) / 1_000_000L);
    }

    public static Map<String, Long> snapshot() {
        synchronized (PHASE_DURATIONS_MS) {
            return new LinkedHashMap<>(PHASE_DURATIONS_MS);
        }
    }

    public static long uptimeMs() {
        return (System.nanoTime() - BOOT_NS) / 1_000_000L;
    }
}
