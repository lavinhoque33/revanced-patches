/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-11.
 */

package app.morphe.extension.youtube.patches.components;

import androidx.annotation.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.youtube.patches.utils.ProtoNode;
import app.morphe.extension.youtube.settings.Settings;

/**
 * Closes the gaps that 'Hide Members only videos' leaves in the 2-column grid of the channel Videos tab (issue 159).
 * <p>
 * Every row of the grid is one element of the server response ({@code rich_grid_row}) that holds two cards, and the
 * cards are laid out at half the width of the row. Hiding a card hides its Litho component, but the row cannot
 * reflow, so the public card keeps its half of the row and the other half stays blank. The rows cannot be changed
 * once they are components, so the cards are regrouped in the response, in two steps:
 * <ol>
 * <li>{@link #recordElement(byte[])} sees the bytes of each row when the response is parsed. The rows of a page are
 * recorded one after the other and are not decoded yet.</li>
 * <li>{@link #rewrite(byte[])} runs when the first of the recorded rows is decoded into a message. It plans the
 * whole page at once: the cards that stay are dealt out again, in order, a full row at a time, and the rows that
 * are left over get no cards. Each row is then rewritten with the cards that the plan gives it.</li>
 * </ol>
 * The rows that lose all their cards stay in the list as rows without cards, and
 * {@link #isEmptiedRow(byte[])} lets the component filter hide them.
 * <p>
 * Rows and cards are found by the strings in their bytes, the field numbers of the row are not known: the cards
 * are the children of the message that holds at least two children with a {@code video_lockup} template.
 * A page is regrouped on its own, so the last row of a page can have a single card.
 */
public final class ChannelGridReflow {

    /** Template of the cards of the grid, which the bytes of every card hold once. */
    private static final String CARD_TEMPLATE = "video_lockup.eml";

    private static final byte[] ROW_MARKER = "rich_grid_row".getBytes(StandardCharsets.US_ASCII);

    /** Icons of the 'Members only' badge. The text of the badge is localized, so the icon identifies it. */
    private static final byte[][] MEMBERS_ONLY_BADGE_ICONS = {
            "yt_fill_experimental_star_circle".getBytes(StandardCharsets.US_ASCII),
            "yt_fill_memberships_black".getBytes(StandardCharsets.US_ASCII),
    };

    /** The rows have an id of 19 digits after their identifier. */
    private static final int ROW_KEY_MIN_DIGITS = 15;
    private static final int ROW_KEY_MAX_DIGITS = 19;

    /** Rows that were planned, which the plans of the app session keep until the oldest are replaced. */
    private static final int MAX_PLANNED_ROWS = 1024;

    /**
     * The rows of a response are recorded one after the other. Rows that were recorded earlier than this and are
     * not decoded yet are of a response that was never shown, and are never planned together with the next one.
     */
    private static final long MAX_RECORD_GAP_NANOS = 3_000_000_000L;

    private static final int MAX_PENDING_ROWS = 512;

    private static final Object LOCK = new Object();

    /** Rows recorded since the last plan, in the order of the response. */
    private static final Map<String, Row> pendingRows = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Row> eldest) {
            return size() > MAX_PENDING_ROWS;
        }
    };

    private static long lastRecordNanos;

    private static final Map<String, Plan> plannedRows = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Plan> eldest) {
            return size() > MAX_PLANNED_ROWS;
        }
    };

    private ChannelGridReflow() {
    }

    /**
     * Injection point. Called with the bytes of every element when the response is parsed.
     *
     * @return The same bytes.
     */
    public static byte[] recordElement(byte[] element) {
        try {
            if (!Settings.HIDE_MEMBERS_ONLY_VIDEOS.get() || indexOf(element, ROW_MARKER) < 0) {
                return element;
            }

            String key = rowKey(element);
            List<ProtoNode> root = ProtoNode.parse(element);
            if (key == null || root == null || !containsCardTemplate(root)) {
                return element;
            }

            synchronized (LOCK) {
                if (!plannedRows.containsKey(key)) {
                    final long now = System.nanoTime();
                    if (now - lastRecordNanos > MAX_RECORD_GAP_NANOS) {
                        pendingRows.clear();
                    }
                    lastRecordNanos = now;

                    pendingRows.put(key, new Row(key, element, root));
                    Logger.printDebug(() -> "Recorded grid row " + key + ", pending rows: " + pendingRows.size());
                }
            }
        } catch (Exception ex) {
            Logger.printException(() -> "recordElement failure", ex);
        }
        return element;
    }

    /**
     * Injection point. Called with the bytes of every element that is decoded into a message.
     *
     * @return The bytes of the element with the cards that the plan of its page gives to it,
     *         or the same bytes if the element is not a recorded row or keeps its cards.
     */
    public static byte[] rewrite(byte[] element) {
        try {
            if (!Settings.HIDE_MEMBERS_ONLY_VIDEOS.get()) {
                return element;
            }

            String key = indexOf(element, ROW_MARKER) < 0 ? null : rowKey(element);
            if (key == null) {
                return element;
            }

            synchronized (LOCK) {
                if (pendingRows.containsKey(key)) {
                    planPendingRows();
                }

                Plan plan = plannedRows.get(key);
                if (plan == null || plan.output == null) {
                    return element;
                }

                if (plan.originalLength != element.length || plan.originalHash != Arrays.hashCode(element)) {
                    Logger.printDebug(() -> "Grid row " + key + " differs from the recorded row, not rewritten");
                    return element;
                }
                return plan.output;
            }
        } catch (Exception ex) {
            Logger.printException(() -> "rewrite failure", ex);
            return element;
        }
    }

    /**
     * @return If the bytes are the row of the grid that lost all its cards in {@link #rewrite(byte[])}.
     */
    public static boolean isEmptiedRow(byte[] row) {
        if (!Settings.HIDE_MEMBERS_ONLY_VIDEOS.get()) {
            return false;
        }

        String key = rowKey(row);
        if (key == null) {
            return false;
        }

        synchronized (LOCK) {
            Plan plan = plannedRows.get(key);
            return plan != null && plan.emptied;
        }
    }

    // region Planning

    /**
     * Deals out the cards that stay to the pending rows. The pending rows are always all rows of a page: they are
     * planned when the first of them is decoded, and rows that are recorded later are another page.
     */
    private static void planPendingRows() {
        List<Row> rows = new ArrayList<>(pendingRows.values());
        pendingRows.clear();

        try {
            planRows(rows);
        } catch (Exception ex) {
            Logger.printException(() -> "planRows failure", ex);
        }

        // Rows that were not planned keep their bytes.
        for (Row row : rows) {
            plannedRows.putIfAbsent(row.key, Plan.unchanged());
        }
    }

    private static void planRows(List<Row> rows) throws IOException {
        Layout reference = null;
        for (Row row : rows) {
            Layout layout = findLayout(row.root);
            if (layout != null && layout.cells.size() >= 2) {
                reference = layout;
                break;
            }
        }
        if (reference == null) {
            return;
        }

        final int width = reference.cells.size();
        List<Row> planned = new ArrayList<>();
        List<Layout> layouts = new ArrayList<>();
        List<ProtoNode> visibleCells = new ArrayList<>();
        int hiddenCells = 0;

        for (Row row : rows) {
            Layout layout = layoutOf(row, reference);
            if (layout == null) {
                continue;
            }

            planned.add(row);
            layouts.add(layout);
            for (ProtoNode cell : layout.cells) {
                if (isHiddenCell(cell)) {
                    hiddenCells++;
                } else {
                    visibleCells.add(cell);
                }
            }
        }

        final int rowCount = planned.size();
        if (hiddenCells == 0) {
            return;
        }

        int emptiedRows = 0;
        for (int index = 0; index < rowCount; index++) {
            Row row = planned.get(index);
            Layout layout = layouts.get(index);
            int from = Math.min(index * width, visibleCells.size());
            int to = Math.min(from + width, visibleCells.size());
            List<ProtoNode> cells = new ArrayList<>(visibleCells.subList(from, to));

            if (cells.equals(layout.cells)) {
                continue;
            }

            byte[] output = buildRow(row, layout, cells);
            plannedRows.put(row.key, new Plan(row.original, output, cells.isEmpty()));
            if (cells.isEmpty()) {
                emptiedRows++;
            }
        }

        final int hidden = hiddenCells;
        final int emptied = emptiedRows;
        Logger.printDebug(() -> "Planned " + rowCount + " grid rows of " + width + " cards: " + hidden
                + " hidden cards, " + emptied + " emptied rows");
    }

    /**
     * @return The cells of the row, or null if the row is not built like the reference row.
     */
    @Nullable
    private static Layout layoutOf(Row row, Layout reference) {
        Layout layout = findLayout(row.root);
        if (layout == null) {
            // A row with a single card has no list of cards, find it with the path of the other rows.
            layout = findLayoutAtPath(row.root, reference);
        }
        return layout != null && Arrays.equals(layout.path, reference.path) ? layout : null;
    }

    /**
     * @return The bytes of the row with the cells in the place of its own cells. The cells that the row has more
     *         than the plan gives it are dropped, the cells that it gets more are added after its last cell.
     */
    private static byte[] buildRow(Row row, Layout layout, List<ProtoNode> cells) throws IOException {
        final int slots = layout.cells.size();
        byte[] payload = ProtoNode.encode(output -> {
            int slot = 0;
            for (ProtoNode child : layout.message) {
                if (!layout.cells.contains(child)) {
                    child.writeTo(output);
                    continue;
                }

                // The last cell of the row also takes the cells that its row has no place for.
                final int end = slot == slots - 1 ? cells.size() : Math.min(slot + 1, cells.size());
                for (int index = slot; index < end; index++) {
                    cells.get(index).writeTo(output);
                }
                slot++;
            }
        });

        if (layout.owner == null) {
            return payload;
        }
        layout.owner.setPayload(payload);
        return ProtoNode.write(row.root);
    }

    // endregion

    // region Reading rows

    /**
     * The message that holds the cards of a row: the cells are its children with the field number.
     */
    private static final class Layout {
        /** The field that holds the message, or null for the message of the element. */
        @Nullable
        final ProtoNode owner;
        final List<ProtoNode> message;
        final int cellField;
        /** The cells, in the order of the message. */
        final List<ProtoNode> cells;
        /** Field numbers from the element to the cells, which tell if two rows are built the same way. */
        final int[] path;

        Layout(@Nullable ProtoNode owner, List<ProtoNode> message, int cellField, List<ProtoNode> cells) {
            this.owner = owner;
            this.message = message;
            this.cellField = cellField;
            this.cells = cells;
            this.path = pathOf(owner, cellField);
        }

        private static int[] pathOf(@Nullable ProtoNode owner, int cellField) {
            List<Integer> fields = new ArrayList<>();
            fields.add(cellField);
            for (ProtoNode node = owner; node != null; node = node.getParent()) {
                fields.add(0, node.getFieldNumber());
            }
            return fields.stream().mapToInt(Integer::intValue).toArray();
        }
    }

    /**
     * @return The deepest message that has at least two children with the same field number that are cards,
     *         or null if the element has no such message, such as a row with a single card.
     */
    @Nullable
    private static Layout findLayout(List<ProtoNode> message) {
        for (ProtoNode child : message) {
            if (child.children != null && containsCardTemplate(child.children)) {
                Layout layout = findLayout(child.children);
                if (layout != null) {
                    return layout;
                }
            }
        }

        Map<Integer, Integer> cardsByField = new LinkedHashMap<>();
        for (ProtoNode child : message) {
            if (isCard(child)) {
                cardsByField.merge(child.getFieldNumber(), 1, Integer::sum);
            }
        }

        for (Map.Entry<Integer, Integer> entry : cardsByField.entrySet()) {
            if (entry.getValue() >= 2) {
                return layoutOf(message, entry.getKey());
            }
        }
        return null;
    }

    /**
     * @return The cards that are at the same place as the cards of the reference, or null if there is none.
     */
    @Nullable
    private static Layout findLayoutAtPath(List<ProtoNode> root, Layout reference) {
        List<ProtoNode> message = root;
        ProtoNode owner = null;

        for (int index = 0; index < reference.path.length - 1; index++) {
            ProtoNode next = null;
            for (ProtoNode child : message) {
                if (child.getFieldNumber() == reference.path[index]
                        && child.children != null && containsCardTemplate(child.children)) {
                    next = child;
                    break;
                }
            }
            if (next == null) {
                return null;
            }
            owner = next;
            message = next.children;
        }

        Layout layout = layoutOf(message, reference.cellField);
        return layout.cells.isEmpty() ? null : layout;
    }

    private static Layout layoutOf(List<ProtoNode> message, int cellField) {
        List<ProtoNode> cells = new ArrayList<>();
        for (ProtoNode child : message) {
            if (child.getFieldNumber() == cellField && isCard(child)) {
                cells.add(child);
            }
        }

        ProtoNode owner = message.isEmpty() ? null : message.get(0).getParent();
        return new Layout(owner, message, cellField, cells);
    }

    /** @return If the field is a message that holds a video card. */
    private static boolean isCard(ProtoNode node) {
        return node.children != null && containsCardTemplate(node.children);
    }

    private static boolean containsCardTemplate(List<ProtoNode> message) {
        for (ProtoNode node : message) {
            if (node.isText()) {
                if (node.getText().contains(CARD_TEMPLATE)) {
                    return true;
                }
            } else if (node.children != null && containsCardTemplate(node.children)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHiddenCell(ProtoNode cell) {
        byte[] bytes = cell.getPayload();
        for (byte[] icon : MEMBERS_ONLY_BADGE_ICONS) {
            if (indexOf(bytes, icon) >= 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return The id of the row, the first number of at least 15 digits in its bytes, or null if it has none.
     */
    @Nullable
    private static String rowKey(byte[] bytes) {
        int digits = 0;
        for (int index = 0; index <= bytes.length; index++) {
            if (index < bytes.length && bytes[index] >= '0' && bytes[index] <= '9') {
                digits++;
                continue;
            }

            if (digits >= ROW_KEY_MIN_DIGITS) {
                // The tag of the next field can be a digit, so only the first digits are the id.
                final int start = index - digits;
                return new String(bytes, start, Math.min(digits, ROW_KEY_MAX_DIGITS), StandardCharsets.US_ASCII);
            }
            digits = 0;
        }
        return null;
    }

    static int indexOf(byte[] bytes, byte[] pattern) {
        final int last = bytes.length - pattern.length;
        for (int index = 0; index <= last; index++) {
            int offset = 0;
            while (offset < pattern.length && bytes[index + offset] == pattern[offset]) {
                offset++;
            }
            if (offset == pattern.length) {
                return index;
            }
        }
        return -1;
    }

    // endregion

    /** A row recorded from the response, that is planned when its page is decoded. */
    private static final class Row {
        final String key;
        final byte[] original;
        final List<ProtoNode> root;

        Row(String key, byte[] original, List<ProtoNode> root) {
            this.key = key;
            this.original = original;
            this.root = root;
        }
    }

    /** The result of the plan for a row. */
    private static final class Plan {
        final int originalLength;
        final int originalHash;
        /** The row with its planned cards, or null if the row keeps its bytes. */
        @Nullable
        final byte[] output;
        final boolean emptied;

        Plan(byte[] original, @Nullable byte[] output, boolean emptied) {
            this.originalLength = original.length;
            this.originalHash = Arrays.hashCode(original);
            this.output = output;
            this.emptied = emptied;
        }

        static Plan unchanged() {
            return new Plan(new byte[0], null, false);
        }
    }
}
