/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * Modified by lavinhoque33, 2026-11-10.
 * Modified by lavinhoque33, 2026-12-04.
 * https://github.com/MorpheApp/morphe-patches/pull/2638
 * https://github.com/MorpheApp/morphe-patches/pull/4416
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package app.morphe.extension.shared.patches;

import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;

import android.app.Activity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import app.morphe.extension.shared.settings.BaseAppSettings;
import app.morphe.extension.shared.settings.YouTubeSharedSettings;
import app.morphe.extension.shared.settings.preference.FeatureFlagsBisect;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

@SuppressWarnings("unused")
public final class EnableDebuggingPatch {

    /**
     * What this process does with feature flags. Decided once, on the first flag read after the settings are
     * available, because the settings cannot be read earlier and the debug setting only counts on startup.
     */
    private static final class Config {
        /**
         * Only log if debugging is enabled on startup.
         * This prevents enabling debugging
         * while the app is running then failing to restart
         * resulting in an incomplete log.
         */
        final boolean logFeatureFlags;
        final Map<Long, Boolean> overriddenFeatureFlags;
        final ConcurrentMap<Long, Boolean> featureFlags;

        Config(boolean logFeatureFlags, Map<Long, Boolean> overriddenFeatureFlags) {
            this.logFeatureFlags = logFeatureFlags;
            this.overriddenFeatureFlags = overriddenFeatureFlags;
            this.featureFlags = logFeatureFlags ? new ConcurrentHashMap<>(3000, 0.5f, 1) : null;
        }
    }

    /**
     * Used while the settings are not available, and never kept, so a flag read before the start
     * does not turn the debugging off for the whole process.
     */
    private static final Config NOT_READY = new Config(false, Collections.emptyMap());

    private static volatile Config config;

    private static Config config() {
        Config current = config;
        if (current != null) return current;

        if (!Reseam.isStarted() || !Utils.isContextSet()) return NOT_READY;

        return initialize();
    }

    private static synchronized Config initialize() {
        if (config != null) return config;

        boolean enabled = false;
        Map<Long, Boolean> overrides = Collections.emptyMap();
        try {
            enabled = BaseAppSettings.debug.getValue();
            if (enabled) {
                if (FeatureFlagsStartupGuard.beforeOverrides()) {
                    overrides = loadOverriddenFlags();
                }
                FeatureFlagsBisect.handleAppStartup();
            }
        } catch (Throwable ex) {
            // Do not poison this class and turn every subsequent flag read into a crash.
            enabled = false;
            android.util.Log.w("revanced: FeatureFlags", "Feature flags unavailable during initialization", ex);
        }

        config = new Config(enabled, overrides);
        return config;
    }

    /** Main activity entry hook; the first flag read arms recovery before registering its first resume. */
    @Export
    public static void onMainActivityCreated(Activity activity) {
        if (config().logFeatureFlags) {
            FeatureFlagsStartupGuard.onMainActivityCreated(activity);
        }
    }

    private static Map<Long, Boolean> loadOverriddenFlags() {
        List<Long> disabled = parseFlagList(YouTubeSharedSettings.disabledFeatureFlags.getValue());
        List<Long> forced = parseFlagList(YouTubeSharedSettings.forcedFeatureFlags.getValue());

        logFlags("Disabled feature flags:", disabled);
        logFlags("Forced feature flags:", forced);

        Map<Long, Boolean> overrides = new HashMap<>(2 * disabled.size() + forced.size());
        for (Long flag : disabled) overrides.put(flag, FALSE);
        for (Long flag : forced) overrides.put(flag, TRUE);

        return Collections.unmodifiableMap(overrides);
    }

    private static void logFlags(String header, Collection<Long> flags) {
        if (flags.isEmpty()) return;

        StringBuilder sb = new StringBuilder(header.length() + 12 * flags.size());
        sb.append(header).append('\n');
        for (Long flag : flags) {
            sb.append("  ").append(flag).append('\n');
        }
        Logger.printDebug(sb::toString);
    }

    /**
     * Injection point.
     */
    @Export
    public static boolean isBooleanFeatureFlagEnabled(boolean value, long flag) {
        Config current = config();
        if (current.logFeatureFlags) {
            Long flagObj = flag;
            Boolean override = current.overriddenFeatureFlags.get(flagObj);
            if (override != null) {
                return override;
            }
            // Always add flag but only log if flag is enabled.
            if (current.featureFlags.putIfAbsent(flagObj, value) == null && value) {
                Logger.printDebug(() -> "boolean feature is enabled: " + flag);
            }
        }

        return value;
    }

    /**
     * Injection point.
     */
    @Export
    public static double isDoubleFeatureFlagEnabled(double value, long flag, double defaultValue) {
        Config current = config();
        if (current.logFeatureFlags && defaultValue != value) {
            Long flagObj = flag;
            if (FALSE.equals(current.overriddenFeatureFlags.get(flagObj))) {
                return defaultValue;
            }
            if (current.featureFlags.putIfAbsent(flagObj, TRUE) == null) {
                // Align the log outputs to make post-processing easier.
                Logger.printDebug(() -> " double feature is enabled: " + flag
                        + " value: " + value + (defaultValue == 0 ? "" : " default: " + defaultValue));
            }
        }

        return value;
    }

    /**
     * Injection point.
     */
    @Export
    public static long isLongFeatureFlagEnabled(long value, long flag, long defaultValue) {
        Config current = config();
        if (current.logFeatureFlags && defaultValue != value) {
            Long flagObj = flag;
            if (FALSE.equals(current.overriddenFeatureFlags.get(flagObj))) {
                return defaultValue;
            }
            if (current.featureFlags.putIfAbsent(flagObj, TRUE) == null) {
                Logger.printDebug(() -> "   long feature is enabled: " + flag
                        + " value: " + value + (defaultValue == 0 ? "" : " default: " + defaultValue));
            }
        }

        return value;
    }

    /**
     * Injection point.
     */
    @Export
    public static String isStringFeatureFlagEnabled(String value, long flag, String defaultValue) {
        Config current = config();
        if (current.logFeatureFlags && !defaultValue.equals(value)) {
            Long flagObj = flag;
            if (FALSE.equals(current.overriddenFeatureFlags.get(flagObj))) {
                return defaultValue;
            }
            if (current.featureFlags.putIfAbsent(flagObj, TRUE) == null) {
                Logger.printDebug(() -> " string feature is enabled: " + flag
                        + " value: " + value + (defaultValue.isEmpty() ? "" : " default: " + defaultValue));
            }
        }

        return value;
    }

    /**
     * Bootstrap store flag ids are packed bit field locations, and never overlap server flag ids.
     *
     * @return The size of the flag value in bits, from bits 16-29 of the id.
     */
    private static int getBootstrapFlagBitSize(int flag) {
        return (flag >>> 16) & 0x3FFF;
    }

    /**
     * Injection point.
     */
    @Export
    public static long isBootstrapFeatureFlagEnabled(long value, int flag) {
        Config current = config();
        if (current.logFeatureFlags) {
            Long flagObj = (long) flag;
            Boolean override = current.overriddenFeatureFlags.get(flagObj);
            if (FALSE.equals(override)) {
                return 0;
            }

            if (getBootstrapFlagBitSize(flag) == 1) {
                if (override != null) {
                    return 1;
                }
                if (current.featureFlags.putIfAbsent(flagObj, value != 0) == null && value != 0) {
                    Logger.printDebug(() -> "boolean feature is enabled: " + flag);
                }
            } else if (value != 0 && current.featureFlags.putIfAbsent(flagObj, TRUE) == null) {
                Logger.printDebug(() -> "   long feature is enabled: " + flag + " value: " + value);
            }
        }

        return value;
    }

    /**
     * Get all logged feature flags.
     * @return Map of all known flags and their current state
     */
    public static Map<Long, Boolean> getAllLoggedFlags() {
        Config current = config();
        if (current.logFeatureFlags) {
            return Collections.unmodifiableMap(current.featureFlags);
        }

        return Collections.emptyMap();
    }

    /**
     * Serializes flags into the format used by the settings.
     * @param flags Flag IDs to serialize
     * @return String containing newline-separated flag IDs
     */
    public static String serializeFlags(Collection<Long> flags) {
        return serializeFlags(flags, '\n');
    }

    /**
     * @param flags     Flag IDs to serialize
     * @param separator Separator to put between the flag IDs
     * @return String containing the separated flag IDs
     */
    public static String serializeFlags(Collection<Long> flags, char separator) {
        StringBuilder builder = new StringBuilder(10 * flags.size());
        for (Long flag : flags) {
            //noinspection SizeReplaceableByIsEmpty
            if (builder.length() != 0) {
                builder.append(separator);
            }
            builder.append(flag);
        }

        return builder.toString();
    }

    /**
     * Public method for parsing flags.
     * @param flags String containing flag IDs separated by commas or whitespace
     * @return Set of parsed flag IDs
     */
    public static Set<Long> parseFlags(String flags) {
        return new HashSet<>(parseFlagList(flags));
    }

    /**
     * @param flags String containing flag IDs separated by commas or whitespace
     * @return Parsed flag IDs, in the order they appear
     */
    public static List<Long> parseFlagList(String flags) {
        if (flags.isBlank()) {
            return Collections.emptyList();
        }

        String[] split = flags.split("[,\\s]+");
        List<Long> parsedFlags = new ArrayList<>(split.length);
        for (String flag : split) {
            String trimmedFlag = flag.trim();
            if (trimmedFlag.isEmpty()) continue; // Skip empty entries.
            try {
                parsedFlags.add(Long.parseLong(trimmedFlag));
            } catch (NumberFormatException e) {
                Logger.printException(() -> "Invalid flag ID: " + flag);
            }
        }

        return parsedFlags;
    }
}
