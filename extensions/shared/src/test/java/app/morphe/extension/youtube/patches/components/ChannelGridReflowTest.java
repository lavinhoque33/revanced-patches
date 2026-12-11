/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-11.
 */
package app.morphe.extension.youtube.patches.components;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.pm.PackageInfo;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.utils.ProtoNode;
import app.morphe.extension.youtube.settings.Settings;

/**
 * The reflow of the grid of the channel Videos tab (issue 159). The rows are synthetic: the strings are the ones
 * that YouTube 21.45.90 logs for a row of {@code @TQQQCRAZY} (identifier, 19 digit id, the template and the badge icon
 * of the cards), and the field numbers are made up, because the real ones of the row are not known.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class ChannelGridReflowTest {
    private static final int CARDS_FIELD = 5;
    private static final int CARD_FIELD = 1;
    private static final int TITLE_FIELD = 3;
    private static final int BADGE_FIELD = 4;

    private static final String MEMBERS_BADGE = "yt_fill_experimental_star_circle_black_36";

    /** Every test uses its own row ids, the rows of earlier tests stay recorded. */
    private static long nextRowId = 1796930692243243000L;

    @Before
    public void setUp() {
        var application = RuntimeEnvironment.getApplication();
        PackageInfo packageInfo = new PackageInfo();
        packageInfo.packageName = application.getPackageName();
        packageInfo.versionName = "21.45.90";
        packageInfo.applicationInfo = application.getApplicationInfo();
        Shadows.shadowOf(application.getPackageManager()).installPackage(packageInfo);

        Utils.setContext(application);
        Settings.HIDE_MEMBERS_ONLY_VIDEOS.save(true);
    }

    @Test
    public void publicCardsFillTheFreedPlacesAndTheRowsThatAreLeftOverAreEmpty() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")),
                row(members("m3"), card("p3")),
                row(members("m4"), card("p4")));

        assertEquals(List.of("p1", "p2"), titles(ChannelGridReflow.rewrite(rows.get(0))));
        assertEquals(List.of("p3", "p4"), titles(ChannelGridReflow.rewrite(rows.get(1))));
        assertEquals(List.of(), titles(ChannelGridReflow.rewrite(rows.get(2))));
        assertEquals(List.of(), titles(ChannelGridReflow.rewrite(rows.get(3))));
    }

    @Test
    public void onlyTheRowsWithoutCardsAreEmptiedRows() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")),
                row(members("m3"), card("p3")));

        byte[] full = ChannelGridReflow.rewrite(rows.get(0));
        byte[] half = ChannelGridReflow.rewrite(rows.get(1));
        byte[] emptied = ChannelGridReflow.rewrite(rows.get(2));

        assertFalse(ChannelGridReflow.isEmptiedRow(full));
        assertFalse(ChannelGridReflow.isEmptiedRow(half));
        assertTrue(ChannelGridReflow.isEmptiedRow(emptied));
        // A row that was never recorded is not hidden.
        assertFalse(ChannelGridReflow.isEmptiedRow(row(card("other"), card("cards"))));
    }

    @Test
    public void aRowOfOnlyMembersOnlyCardsDoesNotLeaveAnEmptyRowBetweenPublicRows() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), members("m2")),
                row(card("p1"), card("p2")),
                row(card("p3"), card("p4")));

        assertEquals(List.of("p1", "p2"), titles(ChannelGridReflow.rewrite(rows.get(0))));
        assertEquals(List.of("p3", "p4"), titles(ChannelGridReflow.rewrite(rows.get(1))));
        assertEquals(List.of(), titles(ChannelGridReflow.rewrite(rows.get(2))));
    }

    @Test
    public void theLastPublicCardKeepsAHalfRowAndTheRowsBeforeAreFull() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(card("p2"), card("p3")));

        assertEquals(List.of("p1", "p2"), titles(ChannelGridReflow.rewrite(rows.get(0))));
        assertEquals(List.of("p3"), titles(ChannelGridReflow.rewrite(rows.get(1))));
        assertFalse(ChannelGridReflow.isEmptiedRow(ChannelGridReflow.rewrite(rows.get(1))));
    }

    @Test
    public void aRowWithASingleCardTakesPartInTheRegrouping() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(card("p2")));

        assertEquals(List.of("p1", "p2"), titles(ChannelGridReflow.rewrite(rows.get(0))));
        assertEquals(List.of(), titles(ChannelGridReflow.rewrite(rows.get(1))));
    }

    @Test
    public void keepsTheFieldsOfTheRowAndTheOrderOfItsFields() throws IOException {
        byte[] first = row(members("m1"), card("p1"));
        List<byte[]> rows = record(first, row(card("p2"), card("p3")));

        byte[] rewritten = ChannelGridReflow.rewrite(rows.get(0));

        List<ProtoNode> root = ProtoNode.parse(rewritten);
        assertEquals(List.of("eml.rich_grid_row", "rich_grid_row.eml-js-fe|b38f9ab5cd4c19b7", rowId(first)),
                List.of(ProtoNode.field(root, 1).getText(), ProtoNode.field(root, 2).getText(),
                        ProtoNode.field(root, 3).getText()));
        assertEquals(List.of(1, 2, 3, CARDS_FIELD),
                root.stream().map(ProtoNode::getFieldNumber).toList());
    }

    @Test
    public void keepsEveryRowThatHasNoHiddenCard() throws IOException {
        List<byte[]> rows = record(
                row(card("p1"), card("p2")),
                row(card("p3"), card("p4")));

        assertSame(rows.get(0), ChannelGridReflow.rewrite(rows.get(0)));
        assertSame(rows.get(1), ChannelGridReflow.rewrite(rows.get(1)));
    }

    @Test
    public void givesTheSameRowEveryTimeItIsDecoded() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));

        byte[] first = ChannelGridReflow.rewrite(rows.get(0));
        ChannelGridReflow.rewrite(rows.get(1));

        assertArrayEquals(first, ChannelGridReflow.rewrite(rows.get(0)));
        // The row is recorded again, such as when the response is parsed twice.
        ChannelGridReflow.recordElement(rows.get(0));
        assertArrayEquals(first, ChannelGridReflow.rewrite(rows.get(0)));
    }

    @Test
    public void regroupsEachPageOnItsOwn() throws IOException {
        List<byte[]> firstPage = record(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));
        assertEquals(List.of("p1", "p2"), titles(ChannelGridReflow.rewrite(firstPage.get(0))));

        // The continuation is recorded after the first page was decoded.
        List<byte[]> nextPage = record(
                row(card("p3"), members("m3")),
                row(card("p4"), card("p5")));

        assertEquals(List.of("p3", "p4"), titles(ChannelGridReflow.rewrite(nextPage.get(0))));
        assertEquals(List.of("p5"), titles(ChannelGridReflow.rewrite(nextPage.get(1))));
        assertEquals(List.of(), titles(ChannelGridReflow.rewrite(firstPage.get(1))));
    }

    @Test
    public void keepsRowsWhileTheSwitchIsOff() throws IOException {
        Settings.HIDE_MEMBERS_ONLY_VIDEOS.save(false);
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));

        assertSame(rows.get(0), ChannelGridReflow.rewrite(rows.get(0)));
        assertFalse(ChannelGridReflow.isEmptiedRow(rows.get(1)));
    }

    @Test
    public void keepsAnElementThatWasNotRecordedOrIsNotARow() throws IOException {
        record(row(members("m1"), card("p1")), row(members("m2"), card("p2")));

        byte[] unrecordedRow = row(members("m3"), card("p3"));
        byte[] notARow = ProtoNode.encode(output -> output.writeString(2, "shelf.eml-fe|0123456789abcdef"));
        byte[] numberOnly = ProtoNode.encode(output -> output.writeString(2, "1796930692243243999"));

        assertSame(unrecordedRow, ChannelGridReflow.rewrite(unrecordedRow));
        assertSame(notARow, ChannelGridReflow.rewrite(notARow));
        assertSame(numberOnly, ChannelGridReflow.rewrite(numberOnly));
        assertSame(notARow, ChannelGridReflow.recordElement(notARow));
    }

    @Test
    public void keepsAnElementWhoseBytesAreNotTheRecordedOnes() throws IOException {
        List<byte[]> rows = record(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));
        byte[] other = ProtoNode.encode(output -> {
            output.writeString(2, "rich_grid_row.eml-js-fe|b38f9ab5cd4c19b7");
            output.writeString(3, rowId(rows.get(0)));
        });

        assertSame(other, ChannelGridReflow.rewrite(other));
    }

    // region Fixtures

    /** Records the rows as the response parser does and returns them. */
    private static List<byte[]> record(byte[]... rows) {
        for (byte[] row : rows) {
            assertSame(row, ChannelGridReflow.recordElement(row));
        }
        return List.of(rows);
    }

    private static byte[] row(byte[]... cards) throws IOException {
        final String id = Long.toString(nextRowId++);
        byte[] cardList = ProtoNode.encode(output -> {
            for (byte[] card : cards) {
                output.writeByteArray(CARD_FIELD, card);
            }
        });

        return ProtoNode.encode(output -> {
            output.writeString(1, "eml.rich_grid_row");
            output.writeString(2, "rich_grid_row.eml-js-fe|b38f9ab5cd4c19b7");
            output.writeString(3, id);
            output.writeByteArray(CARDS_FIELD, cardList);
        });
    }

    private static byte[] card(String title) throws IOException {
        return ProtoNode.encode(output -> {
            output.writeString(2, "video_lockup.eml-js-fe|d97472ca7ce8cd1f");
            output.writeString(TITLE_FIELD, title);
        });
    }

    private static byte[] members(String title) throws IOException {
        return ProtoNode.encode(output -> {
            output.writeString(2, "video_lockup.eml-js-fe|d97472ca7ce8cd1f");
            output.writeString(TITLE_FIELD, title);
            output.writeString(BADGE_FIELD, MEMBERS_BADGE);
        });
    }

    private static String rowId(byte[] row) {
        return ProtoNode.field(ProtoNode.parse(row), 3).getText();
    }

    /** The titles of the cards of a row, in order. */
    private static List<String> titles(byte[] row) {
        List<String> titles = new ArrayList<>();
        for (ProtoNode card : ProtoNode.message(ProtoNode.parse(row), CARDS_FIELD)) {
            assertEquals(CARD_FIELD, card.getFieldNumber());
            titles.add(ProtoNode.field(card.children, TITLE_FIELD).getText());
        }
        return titles;
    }

    // endregion
}
