// Modified by lavinhoque33, 2026-12-03.

package app.morphe.extension.shared.patches.components;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import app.morphe.extension.shared.patches.components.LithoFilterPatch.ElementBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public class LithoElementBufferTest {
    @Test
    public void nestedConversionCannotChangeTheBytesReadByItsParent() {
        ElementBuffer outer = new ElementBuffer("yt_fill_spark", null);
        ElementBuffer nested = new ElementBuffer("yt_outline_share", null);
        byte[] bytes = outer.read(element -> {
            assertArrayEquals(bytes("yt_outline_share"), nested.read(LithoElementBufferTest::bytes));
            return bytes(element);
        });

        assertArrayEquals(bytes("yt_fill_spark"), bytes);
        assertSame(bytes, outer.read(element -> { throw new AssertionError("encoded twice"); }));
    }

    @Test
    public void failedEncoderDoesNotRetainOrRetryTheElement() {
        ElementBuffer broken = new ElementBuffer("previous element", null);
        assertThrows(IllegalStateException.class, () -> broken.read(element -> { throw new IllegalStateException(); }));
        assertArrayEquals(new byte[0], broken.read(element -> { throw new AssertionError("encoded twice"); }));
        assertArrayEquals(bytes("next"), new ElementBuffer("next", null).read(LithoElementBufferTest::bytes));
    }

    private static byte[] bytes(Object text) {
        return text.toString().getBytes(StandardCharsets.US_ASCII);
    }
}
