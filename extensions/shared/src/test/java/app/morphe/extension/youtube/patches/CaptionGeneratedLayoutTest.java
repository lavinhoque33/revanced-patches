/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches;

import android.text.StaticLayout;
import android.text.TextPaint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CaptionGeneratedLayoutTest {
    @Test
    public void narrowKoreanCueUsesWholeWordsInsteadOfAnEmergencyWordBreak() {
        TextPaint paint = captionPaint();
        String word = "늦더라도";
        String text = word + " 갑니다.";
        int width = (int) Math.ceil(paint.measureText(word) * .9f);
        StaticLayout layout = layout(text, paint, width);

        assertEquals(2, layout.getLineCount());
        assertTrue(layout.getPaint().getTextSize() < paint.getTextSize());
        assertTrue(layout.getPaint().getTextSize() >= paint.getTextSize() * .8f);
        assertUnbrokenText(text, layout);
    }

    @Test
    public void denseProviderRowUsesMoreLinesInsteadOfShrinkingBelowEightyPercent() {
        TextPaint paint = captionPaint();
        String text = "행복은 우리 자신에게 달려 있습니다, 늦더라도 시장은 계속 성장하고 있습니다.";
        int width = (int) Math.ceil(paint.measureText("늦더라도 시장은"));
        StaticLayout layout = layout(text, paint, width);

        assertTrue(layout.getLineCount() >= 3);
        assertEquals(paint.getTextSize() * .8f, layout.getPaint().getTextSize(), 0);
        assertEquals(paint.getTextScaleX(), layout.getPaint().getTextScaleX(), 0);
        assertUnbrokenText(text, layout);
    }

    @Test
    public void anIndivisibleWordWiderThanTheViewportIsNotSplit() {
        TextPaint paint = captionPaint();
        String word = "늦더라도";
        int width = (int) (paint.measureText(word) * .65f);
        StaticLayout layout = layout(word + " 갑니다.", paint, width);

        assertEquals(2, layout.getLineCount());
        assertEquals(paint.getTextSize() * .8f, layout.getPaint().getTextSize(), 0);
        assertUnbrokenText(word + " 갑니다.", layout);
    }

    @Test
    public void nativeAndRefreshedWindowsReuseTheSameGeneratedCueGeometry() {
        var rows = CaptionSessionTest.generatedRows(0, 2400, 2400, 5000);
        var session = new CaptionSession(rows, "en", "ko", null,
                (from, to, batch) -> java.util.List.of("늦더라도 계속해서 읽을 수 있습니다.", "다음 문장이 나옵니다."),
                Runnable::run, () -> {}, () -> {});
        session.demand(0);
        TextPaint paint = captionPaint();
        int width = (int) Math.ceil(paint.measureText("늦더라도 계속해서 읽을"));
        int epoch = session.presentationEpoch();
        var first = session.presentGenerated(100, epoch, 6000, CaptionDisplayPlan.FALLBACK_FIT);
        StaticLayout nativeLayout = session.layouts.get(true, first.firstKey, first.primary, width, paint);

        session.advancePresentation(900);
        var refreshed = session.presentGenerated(800, epoch, 6000, CaptionDisplayPlan.FALLBACK_FIT);
        StaticLayout refreshedLayout = session.layouts.get(true, refreshed.firstKey, refreshed.primary, width,
                new TextPaint(paint));
        assertSame(nativeLayout, refreshedLayout);
        assertUnbrokenText(first.primary, refreshedLayout);

        StaticLayout wider = session.layouts.get(true, refreshed.firstKey, refreshed.primary, width + 1, paint);
        assertNotSame(refreshedLayout, wider);
        paint.setTextSize(24);
        StaticLayout resized = session.layouts.get(true, refreshed.firstKey, refreshed.primary, width + 1, paint);
        assertNotSame(wider, resized);
        assertEquals(24, resized.getPaint().getTextSize(), 0);
    }

    @Test
    public void generatedCarrierHasNoSourceTextButNativeAuthoredWindowKeepsIt() {
        var state = new StableCaptionBlocks.State(false);
        state.translation = new CaptionSession(CaptionSessionTest.generatedRows(0, 2000), "en", "ko", null,
                (from, to, batch) -> java.util.List.of("번역"), Runnable::run, () -> {}, () -> {});
        String source = "Mannheim. Though almost half";
        var generated = new StableCaptionBlocks.Frame(state, 1000, 1000);
        var authored = new StableCaptionBlocks.Frame(state, 1000, 1, 0, true);

        CharSequence carrier = StableCaptionBlocks.carryFrame(source, generated);
        assertSame(generated, StableCaptionBlocks.frameOf(carrier));
        assertEquals(0, captionPaint().measureText(carrier, 0, carrier.length()), 0);
        assertEquals(source, StableCaptionBlocks.carryFrame(source, authored).toString());
    }

    private static TextPaint captionPaint() {
        TextPaint paint = new TextPaint();
        paint.setTextSize(32);
        return paint;
    }

    private static StaticLayout layout(String text, TextPaint paint, int width) {
        return StableCaptionBlocks.generatedLayout(text, paint, width,
                (lines, sized) -> StaticLayout.Builder.obtain(lines, 0, lines.length(), sized, width).build());
    }

    private static void assertUnbrokenText(String original, StaticLayout layout) {
        CharSequence visible = layout.getText();
        var lines = new java.util.StringJoiner(" ");
        for (int i = 0; i < layout.getLineCount(); i++) {
            lines.add(visible.subSequence(layout.getLineStart(i), layout.getLineEnd(i)).toString().strip());
        }
        assertEquals(original, lines.toString());
    }
}
