// Modified by lavinhoque33, 2026-12-04

package app.morphe.patches.shared.translations

import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TABLE = 0x0002
private const val PACKAGE = 0x0200
private const val TYPE = 0x0201
private const val TYPE_CONFIG = 20
private const val CONFIG_LOCALE = 8
private const val CONFIG_SCRIPT = 36
private const val CONFIG_VARIANT = 40

/**
 * Removes unselected ResTable_type chunks in place. Keep type specs, string pools and entry IDs unchanged so
 * the manifest, layouts, DEX and retained resources continue to refer to the same IDs.
 */
internal fun filterLocaleResourceTable(bytes: ByteArray, keepLocale: (String) -> Boolean): Int {
    val table = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    fun type(offset: Int) = table.getShort(offset).toInt() and 0xffff
    fun header(offset: Int) = type(offset + 2)
    fun size(offset: Int) = table.getInt(offset + 4)
    fun copy(from: Int, to: Int, length: Int) {
        if (from != to) bytes.copyInto(bytes, to, from, from + length)
    }

    check(type(0) == TABLE && size(0) == bytes.size) { "Invalid Android resource table" }
    var read = header(0)
    var write = read
    while (read < bytes.size) {
        val chunkSize = size(read)
        check(chunkSize >= 8 && chunkSize <= bytes.size - read) { "Invalid Android resource chunk" }
        if (type(read) != PACKAGE) {
            copy(read, write, chunkSize)
            write += chunkSize
        } else {
            val packageHeader = header(read)
            val typePool = table.getInt(read + 268)
            val keyPool = table.getInt(read + 276)
            val packageStart = write
            copy(read, write, packageHeader)
            write += packageHeader
            var child = read + packageHeader
            val end = read + chunkSize
            while (child < end) {
                val length = size(child)
                check(length >= 8 && length <= end - child) { "Invalid Android resource package chunk" }
                val locale = if (type(child) == TYPE) table.localeAt(child + TYPE_CONFIG) else null
                if (locale == null || keepLocale(locale)) {
                    if (child == read + typePool) table.putInt(packageStart + 268, write - packageStart)
                    if (child == read + keyPool) table.putInt(packageStart + 276, write - packageStart)
                    copy(child, write, length)
                    write += length
                }
                child += length
            }
            table.putInt(packageStart + 4, write - packageStart)
        }
        read += chunkSize
    }
    table.putInt(4, write)
    return write
}

private fun ByteBuffer.localeAt(config: Int): String? {
    val language = config + CONFIG_LOCALE
    if (get(language) == 0.toByte()) return null
    val size = getInt(config)
    return buildString {
        appendCode(this@localeAt, language, 'a')
        val script = config + CONFIG_SCRIPT
        if (size >= CONFIG_SCRIPT + 4 && this@localeAt.get(script) != 0.toByte()) {
            append('-')
            repeat(4) { append(this@localeAt.get(script + it).toInt().toChar()) }
        }
        val region = language + 2
        if (this@localeAt.get(region) != 0.toByte()) {
            append('-')
            appendCode(this@localeAt, region, '0')
        }
        if (size >= CONFIG_VARIANT + 8 && this@localeAt.get(config + CONFIG_VARIANT) != 0.toByte()) {
            append('-')
            for (index in CONFIG_VARIANT until CONFIG_VARIANT + 8) {
                val byte = this@localeAt.get(config + index)
                if (byte == 0.toByte()) break
                append(byte.toInt().toChar())
            }
        }
    }
}

private fun StringBuilder.appendCode(buffer: ByteBuffer, offset: Int, base: Char) {
    val first = buffer.get(offset).toInt() and 0xff
    val second = buffer.get(offset + 1).toInt() and 0xff
    if (first and 0x80 == 0) {
        append(first.toChar())
        append(second.toChar())
    } else {
        append(base + (second and 0x1f))
        append(base + (((first and 0x03) shl 3) or (second ushr 5)))
        append(base + ((first and 0x7c) ushr 2))
    }
}
