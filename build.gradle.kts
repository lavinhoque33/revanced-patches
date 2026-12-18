// Modified by lavinhoque33, 2026-12-03
// Modified by lavin33, 2026-12-04

import java.util.zip.ZipFile

tasks.named("kotlinStdlib") {
    // R8 can strip this marker from its own output, but the separately dexed
    // extensions retain it on classes such as okhttp3.Headers.
    withGroovyBuilder {
        @Suppress("UNCHECKED_CAST")
        val rules = getProperty("rules") as Property<String>
        rules.set(rules.get() + "\n-keep interface app.reseam.kotlin.rvx_lavin.jvm.internal.markers.KMappedMarker")
    }
}

// The workspace shrinks the libraries of every extension with the rules of its own `shrinkDependencies` task, without
// Android's default enum rule. Tree shaking then drops `values()` of an enum that only reflection uses, and
// `EnumSet.copyOf` in commons-lang3's NumericEntityUnescaper (HTML entities of downloaded subtitles) fails with a
// NoSuchMethodException. This is the standard Android enum rule.
subprojects {
    tasks.configureEach {
        if (name != "shrinkDependencies") return@configureEach
        withGroovyBuilder {
            @Suppress("UNCHECKED_CAST")
            val rules = getProperty("rules") as Property<String>
            rules.set(
                rules.get() + "\n-keepclassmembers enum * {\n" +
                    "    public static **[] values();\n" +
                    "    public static ** valueOf(java.lang.String);\n}"
            )
        }
    }
}

tasks.register("portedTest") {
    group = "verification"
    description = "Runs all ported JVM extension and patch tests."
}

subprojects {
    plugins.withId("java") {
        dependencies.add("testImplementation", "junit:junit:4.13.2")
        val moduleTest = tasks.named("test")
        rootProject.tasks.named("portedTest") { dependsOn(moduleTest) }
        tasks.withType<Test>().configureEach {
            // Tests that inspect patch resources can resolve the workspace layout without guessing the cwd.
            systemProperty("rvx.projectDir", rootProject.projectDir.absolutePath)
        }
    }

    if (path in setOf(":shared:common", ":apps:youtube:extensions:offline-player")) {
        // Reseam extensions use JVM test classpaths; Robolectric still ships these AndroidX helpers as AARs.
        val robolectricAars = configurations.create("robolectricAars") {
            isTransitive = false
            isCanBeConsumed = false
        }
        val robolectricJarDir = layout.buildDirectory.dir("robolectric-aar-jars")
        val unpackRobolectricAars = tasks.register("unpackRobolectricAars") {
            inputs.files(robolectricAars)
            outputs.dir(robolectricJarDir)
            doLast {
                val destination = robolectricJarDir.get().asFile
                destination.mkdirs()
                for (aar in robolectricAars) {
                    ZipFile(aar).use { zip ->
                        zip.getInputStream(zip.getEntry("classes.jar")).use { input ->
                            destination.resolve("${aar.nameWithoutExtension}.jar").outputStream().use(input::copyTo)
                        }
                    }
                }
            }
        }
        plugins.withId("java") {
            dependencies {
                add("testImplementation", "org.robolectric:robolectric:4.16.1") {
                    exclude(group = "androidx.test", module = "monitor")
                    exclude(group = "androidx.test.espresso", module = "espresso-idling-resource")
                }
                add(robolectricAars.name, "androidx.test:monitor:1.8.0@aar")
                add(robolectricAars.name, "androidx.test.espresso:espresso-idling-resource:3.7.0@aar")
                add("testRuntimeOnly", fileTree(robolectricJarDir).builtBy(unpackRobolectricAars))
            }
        }
    }
}
