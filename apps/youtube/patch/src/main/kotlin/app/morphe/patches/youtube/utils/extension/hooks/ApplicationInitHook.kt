package app.morphe.patches.youtube.utils.extension.hooks

import app.morphe.patches.shared.extension.extensionHook
import app.reseam.patch.method

/**
 * Hooks the context when the app is launched as a regular application (and is not an embedded video playback).
 *
 * Matches the process names that onCreate of the base Application class checks, and not the
 * "Application.onCreate" trace string: 21.49 moved the trace code into a method of a class that is not a Context.
 */
// Extension context is the Application itself.
internal val applicationInitHook = extensionHook(
    fingerprint = method("applicationInitHook") {
        name("onCreate")
        returns("V")
        params()
        strings(":leakcanary", ":primes_lifeboat")
    }
)
