/*
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * Adapted for VH Accelerator from ModernFix.
 * Upstream repository: https://github.com/embeddedt/ModernFix
 * Original copyright: Copyright (c) 2026 embeddedt and ModernFix contributors
 * VH Accelerator modifications: Copyright (C) 2026 HoYin1600p
 */
package dev.hoyin1600p.vhaccelerator.backport.modernfix.systeminfo;

import oshi.SystemInfo;

/**
 * Shares one lazily constructed OSHI {@link SystemInfo} to avoid redundant hardware probes.
 */
public final class SharedSystemInfo {
    private static volatile SystemInfo instance;

    private SharedSystemInfo() {
    }

    public static SystemInfo get() {
        SystemInfo current = instance;
        if (current != null) {
            return current;
        }
        synchronized (SharedSystemInfo.class) {
            current = instance;
            if (current == null) {
                current = new SystemInfo();
                instance = current;
            }
            return current;
        }
    }
}
