/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-20.
 */
package app.morphe.patches.shared.misc.portableexport

import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.settings.addValues
import app.reseam.patch.patch

val portableExportResources = patch {
    execute {
        addValues(bundledResource("shared/portableexport", "values/strings.xml").inputStream())
    }
}
