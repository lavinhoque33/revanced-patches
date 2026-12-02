/*
 * Copyright (C) 2026 lavinhoque33.
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-02.
 */
package app.morphe.extension.youtube.sponsorblock.ui;

import static org.junit.Assert.assertEquals;

import android.widget.RelativeLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class NewSegmentAlignmentTest {

    /**
     * The layout of the patch is aligned to the right, like the controls were before the side was a setting.
     */
    private static RelativeLayout.LayoutParams layoutAlignedToRight() {
        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        return params;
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
}
