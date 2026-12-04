// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.shared.settings

private val pathDataStart = Regex("^[Mm][\\d\\s.,+\\-]")

internal fun String.isPreferenceIconPath() = pathDataStart.containsMatchIn(this)

/** Returns the key holding the artwork, unless a visible intermediate alias already represents it. */
internal fun Map<String, String>.resolvePreferenceIconKey(key: String, shown: Set<String> = emptySet()): String? {
    var current = key
    var visited: MutableSet<String>? = null
    while (true) {
        val value = this[current] ?: return null
        if (value.isPreferenceIconPath()) return current
        if (current != key && current in shown) return null
        val seen = visited ?: mutableSetOf<String>().also { visited = it }
        if (!seen.add(current)) return null
        current = value
    }
}
