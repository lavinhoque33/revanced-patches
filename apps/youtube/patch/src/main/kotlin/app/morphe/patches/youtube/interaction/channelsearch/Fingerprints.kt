/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2964
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.interaction.channelsearch

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.method

private const val STRING = "Ljava/lang/String;"

internal val searchResultsFragment = method("channel search results fragment") {
    returns("Landroid/view/View;")
    params("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;")
    strings("search_cache_key")
}

internal fun defaultSearchHint() = getResourceId(ResourceType.STRING, "search_hint")

internal val searchHint = method("channel search hint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns(STRING)
    param(0, "Landroid/content/Context;")
    literals(
        getResourceId(ResourceType.STRING, "shorts_search_hint"),
        getResourceId(ResourceType.STRING, "playlists_search_hint"),
        defaultSearchHint(),
    )
}

private val submitParameters = listOf(STRING, "I", STRING, STRING)
private val requestParameters = listOf(STRING, "[B", STRING, "I", "L", "L", STRING, STRING)
private val suffixes = listOf(emptyList(), listOf(STRING, STRING), listOf(STRING, STRING, "Z"),
    listOf(STRING, STRING, "Z", STRING))
private val submitProtos = suffixes.map { submitParameters + it }
private val requestProtos = suffixes.map { requestParameters + it }

/** Every submit path funnels through this method, including suggestions and filter chips. */
internal val searchSubmit = method("channel search submit") {
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    param(0, STRING)
    param(1, "I")
    custom {
        parameterTypes in submitProtos && instructions.any { instruction ->
            val ref = instruction.methodRef
            ref != null && ref.returnType == "V" && requestProtos.any { prototype ->
                val actual = ref.parameterTypes
                actual.size == prototype.size && prototype.indices.all { index ->
                    if (prototype[index] == "L") actual[index].startsWith('L') else actual[index] == prototype[index]
                }
            }
        }
    }
}
