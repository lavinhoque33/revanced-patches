/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5107
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-11-29.
 */

package app.morphe.extension.shared.patches.glassmenus;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import app.morphe.extension.shared.patches.AppCheckPatch;
import app.morphe.extension.shared.ui.glass.GlassBackdrop;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;

/**
 * Renders a bounded backdrop inside a panel that cannot use Android's whole-window blur. On Android
 * 14+ ordinary view hierarchies can be recorded on the menu's first traversal. Separate windows
 * can also sample the activity buffer with PixelCopy, which excludes pixels in a SurfaceView layer.
 * On YouTube the player's SurfaceView is copied as well, so a menu over the video frosts the picture.
 * A panel inside the activity itself, over the player, has only that video copy as its backdrop.
 */
@RequiresApi(Build.VERSION_CODES.S)
final class BlurRegion {
    private static final int MAX_COPY_EDGE = 768;
    private static final int MAX_LOCAL_EDGE = 4096;
    /** A copy that has not landed by then is treated as lost and the stock fill returns. */
    private static final long MAX_SNAPSHOT_WAIT_MS = 1500;

    private final View target;
    private final View foreground;
    private final Window source;
    private final View sourceDecor;
    /** The backdrop is recorded from the owner's live view tree, not copied from pixels. */
    private final boolean liveTree;
    /** The panel is part of the owner's buffer, so a window copy would only show the panel itself. */
    private final boolean videoOnly;
    private final int backgroundColor;
    private final boolean samplePlayerVideo;
    private final int[] targetLocation = new int[2];
    private final int[] sourceLocation = new int[2];
    private final Rect requestedPanel = new Rect();
    private final Rect attemptedPanel = new Rect();
    private final Rect copiedArea = new Rect();
    private final Rect localPanel = new Rect();
    private final Rect testBounds = new Rect();
    private final RectF recordingArea = new RectF();
    private final List<View> siblings = new ArrayList<>();

    private boolean useWindowSnapshot;
    private int radius;
    private int generation;
    private boolean pending;
    private long requestedAt;
    private int renderVersion;
    private boolean refreshRequested;
    private int offsetX;
    private int offsetY;
    @Nullable private RenderNode recorded;
    @Nullable private GlassBackdrop localBackdrop;

    @Nullable
    static Window sourceWindow(View target, @Nullable Activity owner) {
        Activity activity = owner != null ? owner : contextActivity(target.getContext());
        if (activity == null) {
            activity = Utils.getActivity();
            View decor = activity == null ? null : activity.getWindow().peekDecorView();
            if (decor == null || !Objects.equals(decor.getApplicationWindowToken(),
                    target.getApplicationWindowToken())) return null;
        }

        return activity.getWindow();
    }

    static boolean canSample(Window window) {
        View decor = window.peekDecorView();
        return decor != null && isEligibleSource(window, decor)
                && decor.getWindowVisibility() == View.VISIBLE && decor.isShown();
    }

    private static boolean isEligibleSource(Window window, View decor) {
        return decor.isAttachedToWindow() && decor.isHardwareAccelerated()
                && (window.getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) == 0;
    }

    @Nullable
    static BlurRegion create(View target, View foreground, @Nullable Activity owner, int color,
                             boolean videoOnly) {
        Window window = sourceWindow(target, owner);
        if (window == null) return null;

        View decor = window.peekDecorView();
        if (decor == null || !isEligibleSource(window, decor) || decor.getDisplay() == null
                || target.getDisplay() == null
                || decor.getDisplay().getDisplayId() != target.getDisplay().getDisplayId()) return null;

        if (decor == target.getRootView() && !videoOnly
                && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Do not rerender live view trees through RenderEffect on Android 12 or 13.
            return null;
        }

        return new BlurRegion(target, foreground, window, decor, color, videoOnly);
    }

    private BlurRegion(View target, View foreground, Window source, View sourceDecor, int backgroundColor,
                       boolean videoOnly) {
        this.target = target;
        this.foreground = foreground;
        this.source = source;
        this.sourceDecor = sourceDecor;
        this.backgroundColor = backgroundColor;
        this.videoOnly = videoOnly;
        liveTree = sourceDecor == target.getRootView() && !videoOnly;
        useWindowSnapshot = videoOnly || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE;
        // YouTube's video is a SurfaceView layer beneath the owner's buffer. A menu window over it would
        // otherwise sample the transparent hole as the app background color and look opaque.
        samplePlayerVideo = AppCheckPatch.IS_YOUTUBE && !liveTree;
    }

    @Nullable
    static Activity contextActivity(Context context) {
        for (int depth = 0; depth < 8 && context instanceof ContextWrapper wrapper; depth++) {
            if (context instanceof Activity activity) return activity;
            context = wrapper.getBaseContext();
        }
        return null;
    }

    /** False means no real backdrop is ready yet, so the caller must keep every stock fill. */
    boolean prepare(Rect panel, int blurRadius, boolean layoutChanged) {
        if (!canSample(source)) {
            if (recorded != null || pending) clear();
            return false;
        }

        if (radius != blurRadius) {
            clear();
            radius = blurRadius;
        }
        if (radius == 0) return true; // Deliberate zero, never used as an unavailable-blur fallback.

        if (liveTree && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            target.getLocationOnScreen(targetLocation);
            if (layoutChanged || !localPanel.equals(panel)
                    || offsetX != targetLocation[0] || offsetY != targetLocation[1]
                    || !hasBackdrop()) recordLocal(panel);
            return hasBackdrop();
        }

        target.getLocationOnScreen(targetLocation);
        sourceDecor.getLocationOnScreen(sourceLocation);
        int relativeX = sourceLocation[0] - targetLocation[0];
        int relativeY = sourceLocation[1] - targetLocation[1];
        testBounds.set(panel);
        testBounds.offset(-relativeX, -relativeY);
        // A translating or over-tall sheet can extend past the activity surface. Its visible part
        // still has a real backdrop, even though the entire logical panel cannot be copied.
        if (!clipToSource(testBounds, sourceDecor.getWidth(), sourceDecor.getHeight())) {
            requestedPanel.setEmpty();
            attemptedPanel.setEmpty();
            return false;
        }
        boolean visiblePanelChanged = !requestedPanel.equals(testBounds);
        if (visiblePanelChanged) requestedPanel.set(testBounds);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !useWindowSnapshot
                && (!hasBackdrop() || !copiedArea.contains(requestedPanel))) {
            useWindowSnapshot = requiresWindowSnapshot(sourceDecor, AppCheckPatch.IS_YOUTUBE);
            if (useWindowSnapshot) {
                recorded = null;
            } else {
                recordWindow();
            }
        }
        if (hasBackdrop() && copiedArea.contains(requestedPanel)) {
            int left = relativeX + copiedArea.left;
            int top = relativeY + copiedArea.top;
            if (visiblePanelChanged || offsetX != left || offsetY != top) {
                offsetX = left;
                offsetY = top;
                renderVersion++;
            }
            // The old snapshot stays on screen until the fresh copy replaces it.
            if (refreshRequested && !pending) requestCopy();
            return true;
        }

        if (useWindowSnapshot && !pending) {
            if (recorded != null && !hasBackdrop()) {
                recorded = null;
                attemptedPanel.setEmpty();
            }
            if (!attemptedPanel.equals(requestedPanel)) requestCopy();
        }
        return false;
    }

    /**
     * Asks for a fresh PixelCopy snapshot while the current one keeps drawing, so a returning window shows
     * the previous frame instead of its stock opaque fill. False means no snapshot exists and the caller
     * must rebuild the region.
     */
    boolean refreshSnapshot() {
        if (!useWindowSnapshot || !hasBackdrop()) return false;

        refreshRequested = true;
        return true;
    }

    /**
     * True while the first PixelCopy snapshot is in flight. The caller may draw its unblurred glass tint
     * meanwhile instead of the stock opaque fill, which would otherwise show for the whole copy.
     */
    boolean awaitsSnapshot() {
        return isAwaitingSnapshot(pending, requestedAt, SystemClock.uptimeMillis());
    }

    static boolean isAwaitingSnapshot(boolean pending, long requestedAt, long now) {
        return pending && now - requestedAt <= MAX_SNAPSHOT_WAIT_MS;
    }

    boolean hasFailedCopy() {
        return useWindowSnapshot && !pending
                && !requestedPanel.isEmpty() && attemptedPanel.equals(requestedPanel)
                && (!hasBackdrop() || !copiedArea.contains(requestedPanel));
    }

    static boolean requiresWindowSnapshot(View decor, boolean youtube) {
        // A hardware replay can reposition the live SurfaceView through its RenderNode position
        // listener. Clipping the backdrop doesn't prevent HWUI from visiting that node.
        return youtube && containsSurfaceView(decor);
    }

    private static boolean containsSurfaceView(View view) {
        if (view instanceof SurfaceView) return true;
        if (!(view instanceof ViewGroup group)) return false;

        for (int index = 0, count = group.getChildCount(); index < count; index++) {
            if (containsSurfaceView(group.getChildAt(index))) return true;
        }
        return false;
    }

    private boolean hasBackdrop() {
        return recorded != null && recorded.hasDisplayList();
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private void recordWindow() {
        if (!copyArea(requestedPanel, sourceDecor.getWidth(), sourceDecor.getHeight(), radius * 2, copiedArea)) {
            return;
        }

        float scale = copyScale(copiedArea);
        int width = Math.max(1, Math.round(copiedArea.width() * scale));
        int height = Math.max(1, Math.round(copiedArea.height() * scale));
        RenderNode node = newSampleNode("Glass menu window backdrop", copiedArea, width, height);
        RecordingCanvas canvas = node.beginRecording();
        try {
            canvas.scale((float) width / copiedArea.width(), (float) height / copiedArea.height());
            canvas.translate(-copiedArea.left, -copiedArea.top);
            sourceDecor.draw(canvas);
            // A SurfaceView can punch a transparent hole in the owner. Do not pass through a sharp
            // external video layer in that hole; composite only the owner's UI over its base color.
            canvas.drawColor(backgroundColor, PorterDuff.Mode.DST_OVER);
        } finally {
            node.endRecording();
        }
        recorded = node;
        renderVersion++;
    }

    private static float copyScale(Rect sample) {
        return Math.min(0.5f, (float) MAX_COPY_EDGE / Math.max(sample.width(), sample.height()));
    }

    private void requestCopy() {
        attemptedPanel.set(requestedPanel);
        refreshRequested = false;
        Rect sample = new Rect();
        if (!copyArea(requestedPanel, sourceDecor.getWidth(), sourceDecor.getHeight(), radius * 2, sample)) return;

        float scale = copyScale(sample);
        int width = Math.max(1, Math.round(sample.width() * scale));
        int height = Math.max(1, Math.round(sample.height() * scale));
        Bitmap bitmap = videoOnly ? null : Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Snapshot snapshot = new Snapshot(bitmap, width, height, sample, generation);
        pending = true;
        requestedAt = SystemClock.uptimeMillis();
        Handler handler = new Handler(Looper.getMainLooper());
        if (bitmap == null) {
            requestVideoOnly(snapshot, handler);
            return;
        }

        try {
            // The Window overload offsets its Rect by the window's surface insets in place.
            PixelCopy.request(source, new Rect(sample), bitmap, snapshot::onWindowCopied, handler);
        } catch (IllegalArgumentException ex) {
            pending = false;
            bitmap.recycle();
            Logger.printDebug(() -> "Glass menu source window is not ready for PixelCopy", ex);
            return;
        }

        // Both copies are in flight together. Callbacks only run after this message, so the join is safe.
        if (samplePlayerVideo) requestPlayerVideo(snapshot, handler);
    }

    private void requestVideoOnly(Snapshot snapshot, Handler handler) {
        if (samplePlayerVideo && requestPlayerVideo(snapshot, handler)) {
            // No window copy is in flight, so that half of the join is already complete.
            snapshot.onWindowCopied(PixelCopy.SUCCESS);
            return;
        }

        // Without the video behind it the panel has no backdrop, and the stock fill stays.
        pending = false;
        Logger.printDebug(() -> "Glass panel has no player video to copy");
    }

    private boolean copyIsCurrent(Rect sample, int requestGeneration) {
        return generation == requestGeneration && canSample(source)
                && !requestedPanel.isEmpty() && sample.contains(requestedPanel);
    }

    private void finishCopy(Snapshot snapshot, int result) {
        if (generation != snapshot.requestGeneration) {
            snapshot.recycle();
            return;
        }

        pending = false;
        if (result == PixelCopy.SUCCESS && copyIsCurrent(snapshot.sample, snapshot.requestGeneration)) {
            try {
                recordCopy(snapshot);
            } catch (RuntimeException ex) {
                snapshot.recycle();
                Logger.printException(() -> "Could not render the glass menu snapshot", ex);
            }
        } else {
            snapshot.recycle();
            if (result != PixelCopy.SUCCESS) {
                Logger.printDebug(() -> "Glass menu backdrop unavailable: PixelCopy result " + result);
            }
        }
        target.postInvalidateOnAnimation();
    }

    /** True when a copy of the video was requested; the snapshot then waits for it. */
    private boolean requestPlayerVideo(Snapshot snapshot, Handler handler) {
        int playerId = Utils.getResourceIdentifier(sourceDecor.getContext(), "player_view", "id");
        View player = playerId == 0 ? null : sourceDecor.findViewById(playerId);
        if (player == null || !player.isShown()) return false;

        List<SurfaceView> surfaces = new ArrayList<>(2);
        collectVideoSurfaces(player, surfaces);
        if (surfaces.size() != 1) return false;

        SurfaceView surface = surfaces.get(0);
        if (!hasUntransformedSurfaceBounds(surface, sourceDecor)) return false;

        Rect frame = surface.getHolder().getSurfaceFrame();
        if (frame.isEmpty() || surface.getWidth() <= 0 || surface.getHeight() <= 0) return false;

        Rect visible = new Rect();
        Point globalOrigin = new Point();
        if (!surface.getGlobalVisibleRect(visible, globalOrigin)) return false;
        sourceDecor.getLocationOnScreen(sourceLocation);
        surface.getLocationOnScreen(targetLocation);
        int left = targetLocation[0] - sourceLocation[0];
        int top = targetLocation[1] - sourceLocation[1];
        Rect viewBounds = new Rect(left, top, left + surface.getWidth(), top + surface.getHeight());
        visible.offset(left - globalOrigin.x, top - globalOrigin.y);
        if (!visible.intersect(snapshot.sample) || !visible.intersect(viewBounds)) return false;

        Rect crop = new Rect();
        mapVideoCrop(visible, viewBounds, frame.width(), frame.height(), crop);
        Rect destination = new Rect();
        mapVideoCrop(visible, snapshot.sample, snapshot.width, snapshot.height, destination);
        if (crop.isEmpty() || destination.isEmpty()) return false;

        Bitmap video = Bitmap.createBitmap(destination.width(), destination.height(), Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request(surface, crop, video, snapshot::onVideoCopied, handler);
            snapshot.expectVideo(video, destination);
            return true;
        } catch (IllegalArgumentException ex) {
            video.recycle();
            return false;
        }
    }

    private static void collectVideoSurfaces(View view, List<SurfaceView> surfaces) {
        if (surfaces.size() > 1 || view.getVisibility() != View.VISIBLE || view.getAlpha() != 1f) return;
        if (view instanceof SurfaceView surface && surface.getHolder().getSurface().isValid()) {
            surfaces.add(surface);
        } else if (view instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                collectVideoSurfaces(group.getChildAt(index), surfaces);
            }
        }
    }

    private static boolean hasUntransformedSurfaceBounds(SurfaceView surface, View decor) {
        for (Object node = surface; node instanceof View view; node = view.getParent()) {
            if (!view.getMatrix().isIdentity()) return false;
            if (view == decor) return true;
        }
        return false;
    }

    /** Remaps an in-bounds crop without dropping the outermost fractional pixel. */
    static void mapVideoCrop(Rect visible, Rect bounds, int width, int height, Rect crop) {
        crop.set((int) ((long) (visible.left - bounds.left) * width / bounds.width()),
                (int) ((long) (visible.top - bounds.top) * height / bounds.height()),
                ceilScale(visible.right - bounds.left, width, bounds.width()),
                ceilScale(visible.bottom - bounds.top, height, bounds.height()));
    }

    private static int ceilScale(int offset, int destination, int source) {
        return (int) (((long) offset * destination + source - 1) / source);
    }

    /** Clips the panel in the owning activity's coordinate space; an empty intersection stays stock. */
    static boolean clipToSource(Rect panel, int sourceWidth, int sourceHeight) {
        return !panel.isEmpty() && panel.intersect(0, 0, sourceWidth, sourceHeight);
    }

    /** The blur may sample beyond the visible panel, but never outside the activity surface. */
    static boolean copyArea(Rect panel, int sourceWidth, int sourceHeight, int padding, Rect result) {
        result.set(panel);
        if (!clipToSource(result, sourceWidth, sourceHeight)) {
            result.setEmpty();
            return false;
        }

        result.set(Math.max(0, result.left - padding), Math.max(0, result.top - padding),
                Math.min(sourceWidth, result.right + padding), Math.min(sourceHeight, result.bottom + padding));
        return true;
    }

    private RenderNode newSampleNode(String name, Rect sample, int width, int height) {
        // Downsample the RenderEffect and its working surface as well as the source.
        RenderNode node = new RenderNode(name);
        node.setPosition(0, 0, width, height);
        node.setRenderEffect(RenderEffect.createBlurEffect(
                (float) radius * width / sample.width(), (float) radius * height / sample.height(),
                Shader.TileMode.CLAMP));
        return node;
    }

    private void recordCopy(Snapshot snapshot) {
        RenderNode node = newSampleNode("Glass menu snapshot", snapshot.sample, snapshot.width, snapshot.height);
        RecordingCanvas canvas = node.beginRecording();
        try {
            canvas.drawColor(backgroundColor);
            // The player Surface is behind transparent holes in the Activity's own buffer.
            if (snapshot.video != null) canvas.drawBitmap(snapshot.video, null, snapshot.videoDestination, null);
            if (snapshot.bitmap != null) canvas.drawBitmap(snapshot.bitmap, 0, 0, null);
        } finally {
            node.endRecording();
        }
        recorded = node;
        copiedArea.set(snapshot.sample);
        renderVersion++;
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private void recordLocal(Rect panel) {
        localPanel.set(panel);
        offsetX = targetLocation[0];
        offsetY = targetLocation[1];
        if (panel.width() > MAX_LOCAL_EDGE || panel.height() > MAX_LOCAL_EDGE) {
            recorded = null;
            return;
        }

        // The playlist overlay's own list and close bar are both in foreground; never record either one.
        siblings.clear();
        testBounds.set(panel);
        testBounds.offset(targetLocation[0], targetLocation[1]);
        collectBehind(foreground, testBounds, 0);
        if (siblings.isEmpty()) {
            recorded = null;
            return;
        }

        RenderNode node = recorded != null ? recorded : new RenderNode("Glass menu in-window backdrop");
        if (localBackdrop == null) localBackdrop = new GlassBackdrop("Glass menu panel", radius);
        node.setPosition(panel.left, panel.top, panel.right, panel.bottom);
        RecordingCanvas canvas = node.beginRecording();
        try {
            canvas.translate(-panel.left, -panel.top);
            recordingArea.set(panel);
            recordingArea.inset(-radius, -radius);
            localBackdrop.draw(canvas, target, siblings, recordingArea, backgroundColor);
        } finally {
            node.endRecording();
            siblings.clear();
        }
        recorded = node;
        renderVersion++;
    }

    private void collectBehind(View branch, Rect panelOnScreen, int depth) {
        if (depth >= 24 || !(branch.getParent() instanceof ViewGroup parent)) return;

        collectBehind(parent, panelOnScreen, depth + 1);
        for (int index = 0, count = parent.getChildCount(); index < count; index++) {
            View sibling = parent.getChildAt(index);
            if (sibling == branch) break;
            if (!sibling.isShown() || sibling.getAlpha() != 1f || sibling.getZ() > branch.getZ()) continue;

            sibling.getLocationOnScreen(sourceLocation);
            int left = sourceLocation[0];
            int top = sourceLocation[1];
            if (panelOnScreen.intersects(left, top, left + sibling.getWidth(), top + sibling.getHeight())) {
                siblings.add(sibling);
            }
        }
    }

    void draw(Canvas canvas) {
        RenderNode node = recorded;
        if (node == null || !node.hasDisplayList()) return;
        if (liveTree) {
            canvas.drawRenderNode(node);
        } else {
            int save = canvas.save();
            int relativeX = offsetX - copiedArea.left;
            int relativeY = offsetY - copiedArea.top;
            canvas.clipRect(requestedPanel.left + relativeX, requestedPanel.top + relativeY,
                    requestedPanel.right + relativeX, requestedPanel.bottom + relativeY);
            canvas.translate(offsetX, offsetY);
            canvas.scale((float) copiedArea.width() / node.getWidth(), (float) copiedArea.height() / node.getHeight());
            canvas.drawRenderNode(node);
            canvas.restoreToCount(save);
        }
    }

    int renderVersion() {
        return renderVersion;
    }

    void clear() {
        generation++;
        renderVersion++;
        pending = false;
        refreshRequested = false;
        requestedPanel.setEmpty();
        attemptedPanel.setEmpty();
        copiedArea.setEmpty();
        localPanel.setEmpty();
        localBackdrop = null;
        recorded = null;
    }

    /** The window's PixelCopy data and the player's SurfaceView data land together, in one frame. */
    private final class Snapshot {
        @Nullable private final Bitmap bitmap;
        private final int width;
        private final int height;
        private final Rect sample;
        private final int requestGeneration;
        @Nullable private Bitmap video;
        @Nullable private Rect videoDestination;
        private int result = PixelCopy.ERROR_UNKNOWN;
        private int outstanding = 1;

        /** A null bitmap means the video alone is the backdrop. */
        Snapshot(@Nullable Bitmap bitmap, int width, int height, Rect sample, int requestGeneration) {
            this.bitmap = bitmap;
            this.width = width;
            this.height = height;
            this.sample = sample;
            this.requestGeneration = requestGeneration;
        }

        void expectVideo(Bitmap video, Rect destination) {
            this.video = video;
            videoDestination = destination;
            outstanding++;
        }

        void onWindowCopied(int result) {
            this.result = result;
            complete();
        }

        void onVideoCopied(int result) {
            if (result != PixelCopy.SUCCESS && video != null) {
                video.recycle();
                video = null;
                videoDestination = null;
                // Beside a window copy the picture is optional; alone it is the whole backdrop.
                if (bitmap == null) this.result = result;
            }
            complete();
        }

        void recycle() {
            if (bitmap != null) bitmap.recycle();
            if (video != null) video.recycle();
        }

        private void complete() {
            if (--outstanding > 0) return;

            finishCopy(this, result);
        }
    }
}
