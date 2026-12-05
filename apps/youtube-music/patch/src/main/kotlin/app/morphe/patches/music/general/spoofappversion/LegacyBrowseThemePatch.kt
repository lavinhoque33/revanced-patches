/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-16.
 */
package app.morphe.patches.music.general.spoofappversion

import app.morphe.extension.music.legacy.bindings.LegacyThemeBridge
import app.morphe.patches.music.utils.playservice.is_6_27_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.reseam.patch.before
import app.reseam.patch.klass
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points

private const val MESSAGE_LITE = "Lcom/google/protobuf/MessageLite;"

private val liveBrowseParser = methods("Music 6.20 live browse response parser") {
    inClass(klass("Ladqc;"))
    name("W")
    returns(MESSAGE_LITE)
    paramCount(2)
    param(0, "[B")
}

private fun cachedBrowseParser(methodName: String) = methods("Music 6.20 cached browse parser $methodName") {
    inClass(klass("Ladqg;"))
    name(methodName)
    returns(MESSAGE_LITE)
    params("[B", MESSAGE_LITE)
}

private val cachedBrowseParser = cachedBrowseParser("a")
private val fallbackBrowseParser = cachedBrowseParser("c").points {
    where { methodRef?.let { it.name == "mergeFrom" && it.parameterTypes.firstOrNull() == "[B" } == true }
}

// Referencing the generated binding only here keeps the legacy helper DEX out of newer APKs.
internal val legacyBrowseThemePatch = patch {
    dependsOn(versionCheckPatch)

    execute {
        if (is_6_27_or_greater) return@execute

        val live = liveBrowseParser.all.singleOrNull()
        val cached = cachedBrowseParser.all.singleOrNull()
        val fallback = fallbackBrowseParser.all.singleOrNull()
        if (live == null || cached == null || fallback == null) {
            log.warn("Skipping legacy Music theme hydration: the 6.20 response-parser layout is unavailable.")
            return@execute
        }

        live.before { param(0).assign(LegacyThemeBridge.hydrateResponse(param(0))) }
        cached.before { param(0).assign(LegacyThemeBridge.hydrateResponse(param(0))) }
        fallback.before { param(0).assign(LegacyThemeBridge.hydrateResponse(param(0))) }
    }
}
