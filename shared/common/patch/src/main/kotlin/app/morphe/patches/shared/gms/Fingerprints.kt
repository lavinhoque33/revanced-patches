package app.morphe.patches.shared.gms

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.stringValue
import app.reseam.patch.classTarget
import app.reseam.patch.method
import app.reseam.patch.methods

private val castContextFetchFingerprint = method("castContextFetchFingerprint") {
    strings("Error fetching CastContext.")
}

private const val CONTEXT = "Landroid/content/Context;"
private const val EXECUTOR = "Ljava/util/concurrent/Executor;"
private const val MEDIA_ROUTER_2 = "Landroid/media/MediaRouter2;"
private const val LIST = "Ljava/util/List;"

private val castSdkClientClass = classTarget("Cast SDK client class") { castContextFetchFingerprint.method.classDef }

/**
 * The method of the Cast SDK client that requests the CastContext: the context and the executor of the client
 * are loaded one after the other and passed to a static request.
 */
internal val initializeCastSdkClient = castSdkClientClass.methods("Cast SDK initialization") {
    returns("V")
    params()
    custom {
        instructions.windowed(3).any { (context, executor, request) ->
            context.opcode == Opcode.IGET_OBJECT && context.fieldRef?.fieldType == CONTEXT &&
                    executor.opcode == Opcode.IGET_OBJECT && executor.fieldRef?.fieldType == EXECUTOR &&
                    request.opcode == Opcode.INVOKE_STATIC &&
                    request.methodRef?.proto?.startsWith("($CONTEXT$EXECUTOR)") == true
        }
    }
}

/** AndroidX RegisteredMediaRouteProviderWatcher.scan(), where providers without a service are skipped. */
internal val mediaRouteProviderScan = methods("AndroidX Cast route provider scan") {
    returns("V")
    params()
    strings("android.media.MediaRouteProviderService")
    custom {
        instructions.windowed(2).any { (service, check) ->
            service.opcode == Opcode.IGET_OBJECT &&
                    service.fieldRef?.let { it.definingClass == "Landroid/content/pm/ResolveInfo;" && it.name == "serviceInfo" } == true &&
                    check.opcode == Opcode.IF_EQZ
        }
    }
}

/** The routes MediaRouter2 gives AndroidX: the field of the router, a call that returns a list, its result. */
private fun routerRoutesShape(instructions: List<app.reseam.patch.types.Instruction>) =
    instructions.windowed(3).any { (router, call, result) ->
        router.opcode == Opcode.IGET_OBJECT && router.fieldRef?.fieldType == MEDIA_ROUTER_2 &&
                call.methodRef?.proto?.endsWith(")$LIST") == true && result.opcode == Opcode.MOVE_RESULT_OBJECT
    }

/**
 * AndroidX MediaRoute2Provider.refreshRoutes(), across direct and R8-outlined getRoutes calls.
 * Some builds drop the error message, so the key alone is enough where it is the only candidate.
 */
internal val mediaRoute2RefreshRoutesByKey = methods("AndroidX MediaRouter2 route refresh") {
    returns("V")
    params()
    strings("androidx.mediarouter.media.KEY_ORIGINAL_ROUTE_ID")
    custom { routerRoutesShape(instructions) }
}

internal val mediaRoute2RefreshRoutesByMessage = methods("AndroidX MediaRouter2 route refresh with message") {
    returns("V")
    params()
    strings("androidx.mediarouter.media.KEY_ORIGINAL_ROUTE_ID", "Cannot find the original route Id. route=")
    custom { routerRoutesShape(instructions) }
}

internal val droidGuardSignatureFingerprint = method("droidGuardSignatureFingerprint") {
    returns("Z")
    strings(
        "SHA-256",
        "Failed to verify signatures"
    )
}

internal val gmsServiceBrokerFingerprint = method("gmsServiceBrokerFingerprint") {
    returns("V")
    strings("mServiceBroker is null, client disconnected")
}

internal val googlePlayUtilityFingerprint = method("googlePlayUtilityFingerprint") {
    returns("I")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    paramsLike("L", "I")
    strings(
        "This should never happen.",
        "MetadataValueReader",
    )
}

internal val serviceCheckFingerprint = method("serviceCheckFingerprint") {
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    paramsLike("L", "I")
    strings("Google Play Services not available")
}

internal val sslGuardFingerprint = method("sslGuardFingerprint") {
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    strings("Cannot initialize SslGuardSocketFactory will null")
}

internal val eCatcherFingerprint = methods("eCatcherFingerprint") {
    returns("V")
    opcode(Opcode.NEW_ARRAY)
    strings("ECatcher disabled: level: %s, category: %s, message: %s")
    hasParam("Ljava/util/function/Function;")
}

internal val primesApiFingerprint = method("primesApiFingerprint") {
    returns("V")
    strings("PrimesApiImpl.java")
    name("<init>")
}

internal val primesBackgroundInitializationFingerprint = method("primesBackgroundInitializationFingerprint") {
    opcode(Opcode.NEW_INSTANCE)
    stringsStartingWith("Primes init triggered from background in package:")
    custom {
        instructions.any {
            it.opcode == Opcode.CONST_STRING &&
                    it.stringValue?.startsWith("Primes init triggered from background in package:") == true
        }
    }
}

internal val primesLifecycleEventFingerprint = method("primesLifecycleEventFingerprint") {
    exactFlags(AccessFlags.PRIVATE or AccessFlags.FINAL)
    returns("V")
    params()
    opcode(Opcode.NEW_INSTANCE)
    stringsStartingWith("Primes did not observe lifecycle events in the expected order.")
    custom {
        instructions.any {
            it.opcode == Opcode.CONST_STRING &&
                    it.stringValue?.startsWith("Primes did not observe lifecycle events in the expected order.") == true
        }
    }
}

internal val primeMethodFingerprint = methods("primeMethodFingerprint") {
    strings("com.google.android.GoogleCamera", "com.android.vending")
}
