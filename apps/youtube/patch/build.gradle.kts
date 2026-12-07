// Modified by lavinhoque33, 2026-12-04.
reseamStrings { objectName = "app.morphe.patches.youtube.YouTubePatchStrings" }

dependencies {
    compileOnly(project(":shared:common:patch"))

    // The settings layout tests build the schema the patch edits.
    testImplementation("com.google.code.gson:gson:2.15.0")
}

// Bytecode-focused tests construct instructions with the same SDK as the patch.
configurations.testImplementation {
    extendsFrom(configurations.compileOnly.get())
}
