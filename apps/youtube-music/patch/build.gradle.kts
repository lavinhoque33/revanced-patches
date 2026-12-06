reseamStrings { objectName = "app.morphe.patches.music.MusicPatchStrings" }

dependencies {
    compileOnly(project(":shared:common:patch"))
}

// Bytecode-focused tests construct instructions with the same SDK as the patch.
configurations.testImplementation {
    extendsFrom(configurations.compileOnly.get())
}
