// Derived from Morphe's Settings assistant: https://github.com/MorpheApp/morphe-patches/pull/5927
// Licensed under the GNU General Public License v3.0.
// Modified by lavin33, 2026-12-04.

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.util.jar.JarEntry
import java.util.jar.JarInputStream
import java.util.jar.JarOutputStream
import java.util.zip.ZipFile
import org.gradle.api.artifacts.component.ModuleComponentIdentifier

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.ow2.asm:asm:9.9") }
}

// The optional Settings assistant: a DEX of its own that only the install-only assistant patch links. Its vendor
// libraries (LiteRT-LM, ML Kit GenAI and what they need) are resolved here, shrunk and repackaged by one R8 run,
// so nothing of them can meet the app's own classes or the bundle's other extensions. Neither the LiteRT-LM native
// library nor any model is packaged: both are downloaded after the user agrees.

val liteRtAar by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

// The Kotlin runtime the vendor libraries need. The workspace removes it from extension classpaths, so it is
// resolved on its own; R8 repackages it with the rest and keeps only what is used.
val kotlinRuntime = configurations.detachedConfiguration(
    dependencies.create("org.jetbrains.kotlin:kotlin-stdlib:2.4.21"),
    dependencies.create("org.jetbrains:annotations:23.0.0"),
)

val r8 = configurations.detachedConfiguration(dependencies.create("com.android.tools:r8:9.4.27"))

val liteRtJavaAbi = tasks.register<LiteRtJavaAbi>("liteRtJavaAbi") {
    archive.set(layout.file(liteRtAar.elements.map { it.single().asFile }))
    output.set(layout.buildDirectory.file("litertlm/javac-abi.jar"))
}

dependencies {
    // The shared extension classes the assistant calls; the shared DEX provides them at run time.
    compileOnly(project(path = ":shared:common", configuration = "assistantAbi"))
    testImplementation(project(path = ":shared:common", configuration = "assistantAbi"))
    compileOnly("androidx.annotation:annotation:1.11.0")
    // javac 17 reads the Java 21 LiteRT-LM classes through a signature-only copy; R8 reads the real ones.
    compileOnly(files(liteRtJavaAbi.flatMap { it.output }))
    liteRtAar("com.google.ai.edge.litertlm:litertlm-android:0.19.1")
    runtimeOnly("com.google.ai.edge.litertlm:litertlm-android:0.19.1") {
        // Kotlin reflection is only used by LiteRT-LM tools, which settings search does not expose.
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-reflect")
    }
    implementation("com.google.mlkit:genai-prompt:1.0.0") {
        exclude(group = "androidx.appcompat")
    }
    implementation("androidx.concurrent:concurrent-futures:1.2.0")
}

// Only annotations, and its embedded keep rules would pin names (CctBackendFactory) that must be repackaged.
configurations.named("runtimeClasspath") { exclude(group = "androidx.annotation", module = "annotation") }

val assistantJar = tasks.named<Jar>("jar").flatMap { it.archiveFile }
val assistantDexDir = layout.buildDirectory.dir("assistant-dex")
val dexAssistant by tasks.registering(JavaExec::class) {
    classpath = r8
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(17) }
    mainClass = "com.android.tools.r8.R8"
    val program = configurations.named("runtimeClasspath")
    val compile = configurations.named("compileClasspath")
    val rules = layout.projectDirectory.file("proguard-rules.pro")
    inputs.file(assistantJar)
    inputs.files(program)
    inputs.files(kotlinRuntime)
    inputs.files(compile)
    inputs.file(rules)
    outputs.dir(assistantDexDir)
    argumentProviders.add {
        val runtimeFiles = program.get().files
        // compileOnly libraries (the Android platform, the shared ABI, the app runtime) stay outside the DEX.
        // External modules on the compile classpath are the same libraries as the program's, in other versions.
        val libraries = compile.get().incoming.artifacts.artifacts.filter { artifact ->
            val id = artifact.id.componentIdentifier
            id !is ModuleComponentIdentifier || id.group == "app.reseam"
        }.map { it.file }
        buildList {
            addAll(listOf("--release", "--min-api", "26", "--output", assistantDexDir.get().asFile.absolutePath))
            addAll(listOf("--pg-conf", rules.asFile.absolutePath))
            libraries.forEach { addAll(listOf("--lib", it.absolutePath)) }
            add(assistantJar.get().asFile.absolutePath)
            (runtimeFiles + kotlinRuntime.files).forEach { add(it.absolutePath) }
        }
    }
    doFirst { assistantDexDir.get().asFile.deleteRecursively(); assistantDexDir.get().asFile.mkdirs() }
}

// Stage the ordinary extension DEX. The workspace's per-extension Kotlin relocation and shrinking never see the
// vendor classes: R8 above has already repackaged them (and the Kotlin runtime they need) into one flat package.
tasks.named("dex") {
    val stageDirectory = withGroovyBuilder { getProperty("output") as DirectoryProperty }
    withGroovyBuilder {
        (getProperty("sources") as ConfigurableFileCollection).setFrom()
        (getProperty("shippedAars") as ConfigurableFileCollection).setFrom()
    }
    dependsOn(dexAssistant)
    inputs.dir(assistantDexDir)
    setActions(emptyList())
    doLast {
        val stage = stageDirectory.get().asFile
        stage.deleteRecursively()
        stage.mkdirs()
        assistantDexDir.get().asFile.listFiles { file -> file.name.matches(Regex("classes\\d*\\.dex")) }
            .orEmpty().forEach { it.copyTo(stage.resolve(it.name), overwrite = true) }
        check(stage.resolve("classes.dex").isFile) { "The assistant produced no DEX" }
    }
}

/** Read the pinned Java 21 AAR and expose its signatures to the project's JDK 17 javac. */
@CacheableTask
abstract class LiteRtJavaAbi : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val archive: RegularFileProperty

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun generate() {
        val abi = output.get().asFile
        abi.parentFile.mkdirs()

        ZipFile(archive.get().asFile).use { aar ->
            JarInputStream(aar.getInputStream(aar.getEntry("classes.jar"))).use { input ->
                JarOutputStream(abi.outputStream().buffered()).use { jar ->
                    for (entry in generateSequence { input.nextJarEntry }) {
                        if (!entry.name.endsWith(".class")) continue

                        jar.putNextEntry(JarEntry(entry.name).apply { time = 0 })
                        jar.write(signature(input.readBytes()))
                        jar.closeEntry()
                    }
                }
            }
        }
    }

    private fun signature(bytes: ByteArray): ByteArray {
        val writer = ClassWriter(0)
        val visitor = object : ClassVisitor(Opcodes.ASM9, writer) {
            override fun visit(
                version: Int, access: Int, name: String, signature: String?, superName: String?,
                interfaces: Array<out String>?,
            ) {
                super.visit(minOf(version, Opcodes.V17), access, name, signature, superName, interfaces)
            }
        }
        ClassReader(bytes).accept(visitor, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        return writer.toByteArray()
    }
}
