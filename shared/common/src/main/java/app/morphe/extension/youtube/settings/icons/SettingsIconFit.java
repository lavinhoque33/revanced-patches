/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.youtube.settings.icons;

/**
 * Keeps the glyph centre and the label of a settings row in place for every icon style.
 * <p>
 * Reseam gives each row a fixed icon slot. The regular and bold artwork is drawn in a larger box with padding
 * around the glyph, so it is laid out at the size of the box and shifted back with negative margins instead of
 * shrinking the whole box into the slot.
 */
final class SettingsIconFit {
    /** Image size and margins, in pixels. */
    record Geometry(int size, int marginStart, int marginEnd, int marginTop, int marginBottom) { }

    private SettingsIconFit() { }

    /**
     * @param box the intrinsic size of the drawable.
     * @param slot the size of the image the row reserved for the icon.
     * @return the geometry that centres a drawable of {@code box} on the slot without taking more space in the row.
     */
    static Geometry fit(int box, int slot, int marginStart, int marginEnd, int marginTop, int marginBottom) {
        int extra = (box - slot) / 2;
        return new Geometry(box, marginStart - extra, marginEnd - extra, marginTop - extra, marginBottom - extra);
    }

    /** Only a drawable larger than the slot needs the geometry; the others already fit. */
    static boolean needsFit(int box, int slot) {
        return slot > 0 && box > slot;
    }
}
