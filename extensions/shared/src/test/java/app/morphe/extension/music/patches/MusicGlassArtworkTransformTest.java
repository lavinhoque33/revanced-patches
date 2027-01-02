/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.patches;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A drag of the player as Music does it on a 1080 by 2400 screen: the card moves up with the player page, stays
 * visible for a moment and fades, while the app grows the artwork from its miniplayer to the open player, easing
 * out with what is left of the drag. The layouts are the ones traced on Music 9.45 and 9.50, and of narrower ones.
 * What shows is checked from the transform and the cut of the view.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class MusicGlassArtworkTransformTest {
    private static final int WIDTH = 1080;
    private static final int HEIGHT = 2400;
    private static final int REST_TOP = 2022;
    private static final int BAR_TOP = 2211;
    private static final int CARD_HEIGHT = 168;
    private static final int FLOATING_ROOM = 189;
    private static final int SLOT = 126;
    private static final int INSET = 60;
    /**
     * The drag by which the card has faded out.
     */
    private static final int FADE = 500;

    /**
     * The left, top, width and height of the artwork in the miniplayer of the app and in the open player of
     * Music 9.45 and 9.50, which fills the width of the page with a portrait, and of a video, all in the page.
     */
    private static final int[] MINI = {62, 21, 126, 126};
    private static final int[] SONG_945 = {53, 330, 974, 974};
    private static final int[] SONG_950 = {0, 0, 1080, 1440};
    private static final int[] VIDEO = {0, 416, 1080, 608};
    /**
     * An artwork narrower than half the page, as beside the controls of a wide window.
     */
    private static final int[] NARROW = {96, 300, 420, 420};
    private static final int[][] OPEN = {SONG_945, SONG_950, VIDEO, NARROW};
    /**
     * The drags traced on an emulator, as the top of the page and the left, top, width and height of the artwork.
     */
    private static final int[][] TRACE_945 = {
            {2020, 62, 21, 127, 127}, {2008, 62, 25, 137, 137}, {2002, 62, 27, 142, 142},
            {1995, 62, 29, 148, 148}, {1974, 62, 35, 165, 165}, {1898, 61, 57, 226, 226},
            {1827, 61, 77, 281, 281}, {1758, 60, 96, 332, 332}, {1689, 59, 114, 382, 382},
            {1602, 59, 136, 441, 441}, {1522, 58, 154, 493, 493}, {1446, 58, 171, 540, 540},
            {1374, 57, 187, 582, 582}, {1303, 57, 201, 621, 621}, {1231, 56, 215, 659, 659},
            {1165, 56, 227, 692, 692}, {1083, 55, 241, 730, 730}, {1015, 55, 252, 760, 760},
            {38, 53, 329, 973, 973},
    };
    private static final int[][] TRACE_950 = {
            {2020, 62, 20, 127, 128}, {2010, 62, 20, 137, 141}, {2004, 61, 20, 142, 149},
            {1998, 61, 20, 148, 157}, {1970, 59, 19, 174, 192}, {1898, 55, 18, 239, 282},
            {1831, 51, 17, 297, 362}, {1764, 47, 15, 353, 439}, {1692, 44, 14, 411, 519},
            {1605, 39, 13, 478, 612}, {1535, 36, 12, 530, 682}, {1463, 32, 10, 580, 752},
            {1386, 29, 9, 631, 822}, {1305, 26, 8, 682, 892}, {1214, 22, 7, 736, 966},
            {1141, 20, 6, 776, 1021}, {1058, 17, 5, 818, 1080}, {976, 14, 4, 857, 1133}, {122, 0, 0, 1076, 1435},
            {0, 0, 0, 1080, 1440},
    };
    /**
     * Layouts the app had the artwork in for a frame or a few, far from its place in the drag.
     */
    private static final int[][] ELSEWHERE = {{0, -33, 1080, 1080}, {0, -33, 1080, 2400}, {62, 23, 132, 132}};

    private final MusicGlassArtworkTransform transform = new MusicGlassArtworkTransform();
    private final MusicGlassArtworkTransform.Handoff handoff = new MusicGlassArtworkTransform.Handoff();
    private FrameLayout page;
    private View artwork;
    private int[] open = SONG_945;
    private int barTop = BAR_TOP;
    private int floatingRoom = FLOATING_ROOM;
    private int cardTop = REST_TOP;

    @Before
    public void setUp() {
        page = new FrameLayout(RuntimeEnvironment.getApplication());
        page.layout(0, 0, WIDTH, HEIGHT);
        artwork = new View(RuntimeEnvironment.getApplication());
        page.addView(artwork);
    }

    @Test
    public void collapsedArtworkRestsInTheCard() {
        assertArrayEquals(slot(REST_TOP), drag(0), 0.5f);
    }

    @Test
    public void firstExpandOfTheTracedPlayersFollowsTheAppFromTheCard() {
        for (int[][] trace : new int[][][]{TRACE_945, TRACE_950}) {
            handoff.reset();
            open = trace == TRACE_945 ? SONG_945 : SONG_950;
            float[] previous = drag(0);
            for (int[] row : trace) {
                final int travel = REST_TOP - row[0];
                final int[] layout = {row[1], row[2], row[3], row[4]};
                final float[] bounds = frame(travel, layout);

                assertArrayEquals("at " + travel, expected(travel), bounds, 7f);
                assertGrowsAndRises(travel, previous, bounds);
                previous = bounds;
            }
            // Open, what shows is where the app has it, with no step when it gets its artwork back.
            assertArrayEquals(stock(REST_TOP), previous, 40f);
            assertArrayEquals(stock(REST_TOP), drag(REST_TOP), 2f);
            assertAsTheAppLeftIt();
        }
    }

    @Test
    public void everyExpandOnlyGrowsAndRisesToTheOpenPlayer() {
        for (int[] target : OPEN) {
            open = target;
            for (boolean seen : new boolean[]{false, true}) {
                handoff.reset();
                if (seen) drag(REST_TOP);

                float[] previous = drag(0);
                for (int travel = 6; travel <= REST_TOP; travel += 6) {
                    final float[] bounds = drag(travel);
                    assertArrayEquals("at " + travel, expected(travel), bounds, 7f);
                    assertGrowsAndRises(travel, previous, bounds);
                    assertContinuous(travel, previous, bounds, 16);
                    previous = bounds;
                }
                assertArrayEquals(stock(REST_TOP), drag(REST_TOP), 2f);
                for (int travel = REST_TOP; travel >= 0; travel -= 6) {
                    assertArrayEquals("back at " + travel, expected(travel), drag(travel), 7f);
                }
            }
        }
    }

    @Test
    public void framesWhereTheAppLaysTheArtworkOutElsewhereDoNotShow() {
        for (int[] target : OPEN) {
            open = target;
            for (boolean seen : new boolean[]{false, true}) {
                for (int[] elsewhere : ELSEWHERE) {
                    handoff.reset();
                    if (seen) drag(REST_TOP);

                    // Up, with one frame and then three frames in a row laid out elsewhere, then held,
                    // turned back and let go.
                    for (int i = 0; i <= 200; i++) {
                        final boolean odd = i > 10 && (i % 20 == 5 || i % 20 >= 12 && i % 20 <= 14);
                        assertArrayEquals("up at " + i * 6, expected(i * 6),
                                odd ? frame(i * 6, elsewhere) : drag(i * 6), 7f);
                    }
                    for (int i = 200; i >= 0; i--) {
                        assertArrayEquals("down at " + i * 6, expected(i * 6),
                                i % 20 == 5 ? frame(i * 6, elsewhere) : drag(i * 6), 7f);
                    }
                }
            }
        }
    }

    @Test
    public void shapeSeenOpenBeforeTheRestDoesNotShowInTheNextDrag() {
        for (int[] before : OPEN) {
            for (int[] after : OPEN) {
                handoff.reset();
                open = before;
                drag(REST_TOP);
                // A song or a video of another shape comes on while the player is collapsed.
                open = after;

                float[] previous = drag(0);
                for (int travel = 6; travel <= REST_TOP; travel += 6) {
                    final float[] bounds = drag(travel);
                    assertArrayEquals("at " + travel, expected(travel), bounds, 7f);
                    assertGrowsAndRises(travel, previous, bounds);
                    assertContinuous(travel, previous, bounds, 16);
                    previous = bounds;
                }
                assertArrayEquals(stock(REST_TOP), drag(REST_TOP), 2f);
            }
        }
    }

    @Test
    public void slowDragPaintsAnArtworkWhichOnlyGrowsAndRetracesItOnTheWayBack() {
        for (int[] target : OPEN) {
            handoff.reset();
            open = target;

            final float[][] up = new float[REST_TOP + 1][];
            up[0] = drag(0);
            for (int travel = 1; travel <= REST_TOP; travel++) {
                up[travel] = drag(travel);
                assertGrowsAndRises(travel, up[travel - 1], up[travel]);
            }
            for (int travel = REST_TOP; travel >= 0; travel--) {
                assertArrayEquals("back at " + travel, up[travel], drag(travel), 3f);
            }
        }
    }

    @Test
    public void recordedDragsPaintAnArtworkWhichFollowsThemThroughReleaseAndBack() throws IOException {
        for (String trace : new String[]{"9.50.51", "9.45.51", "9.50.51-merged"}) {
            final List<float[]> recorded = recorded(trace);
            // The first drag up, to the open player if it got there, and the same way back.
            int top = 0;
            while (top < recorded.size() - 1 && recorded.get(top)[1] != 0) top++;
            final List<float[]> thereAndBack = new ArrayList<>(recorded.subList(0, top + 1));
            final List<float[]> back = new ArrayList<>(thereAndBack);
            Collections.reverse(back);
            thereAndBack.addAll(back);

            // A merged card needs the glass navigation bar, the others are also used without.
            final boolean[] navigation = trace.endsWith("merged") ? new boolean[]{true} : new boolean[]{true, false};
            for (boolean glassNavigation : navigation) {
                handoff.reset();
                replay(recorded, glassNavigation);
                handoff.reset();
                replay(thereAndBack, glassNavigation);
            }
        }
    }

    @Test
    public void firstDragWhichStartsElsewhereGrowsWithoutAJumpAndComesBack() throws IOException {
        final List<float[]> start = recorded("9.50.51").subList(0, 16);
        for (int[] elsewhere : ELSEWHERE) {
            final List<float[]> drags = new ArrayList<>();
            for (float[] row : start) drags.add(row.clone());
            // The first three frames which move have the artwork elsewhere.
            for (int i = 0; i < 3; i++) {
                for (int side = 0; side < 4; side++) drags.get(i)[4 + side] = elsewhere[side];
            }
            final List<float[]> back = new ArrayList<>(drags);
            Collections.reverse(back);
            drags.addAll(back);

            handoff.reset();
            final List<float[]> shown = replay(drags, true);
            float width = SLOT;
            for (int i = 0; i < 4; i++) {
                assertTrue("held at frame " + i, shown.get(i)[2] > width + 1);
                width = shown.get(i)[2];
            }
            assertArrayEquals(slot(REST_TOP), frame(0, MINI), 0.5f);
        }
    }

    @Test
    public void spunArtworkTurnsUprightTheShorterWayAndTakesItsAngleBack() {
        for (float angle : new float[]{90, 270}) {
            final float upright = angle > 180 ? 360 : 0;
            artwork.setRotation(angle);
            drag(0);
            assertEquals(angle, artwork.getRotation(), 0f);

            drag(168);
            final float halfway = artwork.getRotation();
            assertTrue(Math.abs(upright - halfway) < Math.abs(upright - angle));
            assertTrue(Math.abs(upright - halfway) > 0);

            drag(400);
            assertEquals(upright, artwork.getRotation(), 0.01f);

            drag(0);
            assertEquals(angle, artwork.getRotation(), 0.01f);
        }
    }

    @Test
    public void spunArtworkTurnsItsContentSoTheCardCutsItLevel() {
        final FrameLayout container = new FrameLayout(RuntimeEnvironment.getApplication());
        final View content = new View(RuntimeEnvironment.getApplication());
        container.addView(content);
        page.addView(container);
        artwork = container;
        content.setRotation(90);
        open = SONG_950;
        drag(0);

        assertArrayEquals(expected(48), drag(48), 7f);
        assertEquals(0f, container.getRotation(), 0f);
        assertTrue(content.getRotation() > 0 && content.getRotation() < 90);

        drag(REST_TOP);
        assertEquals(90f, content.getRotation(), 0.01f);
    }

    @Test
    public void openedPlayerGetsTheArtworkAsTheAppLeftIt() {
        artwork.setRotation(45);
        drag(0);
        drag(128);
        drag(REST_TOP);

        assertAsTheAppLeftIt();
        assertEquals(45f, artwork.getRotation(), 0f);
    }

    @Test
    public void cardPinnedAtTheTopFadesTheArtworkIntoItWithoutAJump() {
        drag(0);
        drag(REST_TOP);
        cardTop = 100;

        float[] previous = frame(REST_TOP, SONG_945, 100, 0.001f);
        assertArrayEquals(stock(REST_TOP), previous, 2f);
        for (int step = 1; step <= 20; step++) {
            final float[] bounds = frame(REST_TOP, SONG_945, 100, step / 20f);
            assertTrue("grows at " + step, bounds[2] <= previous[2]);
            assertContinuous(step, previous, bounds, 80);
            previous = bounds;
        }
        assertArrayEquals(slot(100), previous, 0.5f);
    }

    @Test
    public void moveOntoTheNavigationBarIsNotADrag() {
        floatingRoom = 0;
        final int rest = BAR_TOP - CARD_HEIGHT;
        assertEquals(1f, weight(new int[]{0, rest + 24}, rest, 1, 24), 0f);

        // The merged card comes apart as it fades, before the player moved.
        assertEquals(1f, weight(new int[]{0, rest}, rest, 0.8f, 0), 0f);
    }

    @Test
    public void draggingTheMiniplayerDownAndBackDoesNotMoveItsPlaceOfRest() {
        drag(0);
        // Dragged down to dismiss, over the navigation bar, and let go.
        assertArrayEquals(slot(REST_TOP + 60), frame(-60, MINI), 0.5f);

        assertArrayEquals(slot(REST_TOP), drag(0), 0.5f);
    }

    @Test
    public void barThatGrowsMovesThePlaceOfRest() {
        drag(0);
        barTop = BAR_TOP - 32;
        assertEquals(1f, weight(new int[]{0, REST_TOP - 32}, REST_TOP - 32, 1, 0), 0f);

        final int dragged = REST_TOP - 32 - CARD_HEIGHT;
        assertEquals(0.5f, weight(new int[]{0, dragged}, dragged, 0.5f, 0), 0.001f);
    }

    @Test
    public void firstCollapseAfterAReplacedMiniplayerNeverJumps() {
        drag(0);
        handoff.reset();

        assertSmoothCollapse(REST_TOP);
    }

    @Test
    public void firstCollapseAfterAResizeWithThePlayerOpenNeverJumps() {
        drag(0);
        drag(REST_TOP);
        barTop = BAR_TOP - 300;
        handoff.reset();

        assertSmoothCollapse(REST_TOP - 300);
    }

    @Test
    public void floatingCardSettlesAboveTheBarByItsMarginAlsoAfterItIsReplaced() {
        // The margins of 8 and 10 dp at three pixels for a dp.
        for (int margin : new int[]{24, 30}) {
            final int restTop = BAR_TOP - CARD_HEIGHT - margin;
            floatingRoom = CARD_HEIGHT + margin;
            // Exactly 1 is what lets the artwork spin, also with the card moved down onto the bar.
            assertEquals(1f, weight(new int[]{0, restTop}, restTop, 1, 0), 0f);
            assertEquals(1f, weight(new int[]{0, restTop + margin}, restTop, 1, margin), 0f);

            // The app takes the margin away while the player is open.
            floatingRoom = 0;
            handoff.reset();
            assertSmoothCollapse(restTop);

            floatingRoom = CARD_HEIGHT + margin;
            assertEquals(1f, weight(new int[]{0, restTop}, restTop, 1, 0), 0f);
        }
    }

    @Test
    public void wideCoverCentersItsClippedSquareEvenWithAnOffCenterPivot() {
        artwork.layout(0, 0, 192, 96);
        artwork.setPivotX(0);
        artwork.setPivotY(0);
        artwork.setRotation(90);

        transform.fit(artwork, new int[]{0, REST_TOP}, new int[]{0, REST_TOP}, WIDTH, CARD_HEIGHT,
                0, 48, false, 1, new Rect(), null);

        assertEquals(new Rect(48, 0, 144, 96), transform.shown);
        // Rotation about the origin sends the scaled center (48, 24) to (-24, 48).
        assertEquals(24, artwork.getTranslationX() - 24, 0.01f);
        assertEquals(CARD_HEIGHT / 2f, artwork.getTranslationY() + 48, 0.01f);
    }

    /**
     * Collapses an open player, turning back part of the way, with no collapsed frame seen before.
     */
    private void assertSmoothCollapse(int restTop) {
        final int rest = REST_TOP - restTop;
        float[] previous = drag(REST_TOP);
        int travel = REST_TOP;
        for (int target : new int[]{rest + 192, rest + 900, rest}) {
            while (travel != target) {
                travel += Math.max(-16, Math.min(16, target - travel));
                final float[] bounds = drag(travel);
                assertContinuous(travel, previous, bounds, 60);
                previous = bounds;
            }
        }
        assertArrayEquals(slot(restTop), previous, 1f);
    }

    private static void assertGrowsAndRises(int at, float[] previous, float[] bounds) {
        // A pixel or so of the app's rounding.
        assertTrue("narrows at " + at, bounds[2] >= previous[2] - 1.5f);
        assertTrue("shortens at " + at, bounds[3] >= previous[3] - 1.5f);
        assertTrue("moves down at " + at, bounds[1] <= previous[1] + 1);
    }

    /**
     * @return The drags recorded on an emulator, as the frame, the top of the page, the top and alpha of the card,
     *         the left, top, width and height of the artwork in the page, the bottom the page was cut at, and
     *         the move of the card onto the navigation bar.
     */
    private static List<float[]> recorded(String trace) throws IOException {
        final List<float[]> rows = new ArrayList<>();
        try (InputStream stream = MusicGlassArtworkTransformTest.class
                .getResourceAsStream("/musicglass/drag-" + trace + ".csv");
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("#")) continue;
                final String[] values = line.split(",");
                final float[] row = new float[values.length];
                for (int i = 0; i < row.length; i++) row[i] = Float.parseFloat(values[i]);
                rows.add(row);
            }
        }
        return rows;
    }

    /**
     * Does the recorded frames from rest, checking that what is seen of the artwork through the cut of the player
     * page follows the drag in width and height.
     *
     * @param glassNavigation If the glass navigation bar cuts the page, as recorded. Without it the miniplayer
     *                        cuts the page at the bottom of the card, while the card is solid.
     * @return What showed in each frame, before the cut of the page.
     */
    private List<float[]> replay(List<float[]> rows, boolean glassNavigation) {
        final List<float[]> shown = new ArrayList<>();
        final int dock = (int) rows.get(0)[9];
        // A card moved onto the navigation bar is reported where the move has it.
        float[] previous = frame(0, MINI, REST_TOP + dock, 1, dock);
        int travelled = 0;
        for (float[] row : rows) {
            final String at = "at frame " + (int) row[0];
            final int travel = REST_TOP - (int) row[1];
            final int[] layout = {(int) row[4], (int) row[5], (int) row[6], (int) row[7]};
            final float alpha = row[3];
            final float[] bounds = frame(travel, layout, (int) row[2], alpha, (int) row[9]);

            final boolean solid = alpha >= MusicGlassMergedDockGeometry.MIN_MINIPLAYER_ALPHA;
            final float cardBottom = row[2] + CARD_HEIGHT;
            final float cut = glassNavigation ? row[1] + row[8] : solid ? cardBottom : HEIGHT * 2;
            final float[] seen = bounds.clone();
            seen[3] = Math.max(0, Math.min(bounds[1] + bounds[3], cut) - bounds[1]);
            for (int side = 2; side < 4; side++) {
                final float change = seen[side] - previous[side];
                if (travel > travelled) assertTrue("shrinks on the way up " + at, change >= -1);
                if (travel < travelled) assertTrue("grows on the way down " + at, change <= 1);
                assertTrue("jumps " + at, Math.abs(change) <= 2 * Math.abs(travel - travelled) + 2);
            }
            // Nothing of the artwork is below a solid card, whatever the page is cut at.
            if (solid) assertTrue("below the card " + at, bounds[1] + bounds[3] <= cardBottom + 1);
            // With the card gone the artwork is where the app has it, so nothing steps as the app takes over.
            if (alpha == 0) {
                assertArrayEquals(at, new float[]{row[4], row[1] + row[5], row[6], row[7]}, bounds, 7f);
            }
            shown.add(bounds);
            previous = seen;
            travelled = travel;
        }
        return shown;
    }

    private static void assertContinuous(int at, float[] previous, float[] bounds, float step) {
        assertTrue("width jumps at " + at, Math.abs(bounds[2] - previous[2]) <= step);
        assertTrue("height jumps at " + at, Math.abs(bounds[3] - previous[3]) <= step);
    }

    private void assertAsTheAppLeftIt() {
        assertEquals(1f, artwork.getScaleX(), 0f);
        assertEquals(1f, artwork.getScaleY(), 0f);
        assertEquals(0f, artwork.getTranslationX(), 0f);
        assertEquals(0f, artwork.getTranslationY(), 0f);
    }

    private static float[] slot(int cardTop) {
        return new float[]{INSET, cardTop + (CARD_HEIGHT - SLOT) / 2f, SLOT, SLOT};
    }

    private static float grown(int travel) {
        final float left = Math.max(0, Math.min(1, (REST_TOP - travel) / (float) REST_TOP));
        return 1 - left * left;
    }

    /**
     * @return Where the app has the artwork this far into the drag, in the window.
     */
    private float[] stock(int travel) {
        final int[] layout = layout(travel);
        return new float[]{layout[0], REST_TOP - travel + layout[1], layout[2], layout[3]};
    }

    /**
     * @return What should show this far into the drag: the way of the app, from the card. While the card is
     *         solid, the top stays as high as in the card and the bottom ends with the card, and both let go as
     *         the card fades further.
     */
    private float[] expected(int travel) {
        final float[] from = slot(REST_TOP - travel);
        final float grown = grown(travel);
        from[1] -= REST_TOP - travel;
        for (int i = 0; i < 4; i++) from[i] += (open[i] - from[i]) * grown;
        from[1] += REST_TOP - travel;
        final float slotTop = REST_TOP - travel + (CARD_HEIGHT - SLOT) / 2f;
        final float hold = Math.min(1, alpha(travel) / MusicGlassMergedDockGeometry.MIN_MINIPLAYER_ALPHA);
        from[1] -= Math.max(0, from[1] - slotTop) * hold;
        final float below = from[1] + from[3] - (REST_TOP - travel + CARD_HEIGHT);
        if (below > 0) from[3] -= below * hold;
        return from;
    }

    private int[] layout(int travel) {
        final float grown = grown(travel);
        int[] layout = new int[4];
        for (int i = 0; i < 4; i++) layout[i] = Math.round(MINI[i] + (open[i] - MINI[i]) * grown);
        return layout;
    }

    private static float alpha(int travel) {
        return Math.max(0, Math.min(1, 1 - travel / (float) FADE));
    }

    private float weight(int[] card, int pageTop, float alpha, float dockShift) {
        return handoff.weight(card, pageTop, 0, CARD_HEIGHT, floatingRoom, alpha, dockShift, barTop, HEIGHT);
    }

    private float[] drag(int travel) {
        return frame(travel, layout(travel));
    }

    private float[] frame(int travel, int[] layout) {
        final int pageTop = REST_TOP - travel;
        // The card is where the page rests it, which a lower bar moves up.
        final float alpha = alpha(travel - (BAR_TOP - barTop));
        // The app no longer lays out the hidden row, it stays wherever it was.
        if (alpha > 0) cardTop = pageTop;
        return frame(travel, layout, cardTop, alpha);
    }

    /**
     * Does a frame as the miniplayer does it, and returns the left, top, width and height of what shows.
     */
    private float[] frame(int travel, int[] layout, int top, float alpha) {
        return frame(travel, layout, top, alpha, 0);
    }

    private float[] frame(int travel, int[] layout, int top, float alpha, int dockShift) {
        final int pageTop = REST_TOP - travel;
        final int width = layout[2];
        final int height = layout[3];
        artwork.layout(layout[0], layout[1], layout[0] + width, layout[1] + height);
        artwork.setPivotX(width / 2f);
        artwork.setPivotY(height / 2f);
        int[] card = {0, top};

        final float weight = weight(card, pageTop, alpha, dockShift);
        if (weight == 0 && alpha == 0 && handoff.growth() == 1) {
            transform.restore(artwork);
            transform.shown.set(0, 0, width, height);
            handoff.opened(artwork, page);
        } else {
            transform.fit(artwork, card, new int[]{0, pageTop}, WIDTH, CARD_HEIGHT, INSET, SLOT, false,
                    weight, new Rect(0, pageTop, WIDTH, pageTop + HEIGHT), handoff);
        }

        final float scale = artwork.getScaleX();
        final float centerX = layout[0] + artwork.getTranslationX() + width / 2f;
        final float centerY = pageTop + layout[1] + artwork.getTranslationY() + height / 2f;
        return new float[]{centerX + (transform.shown.left - width / 2f) * scale,
                centerY + (transform.shown.top - height / 2f) * scale,
                transform.shown.width() * scale, transform.shown.height() * scale};
    }
}
