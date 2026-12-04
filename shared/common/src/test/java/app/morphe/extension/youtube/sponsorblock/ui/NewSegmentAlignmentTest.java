/*
 * Copyright (C) 2026 lavinhoque33.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-02.
 */
package app.morphe.extension.youtube.sponsorblock.ui;

import static org.junit.Assert.assertEquals;

import android.widget.RelativeLayout;

import java.io.IOException;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.youtube.settings.SbSettings;
import app.morphe.extension.youtube.sponsorblock.SponsorBlockSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class NewSegmentAlignmentTest {
    private static final long DRAGGED_POSITION = 0x3e8000003e000000L;

    @Before
    public void setUp() throws IOException {
        var app = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        SbSettings.sbNewSegmentAlignment.reset();
        SbSettings.sbNewSegmentPanelPosition.reset();
    }

    /** The layout of the patch is aligned to the right, like the controls were before the side was a setting. */
    private static RelativeLayout.LayoutParams layoutAlignedToRight() {
        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        return params;
    }

    /** The row hook runs after the new side is stored, with the side that was stored before. */
    private static void chooseAlignment(NewSegmentAlignment alignment) {
        String previous = SbSettings.sbNewSegmentAlignment.getValue();
        SettingValues.save(SbSettings.sbNewSegmentAlignment, alignment);
        SponsorBlockSettings.resetPanelPositionOnNewSide(previous);
    }

    private static void dragPanel() {
        SettingValues.save(SbSettings.sbNewSegmentPanelPosition, DRAGGED_POSITION);
    }

    private static long panelPosition() {
        return SettingValues.longValue(SbSettings.sbNewSegmentPanelPosition);
    }

    @Test
    public void leftReplacesTheRightRuleAndKeepsTheOthers() {
        RelativeLayout.LayoutParams params = layoutAlignedToRight();

        NewSegmentAlignment.LEFT.applyTo(params);

        assertEquals(RelativeLayout.TRUE, params.getRule(RelativeLayout.ALIGN_PARENT_LEFT));
        assertEquals(0, params.getRule(RelativeLayout.ALIGN_PARENT_RIGHT));
        assertEquals(RelativeLayout.TRUE, params.getRule(RelativeLayout.ALIGN_PARENT_BOTTOM));
    }

    @Test
    public void switchingBackToTheRightDropsTheLeftRule() {
        RelativeLayout.LayoutParams params = layoutAlignedToRight();
        NewSegmentAlignment.LEFT.applyTo(params);

        NewSegmentAlignment.RIGHT.applyTo(params);

        assertEquals(0, params.getRule(RelativeLayout.ALIGN_PARENT_LEFT));
        assertEquals(RelativeLayout.TRUE, params.getRule(RelativeLayout.ALIGN_PARENT_RIGHT));
    }

    @Test
    public void aNewSideMovesThePanelBackToItsDefaultPosition() {
        dragPanel();

        chooseAlignment(NewSegmentAlignment.LEFT);

        assertEquals(NewSegmentAlignment.LEFT,
                SettingValues.enumValue(SbSettings.sbNewSegmentAlignment, NewSegmentAlignment.class));
        assertEquals(0L, panelPosition());
    }

    @Test
    public void theSameSideKeepsTheDraggedPosition() {
        chooseAlignment(NewSegmentAlignment.LEFT);
        dragPanel();

        chooseAlignment(NewSegmentAlignment.LEFT);

        assertEquals(DRAGGED_POSITION, panelPosition());
    }

    @Test
    public void switchingBackToTheRightAlsoResetsThePosition() {
        chooseAlignment(NewSegmentAlignment.LEFT);
        dragPanel();

        chooseAlignment(NewSegmentAlignment.RIGHT);

        assertEquals(0L, panelPosition());
    }
}
