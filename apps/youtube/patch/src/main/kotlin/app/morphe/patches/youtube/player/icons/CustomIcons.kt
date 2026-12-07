// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.youtube.player.icons

import app.reseam.patch.OptionPath
import app.reseam.patch.PatchRuntime
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

private val morpheIconNames = mapOf(
    "morphe_reload_video_button" to "morphe_reload_video",
    "morphe_fullscreen_video_alignment_top" to "revanced_fullscreen_video_alignment_top",
    "morphe_fullscreen_video_alignment_center" to "revanced_fullscreen_video_alignment_center",
    "morphe_fullscreen_video_alignment_bottom" to "revanced_fullscreen_video_alignment_bottom",
    "morphe_fullscreen_video_scale_fit" to "revanced_fullscreen_video_scale_fit",
    "morphe_fullscreen_video_scale_stretch" to "revanced_fullscreen_video_scale_stretch",
    "morphe_fullscreen_video_scale_zoom" to "revanced_fullscreen_video_scale_zoom",
    "morphe_ic_sc_speed" to "morphe_player_speed",
    // Morphe names the state of the mute button, the fork names the volume icon it shows.
    "morphe_mute_video_button_on" to "morphe_player_volume_muted",
    "morphe_mute_video_button_off" to "morphe_player_volume_unmuted",
    "morphe_yt_download_button" to "morphe_player_download",
)

// The reverse direction, the icons of the included patches are copied by the fork's base name.
private val morpheIconNamesByBaseName = morpheIconNames.entries.associate { (morpheName, baseName) ->
    baseName to morpheName
}

// Archives made on macOS carry a "._" metadata file next to every file.
private fun isIcon(name: String) =
    (name.endsWith(".xml") || name.endsWith(".png")) && !name.startsWith("._")

/**
 * @return The file name and content of every icon in the option: in a zip file given directly, as Morphe's
 * option does, or in a folder, whose icons and zip files are all read.
 */
internal fun readIconFiles(source: OptionPath): List<Pair<String, ByteArray>> {
    // A file has no folder contents to list or read from, so it is opened by its path.
    val file = File(source.path)
    if (file.isFile) return file.inputStream().use(::readZipIcons)

    return buildList {
        for (name in source.listContents().sorted()) {
            if (isIcon(name)) source.readFile(name)?.let { add(name to it) }
            if (!name.endsWith(".zip", ignoreCase = true)) continue

            val archive = source.readFile(name) ?: continue
            addAll(readZipIcons(archive.inputStream()))
        }
    }
}

internal fun readZipIcons(archive: InputStream): List<Pair<String, ByteArray>> = buildList {
    ZipInputStream(archive).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val fileName = entry.name.substringAfterLast('/')
            if (!entry.isDirectory && isIcon(fileName)) add(fileName to zip.readBytes())
        }
    }
}

/**
 * User provided icons of the Custom style, by the base name of the icon each one replaces.
 * Only the icons of the included patches are copied, so the file can have more than those.
 */
internal class CustomIcons(source: OptionPath) {
    private class Icon(val bytes: ByteArray, val png: Boolean)

    private val icons: Map<String, Icon>
    private val copied = mutableSetOf<String>()

    init {
        icons = readIconFiles(source)
            .groupBy { (name, _) -> name.substringBeforeLast('.') }
            .mapValues { (baseName, found) -> toIcon(baseName, found) }

        require(icons.isNotEmpty()) { "No icons found in the custom icons zip file or folder" }
    }

    fun copy(context: PatchRuntime, baseNames: Array<out String>) {
        baseNames.forEach { baseName ->
            val aliasName = morpheIconNamesByBaseName[baseName]
            val icon = icons[baseName] ?: aliasName?.let(icons::get) ?: return@forEach
            // A bitmap of the highest density, the system scales it down for the other densities.
            val qualifiers = if (icon.png) "xxxhdpi" else ""
            val directory = if (icon.png) "drawable-xxxhdpi" else "drawable"
            val extension = if (icon.png) "png" else "xml"
            val name = "${baseName}_custom"
            context.resources.addFile("drawable", name, "res/$directory/$name.$extension", icon.bytes, qualifiers)

            copied += baseName
            // Both names are valid for this icon, so the unused one is not a misspelled file name.
            if (aliasName != null && icons.containsKey(aliasName)) {
                copied += aliasName
            }
        }
    }

    /**
     * Logs the icons no included patch asked for, usually a misspelled file name.
     */
    fun warnUnused(context: PatchRuntime) {
        val unused = icons.keys.filter { it !in copied }.sorted()
        if (unused.isNotEmpty()) {
            context.log.warn("Custom icons not used by any included patch: ${unused.joinToString()}")
        }
    }

    private companion object {
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

        fun toIcon(baseName: String, found: List<Pair<String, ByteArray>>): Icon {
            // Two files for one icon, either in both formats or in two folders, leave it unclear which one to use.
            if (found.size > 1) {
                throw IllegalArgumentException(
                    "Custom icon $baseName is in the file more than once: ${found.joinToString { it.first }}"
                )
            }

            val (name, bytes) = found.single()
            val png = name.endsWith(".png")
            if (png) validatePng(name, bytes) else validateVector(name, bytes)

            return Icon(bytes, png)
        }

        fun validatePng(name: String, bytes: ByteArray) {
            // The signature is followed by the IHDR chunk, which starts with the width and height.
            if (bytes.size < 24 || !bytes.copyOfRange(0, 8).contentEquals(PNG_SIGNATURE)) {
                throw IllegalArgumentException("Custom icon $name is not a PNG image")
            }

            fun int(offset: Int) =
                (0 until 4).fold(0) { value, i -> (value shl 8) or (bytes[offset + i].toInt() and 0xFF) }

            val width = int(16)
            val height = int(20)
            // The buttons are square, a different shape would be squeezed.
            if (width != height) {
                throw IllegalArgumentException("Custom icon $name must be square, found ${width}x$height")
            }
        }

        fun validateVector(name: String, bytes: ByteArray) {
            val root = try {
                DocumentBuilderFactory.newInstance().apply {
                    isNamespaceAware = true
                    // Only the desktop parser knows this feature, the Android one does not resolve entities anyway.
                    runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                }.newDocumentBuilder().parse(bytes.inputStream()).documentElement.tagName
            } catch (ex: Exception) {
                throw IllegalArgumentException("Custom icon $name is not valid XML: ${ex.message}")
            }

            if (root != "vector" && root != "animated-vector") {
                throw IllegalArgumentException("Custom icon $name must be a vector drawable, found <$root>")
            }
        }
    }
}

