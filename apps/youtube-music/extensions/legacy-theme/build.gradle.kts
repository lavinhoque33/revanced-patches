// Modified by lavinhoque33, 2026-12-03

val d8 = configurations.detachedConfiguration(dependencies.create("com.android.tools:r8:9.4.27"))
val legacyClasses = tasks.named<Jar>("jar").flatMap { it.archiveFile }
val legacyDexDir = layout.buildDirectory.dir("legacy-theme-dex")
val dexLegacyTheme by tasks.registering(JavaExec::class) {
    classpath = d8
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(17) }
    mainClass = "com.android.tools.r8.D8"
    inputs.file(legacyClasses)
    outputs.dir(legacyDexDir)
    argumentProviders.add {
        listOf("--release", "--min-api", "21", "--output", legacyDexDir.get().asFile.absolutePath,
            legacyClasses.get().asFile.absolutePath)
    }
    doFirst { legacyDexDir.get().asFile.mkdirs() }
}

// Stage an ordinary extension DEX, not an APK asset. Reseam 1.4.0's workspace D8 has a fixed API 24
// floor; this Java-only provider needs neither the bundle Kotlin stdlib nor D8 global synthetics.
tasks.named("dex") {
    val stageDirectory = withGroovyBuilder { getProperty("output") as DirectoryProperty }
    dependsOn(dexLegacyTheme)
    inputs.dir(legacyDexDir)
    setActions(emptyList())
    doLast {
        legacyDexDir.get().file("classes.dex").asFile.copyTo(
            stageDirectory.get().file("classes.dex").asFile, overwrite = true,
        )
    }
}
