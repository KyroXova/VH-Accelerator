/*
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * Adapted for VH Accelerator from ModernFix.
 * Upstream repository: https://github.com/embeddedt/ModernFix
 * Original copyright: Copyright (c) 2022 embeddedt and ModernFix contributors
 * VH Accelerator modifications: Copyright (C) 2026 HoYin1600p
 * Ported to Minecraft 26.3 NeoForge (ConcurrentHashMap).
 */
package dev.hoyin1600p.vhaccelerator.backport.modernfix.model;

import java.util.concurrent.ConcurrentHashMap;

public final class PropertyNameCache {
    private static final ConcurrentHashMap<String, String> NAMES = new ConcurrentHashMap<>();

    private PropertyNameCache() {
    }

    public static String deduplicate(String name) {
        if (name == null) {
            return null;
        }
        String existing = NAMES.putIfAbsent(name, name);
        return existing != null ? existing : name;
    }

    public static int size() {
        return NAMES.size();
    }
}
