/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.shared.settings.search;

import androidx.annotation.Nullable;

/**
 * A preference with controls in its dialog that are searched for by their own names while they have no row.
 */
public interface DialogSearchTerms {
    /**
     * @return The names of those controls as the settings are now, or null if there are none.
     */
    @Nullable
    CharSequence getDialogSearchText();
}
