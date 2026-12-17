/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings.preference;

import java.text.DateFormat;
import java.util.Date;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.patches.PatchStatus;
import app.morphe.extension.shared.settings.BaseAppSettings;
import app.morphe.extension.shared.utils.PackageUtils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

/** The app info rows of the patch information page: what was patched, with what, and when. */
public final class PatchInformation {
    private static final String UNKNOWN_VERSION = "Unknown";

    private PatchInformation() {
    }

    @Export
    public static String appName() {
        return PackageUtils.getAppLabel();
    }

    @Export
    public static String appVersion() {
        return PackageUtils.getAppVersionName();
    }

    /** The version of the RVX bundle the app was patched with, or "Unknown" when it has none. */
    @Export
    public static String patchesVersion() {
        final String version = knownPatchesVersion();
        return version == null ? UNKNOWN_VERSION : version;
    }

    /** The bundle version, or null before Reseam starts or when the bundle was built without one. */
    @Nullable
    public static String knownPatchesVersion() {
        if (!Reseam.isStarted()) return null;

        return Reseam.bundle(BaseAppSettings.debug.getBundle()).getVersion();
    }

    @Export
    public static String patchedDate() {
        return DateFormat.getDateTimeInstance().format(new Date(PatchStatus.PatchedTime()));
    }
}
