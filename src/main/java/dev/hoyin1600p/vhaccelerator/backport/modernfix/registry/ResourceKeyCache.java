/*
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * Adapted for VH Accelerator from ModernFix.
 * Upstream repository: https://github.com/embeddedt/ModernFix
 * Original copyright: Copyright (c) 2022 embeddedt and ModernFix contributors
 * VH Accelerator modifications: Copyright (C) 2026 HoYin1600p
 * Ported to Minecraft 26.3 NeoForge (Identifier + ConcurrentHashMap).
 */
package dev.hoyin1600p.vhaccelerator.backport.modernfix.registry;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ResourceKeyCache {
    private static final Map<Identifier, Map<Identifier, ResourceKey<?>>> KEYS = new ConcurrentHashMap<>();

    private ResourceKeyCache() {
    }

    @FunctionalInterface
    public interface KeyFactory {
        <T> ResourceKey<T> construct(Identifier registry, Identifier location);
    }

    @SuppressWarnings("unchecked")
    public static <T> ResourceKey<T> getOrCreate(Identifier registry, Identifier location, KeyFactory factory) {
        Map<Identifier, ResourceKey<?>> registryKeys = KEYS.computeIfAbsent(registry, ignored -> new ConcurrentHashMap<>());
        return (ResourceKey<T>) registryKeys.computeIfAbsent(location, loc -> factory.construct(registry, loc));
    }

    public static int size() {
        return KEYS.values().stream().mapToInt(Map::size).sum();
    }
}
