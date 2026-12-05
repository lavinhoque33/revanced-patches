// Modified by lavinhoque33, 2026-12-05.
reseamStrings { objectName = "app.morphe.patches.shared.SharedPatchStrings" }

dependencies {
    implementation("com.google.code.gson:gson:2.15.0")
}

// Settings layout tests use schema types from the same SDK as the patch.
configurations.testImplementation {
    extendsFrom(configurations.compileOnly.get())
}

tasks.test {
    inputs.files(rootProject.fileTree("apps") {
        include("*/patch/src/main/resources/**/branding/**/monochrome/drawable/*.xml")
    }).withPathSensitivity(PathSensitivity.RELATIVE)
}
