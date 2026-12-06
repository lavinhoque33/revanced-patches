/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3014
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-10-24: returns at once, leaving the native value untouched, while Jam queue
 * sharing is off.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.jam;


import app.reseam.runtime.Export;
import android.graphics.Bitmap;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Uses YTM's extractor and palette stream, preserving its native animations. */
public final class JamPalette {

    public interface Source {
        Object patch_jamExtract(Bitmap bitmap);
        void patch_jamPublish(Object palette);
        void patch_jamRestorePalette();
    }

    private static final ExecutorService worker =
        Executors.newSingleThreadExecutor();
    private static WeakReference<Source> source = new WeakReference<>(null);
    private static Bitmap artwork;
    private static Object palette;
    private static long generation;
    private static volatile Object extractor;

    /** Keeps the app's palette extractor when the palette source does not retain one itself. */
    @Export
    public static void captureExtractor(Object value) {
        extractor = value;
    }

    @Export
    public static Object capturedExtractor() {
        return extractor;
    }

    @Export
    @SuppressWarnings("unused")
    public static boolean intercept(Source value) {
        if (!JamUI.enabled()) return false;

        if (source.get() != value) {
            source = new WeakReference<>(value);
            if (artwork != null) update(artwork);
        }
        if (!JamMirror.active()) return false;
        if (palette != null) value.patch_jamPublish(palette);
        return true;
    }

    static void update(Bitmap bitmap) {
        artwork = bitmap;
        long token = ++generation;
        Source target = source.get();
        if (target == null || bitmap == null) return;
        worker.execute(() -> {
            try {
                Object result = target.patch_jamExtract(bitmap);
                Utils.runOnMainThread(() -> {
                    if (
                        token != generation ||
                        !JamMirror.active() ||
                        source.get() != target
                    ) return;
                    palette = result;
                    target.patch_jamPublish(result);
                });
            } catch (Exception error) {
                Logger.printInfo(() -> "Host palette unavailable", error);
            }
        });
    }

    static void clear() {
        generation++;
        artwork = null;
        palette = null;
        Source target = source.get();
        if (target != null) target.patch_jamRestorePalette();
    }
}
