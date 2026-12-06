/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Written by lavinhoque33, 2026-10-24
 * Modified by lavinhoque33, 2026-12-04
 */
package app.morphe.extension.music.patches;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.music.patches.CrossfadeManager.FadeCurve;
import app.morphe.extension.music.settings.PlayerSettings;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Logger;
import app.reseam.runtime.Export;

/** Applies independent track-edge gains to the app's native, already normalized volume. */
public final class FadeManager {
    private static final long PLAYING_TICK_MS = 25;
    private static final long STALLED_TICK_MS = 250;
    private static final long DISABLED_TICK_MS = 500;
    private static final float GAIN_STEPS = 256f;

    // The master setting applies at restart. A saved value cannot suppress fades when crossfade wasn't installed.
    private static final boolean CROSSFADE_ON =
            CrossfadeManager.isCrossfadeAvailable() && PlayerSettings.crossfadeEnabled.getValue();

    private static final Map<FadePlayer, PlayerState> players = new WeakHashMap<>();
    private static final ArrayList<FadePlayer> tickPlayers = new ArrayList<>();
    private static final ArrayList<PlayerState> tickStates = new ArrayList<>();
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final Runnable tickRunnable = FadeManager::tick;
    private static boolean scheduled;

    private FadeManager() {}

    private static final class PlayerState {
        float appVolume = 1f;
        float gain = 1f;
        long lastPosition = -1;
        boolean initialized;
        boolean applyingFade;
    }

    /** Invoked at the initialized returns of the native player constructors. */
    @Export
    public static void initializeExoPlayer(FadePlayer player) {
        if (CROSSFADE_ON) return;

        synchronized (players) {
            players.computeIfAbsent(player, ignored -> new PlayerState()).initialized = true;
            if (!scheduled) {
                scheduled = true;
                handler.post(tickRunnable);
            }
        }
    }

    /** Invoked at the native volume setter, including when a tick reapplies that setter. */
    @Export
    public static float onSetVolume(FadePlayer player, float volume) {
        if (CROSSFADE_ON) return volume;

        final PlayerState state;
        synchronized (players) {
            state = players.computeIfAbsent(player, ignored -> new PlayerState());
        }
        if (state.applyingFade) return volume;

        state.appVolume = volume;
        if (!state.initialized) return volume;

        final long fadeInMs = fadeInMs();
        final long fadeOutMs = fadeOutMs();
        try {
            state.gain = fadeInMs == 0 && fadeOutMs == 0 ? 1f
                    : computeGain(player.patch_getPositionMs(), player.patch_getDurationMs(),
                            fadeInMs, fadeOutMs, curve());
            return volume * state.gain;
        } catch (IllegalStateException ex) {
            forgetPlayer(player, ex);
            return volume;
        }
    }

    private static void tick() {
        synchronized (players) {
            for (var entry : players.entrySet()) {
                final PlayerState state = entry.getValue();
                if (!state.initialized) continue;
                tickPlayers.add(entry.getKey());
                tickStates.add(state);
            }
        }
        final long fadeInMs = fadeInMs();
        final long fadeOutMs = fadeOutMs();
        final boolean enabled = fadeInMs != 0 || fadeOutMs != 0;
        final FadeCurve curve = enabled ? curve() : null;
        boolean moving = false;
        try {
            for (int i = 0; i < tickPlayers.size(); i++) {
                final FadePlayer player = tickPlayers.get(i);
                final PlayerState state = tickStates.get(i);
                try {
                    float gain = 1f;
                    if (enabled) {
                        final long position = player.patch_getPositionMs();
                        gain = computeGain(position, player.patch_getDurationMs(), fadeInMs, fadeOutMs, curve);
                        moving |= position != state.lastPosition;
                        state.lastPosition = position;
                    }
                    applyGain(player, state, gain);
                } catch (IllegalStateException ex) {
                    forgetPlayer(player, ex);
                }
            }
        } finally {
            tickPlayers.clear();
            tickStates.clear();
            synchronized (players) {
                if (players.isEmpty()) {
                    scheduled = false;
                } else {
                    handler.postDelayed(tickRunnable, enabled ? (moving ? PLAYING_TICK_MS : STALLED_TICK_MS)
                            : DISABLED_TICK_MS);
                }
            }
        }
    }

    private static void forgetPlayer(FadePlayer player, IllegalStateException ex) {
        // A released player or an ExoPlayer bound to another application looper can't use these clock hooks.
        synchronized (players) {
            players.remove(player);
        }
        Logger.printDebug(() -> "Track fade player clock unavailable: " + ex);
    }

    private static void applyGain(FadePlayer player, PlayerState state, float gain) {
        if (gain == state.gain) return;

        state.gain = gain;
        state.applyingFade = true;
        try {
            player.patch_setFadeVolume(state.appVolume * gain);
        } finally {
            state.applyingFade = false;
        }
    }

    private static long fadeInMs() {
        return PlayerSettings.fadeInEnabled.getValue() ? SettingValues.intValue(PlayerSettings.fadeInDuration) * 1000L
                : 0;
    }

    private static long fadeOutMs() {
        return PlayerSettings.fadeOutEnabled.getValue() ? SettingValues.intValue(PlayerSettings.fadeOutDuration) * 1000L
                : 0;
    }

    private static FadeCurve curve() {
        return SettingValues.enumValue(PlayerSettings.crossfadeCurve, FadeCurve.class);
    }

    private static float computeGain(long position, long duration, long fadeInMs, long fadeOutMs, FadeCurve curve) {
        if (position < 0) return 1f;
        if (duration <= 0) fadeOutMs = 0;

        // Shorten both edges proportionally instead of making the envelopes overlap.
        final long totalMs = fadeInMs + fadeOutMs;
        if (duration > 0 && totalMs > duration) {
            fadeInMs = fadeInMs * duration / totalMs;
            fadeOutMs = duration - fadeInMs;
        }

        float gain = 1f;
        if (position < fadeInMs) {
            gain = curve.in((float) position / fadeInMs);
        } else if (fadeOutMs > 0 && duration - position < fadeOutMs) {
            gain = curve.out(1f - (float) Math.max(0, duration - position) / fadeOutMs);
        }
        return Math.round(gain * GAIN_STEPS) / GAIN_STEPS;
    }
}
