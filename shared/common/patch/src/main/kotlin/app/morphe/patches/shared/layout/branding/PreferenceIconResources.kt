// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.shared.layout.branding

import app.reseam.patch.PatchRuntime
import org.w3c.dom.Element
import java.io.StringWriter
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

private val pathDataStart = Regex("^[Mm][\\d\\s.,-]")

fun Map<String, String>.resolvePreferenceIconKeys(): Map<String, String> = buildMap {
    for (key in this@resolvePreferenceIconKeys.keys) {
        var current = key
        val visited = mutableSetOf<String>()
        while (visited.add(current)) {
            val value = this@resolvePreferenceIconKeys[current] ?: break
            if (pathDataStart.containsMatchIn(value)) {
                put(key, current)
                break
            }
            current = value
        }
    }
}

fun PatchRuntime.addPreferenceDrawable(name: String, vector: String) {
    resources.addFile("drawable", name, "res/drawable/$name.xml", vector.encodeToByteArray())
}

/** Bolds the painted contours and fits them into the app's 24dp stock icon slot without clipping. */
fun preferenceVector(source: String, bold: Boolean = false, stock: Boolean = false, cairo: Boolean = false): String {
    if (!bold && !stock && !cairo) return source

    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(source.byteInputStream())
    val vector = document.documentElement
    if (vector.tagName != "vector") return source

    val paths = vector.getElementsByTagName("path")
    for (index in 0 until paths.length) {
        val path = paths.item(index) as Element
        val fill = path.getAttribute("android:fillColor")
        if (bold && fill.isNotEmpty() && fill != "#00000000") {
            path.setAttribute("android:strokeColor", fill)
            path.setAttribute("android:strokeWidth", if (stock) "36" else "28")
            path.setAttribute("android:strokeLineJoin", "round")
        }
    }

    val groups = vector.getElementsByTagName("group")
    if (stock) {
        vector.setAttribute("android:width", "24dp")
        vector.setAttribute("android:height", "24dp")
        val pivotX = vector.getAttribute("android:viewportWidth").toFloat() / 2
        val pivotY = vector.getAttribute("android:viewportHeight").toFloat() / 2
        var scale = 1.04
        for (index in 0 until paths.length) {
            val path = paths.item(index) as Element
            val bounds = vectorPathBounds(path.getAttribute("android:pathData")) ?: continue
            val padding = (path.getAttribute("android:strokeWidth").toDoubleOrNull() ?: 0.0) / 2
            val extentX = maxOf(pivotX - bounds.left, bounds.right - pivotX) + padding
            val extentY = maxOf(pivotY - bounds.top, bounds.bottom - pivotY) + padding
            scale = minOf(scale, (pivotX * 29 / 30) / extentX, (pivotY * 29 / 30) / extentY)
        }
        if (groups.length > 0) {
            val group = groups.item(0) as Element
            group.setAttribute("android:pivotX", pivotX.toString())
            group.setAttribute("android:pivotY", pivotY.toString())
            group.setAttribute("android:scaleX", scale.toString())
            group.setAttribute("android:scaleY", scale.toString())
        }
    } else if (cairo) {
        for (index in 0 until groups.length) {
            val group = groups.item(index) as Element
            group.setAttribute("android:scaleX", "0.6")
            group.setAttribute("android:scaleY", "0.6")
        }
    }
    return StringWriter().also {
        TransformerFactory.newInstance().newTransformer().transform(DOMSource(document), StreamResult(it))
    }.toString()
}
