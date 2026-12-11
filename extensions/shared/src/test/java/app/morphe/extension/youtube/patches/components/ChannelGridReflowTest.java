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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    /** Every test uses its own row ids, the plans of earlier tests stay. */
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
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")),
                row(members("m3"), card("p3")),
                row(members("m4"), card("p4")));

        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of("p3", "p4"), titles(source.ask(1)));
        assertEquals(List.of(), titles(source.ask(2)));
        assertEquals(List.of(), titles(source.ask(3)));
    }

    @Test
    public void theRowsAreAskedInAnyOrderAndGiveTheSamePlan() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")),
                row(members("m3"), card("p3")),
                row(members("m4"), card("p4")));

        assertEquals(List.of(), titles(source.ask(3)));
        assertEquals(List.of("p3", "p4"), titles(source.ask(1)));
        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of(), titles(source.ask(2)));
    }

    @Test
    public void onlyTheRowsWithoutCardsAreEmptiedRows() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")),
                row(members("m3"), card("p3")));

        byte[] full = source.ask(0);
        byte[] half = source.ask(1);
        byte[] emptied = source.ask(2);

        assertFalse(ChannelGridReflow.isEmptiedRow(full));
        assertFalse(ChannelGridReflow.isEmptiedRow(half));
        assertTrue(ChannelGridReflow.isEmptiedRow(emptied));
        // A row that is not in a data source is not hidden.
        assertFalse(ChannelGridReflow.isEmptiedRow(row(card("other"), card("cards"))));
    }

    @Test
    public void aRowOfOnlyMembersOnlyCardsDoesNotLeaveAnEmptyRowBetweenPublicRows() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), members("m2")),
                row(card("p1"), card("p2")),
                row(card("p3"), card("p4")));

        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of("p3", "p4"), titles(source.ask(1)));
        assertEquals(List.of(), titles(source.ask(2)));
    }

    @Test
    public void theLastPublicCardKeepsAHalfRowAndTheRowsBeforeAreFull() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(card("p2"), card("p3")));

        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of("p3"), titles(source.ask(1)));
        assertFalse(ChannelGridReflow.isEmptiedRow(source.ask(1)));
    }

    @Test
    public void aRowWithASingleCardTakesPartInTheRegrouping() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(card("p2")));

        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of(), titles(source.ask(1)));
    }

    @Test
    public void keepsTheFieldsOfTheRowAndTheOrderOfItsFields() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(card("p2"), card("p3")));

        byte[] rewritten = source.ask(0);

        List<ProtoNode> root = ProtoNode.parse(rewritten);
        assertEquals(List.of("eml.rich_grid_row", "rich_grid_row.eml-js-fe|b38f9ab5cd4c19b7", rowId(source.row(0))),
                List.of(ProtoNode.field(root, 1).getText(), ProtoNode.field(root, 2).getText(),
                        ProtoNode.field(root, 3).getText()));
        assertEquals(List.of(1, 2, 3, CARDS_FIELD),
                root.stream().map(ProtoNode::getFieldNumber).toList());
    }

    @Test
    public void keepsEveryRowThatHasNoHiddenCard() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(card("p1"), card("p2")),
                row(card("p3"), card("p4")));

        assertSame(source.row(0), source.ask(0));
        assertSame(source.row(1), source.ask(1));
    }

    @Test
    public void givesTheSameRowEveryTimeItIsAsked() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));

        byte[] first = source.ask(0);
        source.ask(1);

        assertArrayEquals(first, source.ask(0));
        assertArrayEquals(first, source.ask(0));
    }

    @Test
    public void regroupsAPageThatIsAddedLaterOnItsOwn() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));
        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of(), titles(source.ask(1)));

        // The continuation is added after the first page was shown.
        source.add(row(card("p3"), members("m3")));
        source.add(row(card("p4"), card("p5")));

        assertEquals(List.of("p3", "p4"), titles(source.ask(2)));
        assertEquals(List.of("p5"), titles(source.ask(3)));
        assertEquals(List.of(), titles(source.ask(1)));
    }

    @Test
    public void plansOnlyTheRowsBeforeARowThatIsNotAvailableYet() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")),
                row(members("m3"), card("p3")));
        source.hide(2);

        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
        assertEquals(List.of(), titles(source.ask(1)));

        source.show(2);
        assertEquals(List.of("p3"), titles(source.ask(2)));
    }

    @Test
    public void keepsRowsWhileTheSwitchIsOff() throws IOException {
        Settings.HIDE_MEMBERS_ONLY_VIDEOS.save(false);
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));

        assertSame(source.row(0), source.ask(0));
        assertFalse(ChannelGridReflow.isEmptiedRow(source.row(1)));
    }

    @Test
    public void keepsAnElementThatIsNotARowAndAKeyThatIsNotInTheDataSource() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));
        byte[] notARow = ProtoNode.encode(output -> output.writeString(2, "shelf.eml-fe|0123456789abcdef"));
        byte[] unknownRow = row(members("m3"), card("p3"));

        assertSame(notARow, ChannelGridReflow.onElementBytes(notARow, source, "shelf"));
        assertSame(unknownRow, ChannelGridReflow.onElementBytes(unknownRow, source, "unknown"));
        // An unknown key is planned as unchanged, and the rows of the data source stay planned together.
        assertEquals(List.of("p1", "p2"), titles(source.ask(0)));
    }

    @Test
    public void keepsADataSourceThatCannotBeRead() throws IOException {
        byte[] row = row(members("m1"), card("p1"));

        assertSame(row, ChannelGridReflow.onElementBytes(row, new Object(), "key"));
    }

    @Test
    public void keepsAnElementWhoseBytesAreNotTheOnesThatWerePlanned() throws IOException {
        FakeDataSource source = new FakeDataSource(
                row(members("m1"), card("p1")),
                row(members("m2"), card("p2")));
        source.ask(0);
        byte[] other = ProtoNode.encode(output -> {
            output.writeString(2, "rich_grid_row.eml-js-fe|b38f9ab5cd4c19b7");
            output.writeString(3, rowId(source.row(0)));
        });

        assertSame(other, ChannelGridReflow.onElementBytes(other, source, source.key(0)));
    }

    /** A collection data source: it has the two methods that the reflow looks up by their signatures. */
    private static final class FakeDataSource {
        private final List<byte[]> rows = new ArrayList<>();
        private final List<String> keys = new ArrayList<>();
        private final Set<String> unavailable = new HashSet<>();

        FakeDataSource(byte[]... rows) {
            for (byte[] row : rows) {
                add(row);
            }
        }

        void add(byte[] row) {
            rows.add(row);
            keys.add("key-" + rowId(row));
        }

        byte[] row(int index) {
            return rows.get(index);
        }

        String key(int index) {
            return keys.get(index);
        }

        void hide(int index) {
            unavailable.add(keys.get(index));
        }

        void show(int index) {
            unavailable.remove(keys.get(index));
        }

        /** What Litho does for a row: it takes the bytes of the key and passes them through the hook. */
        byte[] ask(int index) {
            return ChannelGridReflow.onElementBytes(rows.get(index), this, keys.get(index));
        }

        @SuppressWarnings("unused") // Found by its signature.
        ArrayList<String> keys() {
            return new ArrayList<>(keys);
        }

        @SuppressWarnings("unused") // Found by its signature.
        StatusOr element(String key) {
            final int index = keys.indexOf(key);
            return index < 0 || unavailable.contains(key) ? new StatusOr(null) : new StatusOr(rows.get(index));
        }
    }

    /** The result of the data source, with the same fields as the one of the app. */
    private static final class StatusOr {
        final boolean hasValue;
        final Object value;

        StatusOr(Object value) {
            this.hasValue = value != null;
            this.value = value;
        }
    }

    // region Fixtures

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
