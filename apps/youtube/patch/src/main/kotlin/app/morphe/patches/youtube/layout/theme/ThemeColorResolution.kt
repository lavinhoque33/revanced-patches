// Modified by lavinhoque33, 2026-12-04.

package app.morphe.patches.youtube.layout.theme

/** Resolves stock color references before aliases are rewritten to avoid self-referencing variants. */
internal fun resolveColorValue(color: String, declaredColor: (String) -> String?): String {
    val visitedNames = mutableSetOf<String>()
    var resolved = color.trim()

    while (resolved.startsWith("@color/")) {
        val name = resolved.removePrefix("@color/")
        if (!visitedNames.add(name)) {
            error("The color '$color' refers to itself")
        }
        resolved = declaredColor(name) ?: break
    }

    return resolved
}
