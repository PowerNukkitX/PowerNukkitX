package org.powernukkitx.plugin;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Recognises plugins compiled against the old {@code cn.nukkit} API, which PowerNukkitX 3 replaced with
 * {@code org.powernukkitx}. Such plugins fail with a bare {@code NoClassDefFoundError: cn/nukkit/...}, which
 * does not tell the server owner what to do; this class turns it into an actionable message.
 */
final class LegacyApiDetector {
    private static final String LEGACY_PACKAGE = "cn.nukkit.";
    private static final int MAX_CAUSE_DEPTH = 16;

    private LegacyApiDetector() {
    }

    /**
     * Walks the cause chain looking for a missing class from the {@code cn.nukkit} package.
     *
     * @param error the failure thrown while loading or enabling a plugin
     * @return the missing class name in dotted form, or {@code null} if the failure is not caused by the old API
     */
    static @Nullable String findLegacyClass(@Nullable Throwable error) {
        Throwable current = error;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if ((current instanceof NoClassDefFoundError || current instanceof ClassNotFoundException) && current.getMessage() != null) {
                String className = current.getMessage().trim().replace('/', '.');
                if (className.startsWith(LEGACY_PACKAGE)) {
                    return className;
                }
            }
            current = current.getCause();
        }
        return null;
    }

    static @NotNull String message(@NotNull String pluginName, @NotNull String legacyClass) {
        return "Plugin " + pluginName + " was built for the old Nukkit API (it needs " + legacyClass + "). "
                + "PowerNukkitX 3 moved that API to the org.powernukkitx package, so this plugin cannot run. "
                + "Download a build made for PowerNukkitX 3, or ask the plugin author to update it.";
    }
}
