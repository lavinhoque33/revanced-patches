// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.shared.translations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class TranslationSelectionTest {
    @Test
    fun keepsRelatedVariantsAndPickerLanguageWithoutKeepingItsSiblingRegions() {
        val kept = checkNotNull(LocaleSelection.from("es, fr-rCA, iw, b+sr+Latn"))
        for (locale in listOf("es-rUS", "b+es+419", "fr", "fr-CA", "he-IL", "sr-Latn-RS", "en")) {
            assertTrue(locale, kept.keeps(locale))
        }
        for (locale in listOf("fr-FR", "sr-Cyrl", "de", "esx")) {
            assertFalse(locale, kept.keeps(locale))
        }
        assertTrue(kept.keepsPickerLanguage("FR"))
        assertTrue(kept.keepsPickerLanguage("DEFAULT"))
        assertTrue(kept.keepsPickerLanguage("HE"))
        assertFalse(kept.keepsPickerLanguage("DE"))
    }

    @Test
    fun unchangedAppLocaleOptionsKeepUnlistedStockLocales() {
        assertNull(LocaleSelection.from(null))
        assertNull(LocaleSelection.from(APP_LANGUAGES.joinToString(", ")))
        assertNull(LocaleSelection.from("en, ALL"))
        assertFalse(checkNotNull(LocaleSelection.from("")).keeps("es"))
    }

    @Test
    fun customStringsKeepAndroidPlaceholdersAndEscapedText() {
        val xml = """<resources xmlns:xliff="urn:oasis:names:tc:xliff:document:1.2">
            <string name="one">"It\'s &amp; yours\n<xliff:g id="n">%1${'$'}s</xliff:g>"</string>
            <string name="two">Replacement</string>
            <plurals name="three"><item quantity="other">Ignored</item></plurals>
        </resources>"""
        val values = xml.byteInputStream().use(::readTranslationsXml)
        assertEquals(mapOf("one" to "It's & yours\n%1\$s", "two" to "Replacement"), values)
    }

    @Test
    fun removesLocaleChunksWithoutRenumberingRetainedTypes() {
        val default = typeChunk(2)
        val french = typeChunk(3, "fr", "CA")
        val german = typeChunk(4, "de")
        val latin = typeChunk(5, "sr", "RS", "Latn")
        val rejectedSecondPackage = typeChunk(6, "th")
        val bytes = ByteBuffer.allocate(12 + 2 * 288 + 5 * 84).order(ByteOrder.LITTLE_ENDIAN)
        bytes.putShort(2).putShort(12).putInt(bytes.capacity()).putInt(2)
        val first = bytes.position()
        putPackage(bytes, default, german, french, latin)
        putPackage(bytes, rejectedSecondPackage)

        val keep = checkNotNull(LocaleSelection.from("fr-rCA, b+sr+Latn"))
        val length = filterLocaleResourceTable(bytes.array(), keep::keeps)
        assertEquals(12 + 2 * 288 + 3 * 84, length)
        assertEquals(length, bytes.getInt(4))
        assertEquals(288 + 3 * 84, bytes.getInt(first + 4))
        assertEquals(288, bytes.getInt(length - 288 + 4))
        assertEquals(2, bytes.get(first + 288 + 8).toInt())
        assertEquals(3, bytes.get(first + 288 + 84 + 8).toInt())
        assertEquals(5, bytes.get(first + 288 + 168 + 8).toInt())
    }

    private fun putPackage(buffer: ByteBuffer, vararg types: ByteArray) {
        val start = buffer.position()
        buffer.putShort(0x0200).putShort(288).putInt(288 + 84 * types.size)
        buffer.position(start + 288)
        types.forEach(buffer::put)
    }

    private fun typeChunk(id: Byte, language: String = "", region: String = "", script: String = ""): ByteArray {
        val buffer = ByteBuffer.allocate(84).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(0x0201).putShort(84).putInt(84).put(id)
        buffer.putInt(20, 64)
        buffer.position(28)
        buffer.put(language.toByteArray())
        buffer.position(30)
        buffer.put(region.toByteArray())
        buffer.position(56)
        buffer.put(script.toByteArray())
        return buffer.array()
    }
}
