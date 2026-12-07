// Modified by lavinhoque33, 2026-12-04.

reseamStrings { objectName = "app.morphe.patches.music.MusicPatchStrings" }

dependencies {
    compileOnly(project(":shared:common:patch"))
    // The player menus share their video effects editor, presets and legacy setting keys.
    compileOnly(project(":apps:youtube:settings"))
}

// Bytecode-focused tests construct instructions with the same SDK as the patch.
configurations.testImplementation {
    extendsFrom(configurations.compileOnly.get())
}
