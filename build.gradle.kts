// Modified by lavinhoque33, 2026-12-03
tasks.named("kotlinStdlib") {
    // R8 can strip this marker from its own output, but the separately dexed
    // extensions retain it on classes such as okhttp3.Headers.
    withGroovyBuilder {
        @Suppress("UNCHECKED_CAST")
        val rules = getProperty("rules") as Property<String>
        rules.set(rules.get() + "\n-keep interface app.reseam.kotlin.rvx_lavin.jvm.internal.markers.KMappedMarker")
    }
}
