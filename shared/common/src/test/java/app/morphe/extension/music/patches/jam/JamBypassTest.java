/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.jam;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.After;
import org.junit.Test;

/** A hook that skips its work for the extension's own calls must skip exactly one call, on one thread. */
public class JamBypassTest {

    @After
    public void clear() {
        JamBypass.take();
    }

    @Test
    public void takeIsFalseUntilACallIsMarked() {
        assertFalse(JamBypass.take());
    }

    @Test
    public void aMarkSkipsExactlyOneCall() {
        JamBypass.next();

        assertTrue(JamBypass.take());
        assertFalse("the next stock call must run its hook again", JamBypass.take());
    }

    @Test
    public void aMarkDoesNotLeakToAnotherThread() throws InterruptedException {
        JamBypass.next();
        AtomicBoolean other = new AtomicBoolean(true);

        Thread thread = new Thread(() -> other.set(JamBypass.take()));
        thread.start();
        thread.join();

        assertFalse("a hook running on another thread must not consume this thread's mark", other.get());
        assertTrue(JamBypass.take());
    }
}
