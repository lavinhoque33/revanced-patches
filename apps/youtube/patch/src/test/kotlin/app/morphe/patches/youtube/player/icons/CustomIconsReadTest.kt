/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.icons

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The Custom icons option reads a zip file given directly, as Morphe's option does. */
class CustomIconsReadTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private fun zip(vararg entries: Pair<String, String>): File = temporary.newFile("icons.zip").also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }

    @Test
    fun zipFileGivenDirectlyListsIconsOfAnyFolderAndSkipsEverythingElse() {
        val source = zip(
            "morphe_player_play.xml" to "<vector/>",
            "pack/icons/morphe_player_pause.png" to "png",
            "__MACOSX/._morphe_player_play.xml" to "metadata",
            "pack/._morphe_player_pause.png" to "metadata",
            "pack/readme.txt" to "text",
            "pack/" to "",
        )

        val icons = readZipIcons(source.inputStream()).map { (name, _) -> name }

        assertEquals(listOf("morphe_player_play.xml", "morphe_player_pause.png"), icons)
    }

    @Test
    fun zipFileGivenDirectlyKeepsTheBytesOfEachIcon() {
        val source = zip("morphe_player_play.xml" to "<vector/>")

        val icons = readZipIcons(source.inputStream())

        assertEquals("<vector/>", icons.single().second.decodeToString())
    }
}
