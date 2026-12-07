// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.shared.translations

import app.morphe.extension.shared.settings.TranslationSettings
import app.morphe.extension.shared.settings.preference.bindings.UrlLink
import app.morphe.patches.shared.settings.SETTINGS_SCHEMA
import app.morphe.patches.shared.settings.addTranslations
import app.morphe.patches.shared.settings.compiledString
import app.reseam.patch.OptionPath
import app.reseam.patch.PatchRuntime
import app.reseam.patch.RunList
import app.reseam.patch.settings.onAction
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.w3c.dom.Element
import org.xml.sax.SAXException
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

// Array of all possible app languages.
val APP_LANGUAGES = arrayOf(
    "af", "am", "ar", "ar-rXB", "as", "az",
    "b+es+419", "b+sr+Latn", "be", "bg", "bn", "bs",
    "ca", "cs",
    "da", "de",
    "el", "en-rAU", "en-rCA", "en-rGB", "en-rIN", "en-rXA", "en-rXC", "es", "es-rUS", "et", "eu",
    "fa", "fi", "fil-rPH", "fr", "fr-rCA",
    "gl", "gu",
    "hi", "hr", "hu", "hy",
    "id", "in", "is", "it", "iw",
    "ja",
    "ka", "kk", "km", "kn", "ko", "ky",
    "lo", "lt", "lv",
    "mk", "ml", "mn", "mr", "ms", "my",
    "nb", "ne", "nl", "no",
    "or",
    "pa", "pl", "pt", "pt-rBR", "pt-rPT",
    "ro", "ru",
    "si", "sk", "sl", "sq", "sr", "sv", "sw",
    "ta", "te", "th", "tl", "tr",
    "uk", "ur", "uz",
    "vi",
    "zh", "zh-rCN", "zh-rHK", "zh-rTW", "zu",
)

private val selections = RunList<TranslationSelection>()
private val regionSeparator = Regex("-r(?=[a-z]{2}(?:-|$)|[0-9]{3}(?:-|$))")
private val defaultLocales = APP_LANGUAGES.mapTo(hashSetOf(), ::normalizeLocale)

private data class TranslationSelection(
    val custom: Map<String, String>?,
    val bundled: Set<String>,
    val locales: LocaleSelection?,
)

fun PatchRuntime.selectTranslations(
    sourceDirectory: String,
    customPath: OptionPath?,
    requested: String?,
    supported: Set<String>,
    resources: String?,
) {
    val selected = requested?.split(',')?.mapTo(hashSetOf(), String::trim)
    val bundled = if (selected == null || "all" in selected) supported else supported.intersect(selected)
    val custom = customPath?.readTranslations()
    if (custom == null) addTranslations(sourceDirectory, bundled)
    selections.add(TranslationSelection(custom, bundled.mapTo(hashSetOf(), ::normalizeLocale),
        LocaleSelection.from(resources)))
}

fun PatchRuntime.bindTranslationsLink() {
    onAction(TranslationSettings.translations) { UrlLink.open(activity, string("https://rvxtranslate.vercel.app/")) }
}

/** Called after the settings host has emitted its schema and localized string tables. */
fun PatchRuntime.applyTranslations(filterRvxPicker: Boolean) {
    val selection = selections.values.lastOrNull() ?: return
    val custom = selection.custom
    val aliases = custom?.let { translationAliases(readSettingsSchema(), it) }
    val prefix = SETTINGS_SCHEMA.substringBeforeLast('/') + "/strings/"
    for (path in files.list()) {
        if (!path.startsWith(prefix) || !path.endsWith(".json")) continue
        val locale = path.substringAfterLast('/').removeSuffix(".json")
        if (locale == "default") {
            if (custom != null && aliases != null) {
                val tableName = path.removePrefix(prefix).substringBefore('/')
                overrideDefaultStrings(path, custom, aliases[tableName].orEmpty())
            }
            continue
        }
        if (custom != null || normalizeLocale(locale) !in selection.bundled
            || selection.locales?.keeps(locale) == false) {
            files.delete(path)
        }
    }

    custom?.forEach { (name, value) -> resources.setString(name, value) }
    val locales = selection.locales ?: return
    if (filterRvxPicker) filterRvxLanguagePicker(locales)
    for (component in files.components()) {
        val componentFiles = files.component(component)
        val componentResources = resources.component(component)
        for (path in componentResources.paths("xml", "locales_config").distinct()) {
            componentFiles.editXml(path) {
                findByTag("locale").forEach { locale ->
                    locale["android:name"]?.takeIf { it.isNotEmpty() && !locales.keeps(it) }?.let { locale.remove() }
                }
            }
        }
        val table = componentFiles.read("resources.arsc") ?: continue
        val length = filterLocaleResourceTable(table, locales::keeps)
        if (length != table.size) componentFiles.writeStored("resources.arsc", ByteArrayInputStream(table, 0, length))
    }
}

private fun PatchRuntime.overrideDefaultStrings(
    path: String,
    custom: Map<String, String>,
    aliases: Map<String, String>,
) {
    val table = JsonParser.parseString(checkNotNull(files.read(path)).decodeToString()).asJsonObject
    var changed = false
    for ((name, value) in custom) {
        if (!table.has(name)) continue
        table.addProperty(name, value)
        changed = true
    }
    for ((name, value) in aliases) {
        table.addProperty(name, value)
        changed = true
    }
    if (changed) files.write(path, table.toString().encodeToByteArray())
}

private fun PatchRuntime.readSettingsSchema() =
    JsonParser.parseString(checkNotNull(files.read(SETTINGS_SCHEMA)).decodeToString()).asJsonObject

private fun JsonObject.settingsRows() = getAsJsonArray("sections").asSequence()
    .flatMap { it.asJsonObject.getAsJsonArray("settings").asSequence() }
    .map { it.asJsonObject }

/** Maps legacy strings.xml preference labels to the string table references in the emitted rows. */
private fun translationAliases(schema: JsonObject, custom: Map<String, String>): Map<String, Map<String, String>> {
    val tables = mutableMapOf<String, MutableMap<String, String>>()
    for (row in schema.settingsRows()) {
        val key = row["key"].asString
        for (field in listOf("title", "summary")) {
            val label = row[field]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val value = custom["${key}_$field"] ?: continue
            val table = label["table"]?.asString ?: continue
            tables.getOrPut(table, ::mutableMapOf)[label["name"].asString] = value
        }
    }
    return tables
}

private fun PatchRuntime.filterRvxLanguagePicker(locales: LocaleSelection) {
    val schema = readSettingsSchema()
    val picker = schema.settingsRows()
        .first { it["key"].asString == "revanced_language" }
    val choices = picker.getAsJsonArray("choices")
    for (index in choices.size() - 1 downTo 0) {
        if (!locales.keepsPickerLanguage(choices[index].asJsonObject["value"].asString)) choices.remove(index)
    }
    files.write(SETTINGS_SCHEMA, schema.toString().encodeToByteArray())
}

internal class LocaleSelection private constructor(private val selected: Set<String>) {
    fun keeps(tag: String): Boolean {
        val locale = normalizeLocale(tag)
        return locale == "en" || locale in selected || selected.any { choice ->
            locale.isVariantOf(choice) || choice.isVariantOf(locale)
        }
    }

    fun keepsPickerLanguage(tag: String): Boolean {
        val language = normalizeLocale(tag)
        return language == "default" || language == "en" || selected.any { it.substringBefore('-') == language }
    }

    companion object {
        fun from(request: String?): LocaleSelection? {
            val selected = request?.splitToSequence(',')?.map(String::trim)?.filter(String::isNotEmpty)
                ?.map(::normalizeLocale)?.toSet() ?: return null
            if ("all" in selected || selected.containsAll(defaultLocales)) return null
            return LocaleSelection(selected)
        }
    }
}

private fun String.isVariantOf(base: String) = length > base.length && this[base.length] == '-' && startsWith(base)

private fun normalizeLocale(tag: String): String {
    val locale = tag.lowercase().removePrefix("b+").replace('+', '-').replace(regionSeparator, "-")
    val language = locale.substringBefore('-')
    val canonical = when (language) {
        "in" -> "id"
        "iw" -> "he"
        "ji" -> "yi"
        "fil" -> "tl"
        else -> return locale
    }
    return canonical + locale.substring(language.length)
}

private fun OptionPath.readTranslations(): Map<String, String> {
    val file = File(path)
    if (file.isDirectory) {
        val data = requireNotNull(readFile("strings.xml")) { "Custom translations folder must contain strings.xml" }
        return ByteArrayInputStream(data).use(::readTranslationsXml)
    }
    require(file.name == "strings.xml") { "Custom translations must be a strings.xml file" }
    return file.inputStream().use(::readTranslationsXml)
}

internal fun readTranslationsXml(input: InputStream): Map<String, String> {
    val builder = DocumentBuilderFactory.newInstance().apply { isExpandEntityReferences = false }.newDocumentBuilder()
    builder.setEntityResolver { _, _ -> throw SAXException("External entities in strings.xml are not allowed") }
    val document = builder.parse(input)
    val root = document.documentElement
    require(document.doctype == null && root.tagName == "resources") { "Expected an Android strings.xml" }
    return buildMap {
        val children = root.childNodes
        for (index in 0 until children.length) {
            val string = children.item(index) as? Element ?: continue
            if (string.tagName != "string") continue
            val key = string.getAttribute("name")
            require(key.isNotEmpty()) { "Missing name in strings.xml" }
            put(key, compiledString(string.textContent.trim()))
        }
    }
}
