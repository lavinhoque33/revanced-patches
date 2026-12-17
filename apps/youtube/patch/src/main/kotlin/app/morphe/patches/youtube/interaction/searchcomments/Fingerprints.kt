/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3942
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.interaction.searchcomments

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.method
import app.reseam.patch.point

private val panelHeader
    get() = getResourceId(ResourceType.ID, "panel_header")

private val closeButton
    get() = getResourceId(ResourceType.ID, "close_button")

private val panelSubheader
    get() = getResourceId(ResourceType.ID, "panel_subheader")

/**
 * Sets up the header of an engagement panel, such as the comments panel.
 */
private val PanelSubheaderFingerprint = method("PanelSubheaderFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns("V")
    literals(panelHeader, closeButton, panelSubheader)
    calls { name("removeAllViews") }
}

internal val PanelCloseButton = PanelSubheaderFingerprint.point { literal(closeButton) }
    .next { invokeVirtual { name("findViewById") } }
    .next { resultOf("Landroid/view/View;") }
