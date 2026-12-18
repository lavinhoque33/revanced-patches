/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */
package app.morphe.extension.youtube.settings.icons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SettingsIconFitTest {
    private static final int SLOT = 24;
    private static final int GAP = 16;
    private static final int PADDING = 16;

    @Test
    public void paddedArtworkKeepsTheGlyphCentreAndTheLabelOfStockSizeArtwork() {
        var fit = SettingsIconFit.fit(48, SLOT, 0, GAP, 0, 0);

        int stockCentre = PADDING + SLOT / 2;
        int fittedCentre = PADDING + fit.marginStart() + fit.size() / 2;
        int stockLabel = PADDING + SLOT + GAP;
        int fittedLabel = PADDING + fit.marginStart() + fit.size() + fit.marginEnd();
        int fittedHeight = fit.marginTop() + fit.size() + fit.marginBottom();

        assertEquals(stockCentre, fittedCentre);
        assertEquals(stockLabel, fittedLabel);
        assertEquals(SLOT, fittedHeight);
        assertEquals(fit.marginTop(), fit.marginBottom());
    }

    @Test
    public void onlyArtworkLargerThanTheSlotNeedsTheFit() {
        assertTrue(SettingsIconFit.needsFit(48, SLOT));
        assertFalse(SettingsIconFit.needsFit(24, SLOT));
        assertFalse(SettingsIconFit.needsFit(48, 48));
        assertFalse(SettingsIconFit.needsFit(48, 0));
    }
}
