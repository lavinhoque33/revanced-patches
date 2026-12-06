/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-05.
 * Written by lavinhoque33, 2026-11-15.
 */
package app.morphe.extension.music.patches.smartshuffle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import app.morphe.extension.music.patches.MusicTestEnv;
import app.morphe.extension.music.settings.SmartShuffleSettings;
import app.morphe.extension.shared.settings.BaseAppSettings;
import app.morphe.extension.shared.settings.preference.LogBufferManager;
import app.morphe.extension.shared.utils.Utils;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SmartShuffleManagerTest {
    @Before
    public void setUp() throws IOException {
        Utils.setContext(RuntimeEnvironment.getApplication());
        MusicTestEnv.install(RuntimeEnvironment.getApplication());
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @Test
    public void toggleIsOffByDefaultAndBothDirectionsAreStored() {
        SmartShuffleSettings.smartShuffleEnabled.setValue(false);
        assertFalse(SmartShuffleSettings.smartShuffleEnabled.getValue());

        SmartShuffleManager.setEnabled(true);
        assertTrue(SmartShuffleSettings.smartShuffleEnabled.getValue());

        SmartShuffleManager.setEnabled(false);
        assertFalse(SmartShuffleSettings.smartShuffleEnabled.getValue());
    }

    @Test
    public void unpatchedNativeSupportKeepsSmartShuffleOffEvenWhenTheToggleIsOn() {
        SmartShuffleSettings.smartShuffleEnabled.setValue(true);
        try {
            assertFalse("Only the patch may make the native queue supported", SmartShuffleNative.supported());
            assertFalse(SmartShuffleManager.isEnabled());
        } finally {
            SmartShuffleSettings.smartShuffleEnabled.setValue(false);
        }
    }

    @Test
    public void debugMessagesAreNotBuiltBeforeAnApplicationContextExists() throws Exception {
        Field contextField = field(Utils.class, "context");
        Object previous = contextField.get(null);
        contextField.set(null, null);
        try {
            SmartShuffleManager.debug(() -> {
                throw new AssertionError("Startup must not initialize settings or emit Smart Shuffle logs");
            });
        } finally {
            contextField.set(null, previous);
        }
    }

    @Test
    public void logIdentifiersPreserveOnlyBoundedSingleLineIdsAndFixedLabels() {
        assertEquals("PL-source_123", SmartShuffleManager.logId("PL-source_123"));
        assertEquals("playlist-song", SmartShuffleManager.logId("playlist-song"));
        assertEquals("none", SmartShuffleManager.logId(null));
        assertEquals("none", SmartShuffleManager.logId(""));
        assertEquals("redacted", SmartShuffleManager.logId("playlist\nAuthorization: secret"));
        assertEquals("redacted", SmartShuffleManager.logId("https://example.test/?params=secret"));
        assertEquals("redacted", SmartShuffleManager.logId("opaque%3D"));
        assertEquals("redacted", SmartShuffleManager.logId("x".repeat(129)));
    }

    @Test
    public void lostDefaultNetworkIsOfflineWithoutRequeryAndRepeatedCallbacksAreLogged() throws Exception {
        Map<Field, Object> previousState = new HashMap<>();
        boolean previousDebug = BaseAppSettings.debug.getValue();
        AtomicLong cancellations = (AtomicLong) field(SmartShuffleNative.class, "cancellations").get(null);
        long previousCancellation = cancellations.get();
        try {
            BaseAppSettings.debug.setValue(true);
            for (String name : new String[]{"online", "revision", "pending", "active", "policy"}) {
                Field field = field(SmartShuffleManager.class, name);
                previousState.put(field, field.get(null));
                field.set(null, switch (name) {
                    case "online" -> true;
                    case "revision" -> 40L;
                    case "pending" -> new SmartShuffleStart("PLsource", 40);
                    default -> null;
                });
            }
            Collection<?> logs = (Collection<?>) field(LogBufferManager.class, "logBuffer").get(null);
            long callbacks = countNetworkCallbackLines(logs);

            var observer = new SmartShuffleManager.NetworkObserver(null);
            observer.onLost(null);
            observer.onLost(null);
            observer.onCapabilitiesChanged(null, null);

            for (Field field : previousState.keySet()) {
                switch (field.getName()) {
                    case "online" -> assertFalse(field.getBoolean(null));
                    case "revision" -> assertEquals(41, field.getLong(null));
                    case "pending" -> assertNull(field.get(null));
                }
            }
            assertEquals(previousCancellation + 1, cancellations.get());
            assertEquals(callbacks + 3, countNetworkCallbackLines(logs));
        } finally {
            for (var entry : previousState.entrySet()) entry.getKey().set(null, entry.getValue());
            cancellations.set(previousCancellation);
            BaseAppSettings.debug.setValue(previousDebug);
        }
    }

    private static long countNetworkCallbackLines(Collection<?> logs) {
        return logs.stream().filter(line -> ((String) line).contains("Smart Shuffle network callback=")).count();
    }
}
