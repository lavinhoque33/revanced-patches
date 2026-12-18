// Modified by lavinhoque33, 2026-12-04.
// Modified by lavin33, 2026-12-04

plugins {
    id("com.google.protobuf") version "0.10.1"
}

// Only the playback ABI is visible on the optional player's compile classpath; never dex a second copy.
val offlinePlaybackAbi by configurations.creating {
    isCanBeConsumed = true
    isCanBeResolved = false
}
val offlinePlaybackAbiJar by tasks.registering(Jar::class) {
    archiveClassifier.set("offline-playback-abi")
    from(tasks.named<JavaCompile>("compileJava").flatMap { it.destinationDirectory }) {
        include("**/OfflinePlaybackEngine.class", "**/OfflinePlaybackEngine\$Listener.class")
    }
}
artifacts.add(offlinePlaybackAbi.name, offlinePlaybackAbiJar)

// The optional Settings assistant calls the shared extension classes and never ships a copy of them.
val assistantAbi by configurations.creating {
    isCanBeConsumed = true
    isCanBeResolved = false
}
val assistantAbiJar by tasks.registering(Jar::class) {
    archiveClassifier.set("assistant-abi")
    from(sourceSets["main"].output.classesDirs) {
        include("app/morphe/extension/shared/**/*.class")
    }
}
artifacts.add(assistantAbi.name, assistantAbiJar)

dependencies {
    reseamSettings(project(":apps:youtube:settings"))
    reseamSettings(project(":apps:youtube-music:settings"))
    compileOnly("androidx.annotation:annotation:1.11.0")
    compileOnly("androidx.core:core-ktx:1.13.1")

    implementation("androidx.javascriptengine:javascriptengine:1.1.1")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    implementation("org.apache.commons:commons-collections4:4.6.0")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("org.apache.commons:commons-lang3:3.22.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("com.google.protobuf:protobuf-javalite:4.36.2")

    testImplementation("net.bytebuddy:byte-buddy:1.18.2")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    testImplementation("org.json:json:20240303")
    testImplementation("org.nanohttpd:nanohttpd:2.3.1")
}

tasks.withType<Test>().configureEach {
    // Robolectric's ParcelFileDescriptor close path accesses the JDK's FileDescriptor.
    jvmArgs("--add-opens=java.base/java.io=ALL-UNNAMED")
    // Robolectric keeps one sandbox per SDK level. With Gradle's 512 MB default the full suite runs out of
    // memory late in the run, while mapping the Android 11 framework resources.
    maxHeapSize = "2g"
}

protobuf {
    protoc { artifact = "com.google.protobuf:protoc:4.36.2" }
    generateProtoTasks {
        all().forEach { task -> task.builtins { named("java") { option("lite") } } }
    }
}
