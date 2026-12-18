/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5441
 * https://github.com/MorpheApp/morphe-patches/pull/5484
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.interaction.cast

import app.morphe.extension.youtube.cast.bindings.CastMenuLounge
import app.morphe.patches.youtube.utils.playservice.is_21_47_or_greater
import app.reseam.patch.ClassTarget
import app.reseam.patch.CodeScope
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.ref
import app.reseam.patch.methodTarget
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.PointTarget
import app.reseam.patch.ValueRef

private const val SCREEN_MANAGER = "Lapp/morphe/extension/youtube/cast/CastMenuLounge\$ScreenManagerInterface;"
private const val SCREEN = "Lapp/morphe/extension/youtube/cast/CastMenuLounge\$ScreenInterface;"
private const val SCREEN_INFO = "Lapp/morphe/extension/youtube/cast/CastMenuLounge\$ScreenInfoInterface;"
private const val CLOUD_CHANNEL = "Lapp/morphe/extension/youtube/cast/CastMenuLounge\$CloudChannelInterface;"

private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"
private const val JSON = "Lorg/json/JSONObject;"
private const val MAP = "Ljava/util/Map;"
private const val LIST = "Ljava/util/List;"
private const val BUNDLE = "Landroid/os/Bundle;"
private const val ITERATOR = "Ljava/util/Iterator;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val FUTURE = "Lcom/google/common/util/concurrent/ListenableFuture;"

// Default the screen info constructor's list, two optional IDs and lounge token (parameters 4 to 7).
private const val SCREEN_INFO_DEFAULTS_MASK = 0xF0

/** The distance of a step that may follow its predecessor anywhere later in the method. */
private const val ANYWHERE_AFTER = 5000

/** Distance in instructions within which the two removals of a screen from the lists of the manager follow. */
private const val REMOVE_CALLS_WITHIN = 6

/** Everything the ad-free Cast route hooks, found before the first change to the app. */
internal class CastRoute(
    val manager: DexClass,
    val addScreen: Method,
    val removeScreen: Method,
    val managerConstructor: Method,
    val screenType: String,
    val screen: DexClass,
    val screenInfoType: String,
    val screenInfo: DexClass,
    val screenInfoConstructor: Method,
    val pairingInfoType: String,
    val screenIdType: String,
    val loungeDeviceIdType: String,
    val screenInfoField: FieldRef,
    val loungeDeviceIdField: FieldRef,
    val routes: MethodTarget,
    val routeScreen: PointTarget,
    val routeDescription: PointTarget,
    val discovery: Method,
    val discoveryRequestBundle: FieldRef,
    val channel: DexClass,
    val listenerType: String,
    val listenerMethod: Method,
    val messageType: String,
    val listenerField: FieldRef,
    val send: Method,
    val methodEnumType: String,
    val paramsFields: List<FieldRef>,
    val state: Method,
    val disconnect: Method,
    val connect: Method,
    val connectParams: FieldRef,
    val connectParamsMap: FieldRef,
    val sessionConnect: Method,
    val sessionChannelField: FieldRef,
)

private fun <T> List<T>.only(label: String): T =
    singleOrNull() ?: error("$label: expected one match, found $size")

private fun Method.target(): MethodTarget = methodTarget(descriptor) { this@target }

private fun DexClass.target(): ClassTarget = classTarget(descriptor) { this@target }

private fun PatchRuntime.classOf(descriptor: String): DexClass =
    bytecode.findClass(descriptor) ?: error("Class $descriptor not found")

private fun Method.callIndices(owner: String, name: String) = instructions.withIndex()
    .filter { (_, instruction) -> instruction.methodRef?.let { it.definingClass == owner && it.name == name } == true }
    .map { it.index }

private fun Method.removesScreenFromLists() = callIndices(COPY_ON_WRITE_ARRAY_LIST, "remove")
    .zipWithNext().any { (first, second) -> second - first <= REMOVE_CALLS_WITHIN }

private fun String.isClassType() = startsWith("L")

/**
 * Finds every class, method, field and instruction of the ad-free Cast route.
 *
 * @throws IllegalStateException with the part that was not found exactly once.
 */
internal fun PatchRuntime.resolveCastRoute(): CastRoute {
    val manager = screenManagerMarkers.all.map { it.method.classDef }.distinct().only("MDX screen manager")
    val addScreen = manager.methods.filter {
        it.returnType == "V" && it.parameterTypes.size == 1 && it.parameterTypes[0].isClassType() &&
            it.callIndices(COPY_ON_WRITE_ARRAY_LIST, "contains").isNotEmpty()
    }.only("addScreen")
    val screenType = addScreen.parameterTypes.single()
    val removeScreen = manager.methods.filter {
        it.returnType == "V" && it.parameterTypes == listOf(screenType) && it.removesScreenFromLists()
    }.only("removeScreen")
    val managerConstructor = manager.methods.filter {
        it.name == "<init>" && it.instructions.any { instruction -> instruction.opcode == Opcode.RETURN_VOID }
    }.only("screen manager constructor")

    val screen = classOf(screenType)
    val screenConstructor = screen.methods.filter {
        it.name == "<init>" && it.parameterTypes.size == 2 && it.parameterTypes[0].isClassType() &&
            it.parameterTypes[1] == "Z"
    }.only("screen constructor")
    val screenInfoType = screenConstructor.parameterTypes[0]
    val screenInfo = classOf(screenInfoType)
    val screenInfoConstructor = screenInfo.methods.filter {
        val types = it.parameterTypes
        it.name == "<init>" && types.size == 9 && types[0].isClassType() && types[1] == STRING &&
            types[2].isClassType() && types[3].isClassType() && types[4] == LIST && types[5].isClassType() &&
            types[6].isClassType() && types[7].isClassType() && types[8] == "I"
    }.only("screen info constructor")
    val loungeDeviceIdType = screenInfoConstructor.parameterTypes[3]
    val screenInfoField = screen.instanceFields.filter { it.fieldType == screenInfoType }.only("screen info field").ref
    val loungeDeviceIdField = screenInfo.instanceFields.filter { it.fieldType == loungeDeviceIdType }
        .only("lounge device ID field").ref

    val routes = mediaRouteProviderRoutes(manager.descriptor).all.only("route provider routes")
    val routeScreen = routes.point("Cast route screen") {
        opcode(Opcode.IGET_OBJECT)
        field {
            owner(manager.descriptor)
            type(COPY_ON_WRITE_ARRAY_LIST)
        }
        then(10) { invokeInterface { owner(ITERATOR); name("next") } }
        then(5) { opcode(Opcode.CHECK_CAST) }
    }.captureAs(ROUTE_SCREEN)
    // Only the setter of the description right after the "YouTube" label of the route.
    val routeDescription = routeScreen.next {
        string("YouTube")
        then(5) {
            opcode(Opcode.NEW_INSTANCE)
            then(ANYWHERE_AFTER) { invokeVirtual { returns("V"); params(STRING) } }
        }
    }.captureArgumentAs(ROUTE_DESCRIPTION, 1)
    routeScreen.index
    routeDescription.index

    val request = discoveryRequestConstructors.all.map { it.method.classDef }.distinct()
        .only("media route discovery request")
    val discovery = routes.method.classDef.methods.filter {
        it.returnType == "V" && it.parameterTypes == listOf(request.descriptor)
    }.only("discovery request change")
    val discoveryRequestBundle = request.fields.filter { it.fieldType == BUNDLE }.only("discovery request bundle").ref

    val channel = cloudChannelTerminations.all.map { it.method.classDef }.distinct().only("cloud channel")
    val handler = cloudSessionMessageHandlers.all.map { it.method.classDef }.distinct()
        .filter { it.interfaces.size == 1 }.only("cloud session message handler")
    val listenerType = handler.interfaces.single()
    val listenerMethod = classOf(listenerType).methods.only("cloud channel listener method")
    val messageType = listenerMethod.parameterTypes.only("cloud channel message")
    val listenerField = channel.instanceFields.filter { it.fieldType == listenerType }.only("cloud channel listener").ref
    val send = channel.methods.filter {
        it.returnType == FUTURE && it.parameterTypes.size == 2 && it.parameterTypes.all(String::isClassType)
    }.only("cloud channel send")
    val methodEnumType = send.parameterTypes[0]
    val paramsType = send.parameterTypes[1]
    val paramsFields = paramsFieldChain(paramsType)

    val state = channel.methods.filter {
        it.returnType == "I" && it.parameterTypes.isEmpty() && !it.isStatic
    }.only("cloud channel state")
    val disconnect = channel.methods.filter {
        val types = it.parameterTypes
        it.returnType == "V" && types.size == 4 && types[0].isClassType() && types[1] == "Z" && types[2] == "Z" &&
            types[3] == OPTIONAL
    }.only("cloud channel disconnect")

    val sessionConnect = cloudSessionConnects(channel.descriptor).all.only("cloud session connect")
    // The first write of a field of the channel after the two strings.
    val connectParams = sessionConnect.point("Cloud channel connect parameters") {
        string("setStatesParams")
        then(ANYWHERE_AFTER) {
            string("remotePlayabilityStatusParams")
            then(ANYWHERE_AFTER) {
                opcode(Opcode.IPUT_OBJECT)
                field { owner(channel.descriptor) }
            }
        }
    }.field().ref
    val connectParamsMap = classOf(connectParams.fieldType).fields.filter { it.fieldType == paramsType }
        .only("connect parameters map").ref
    val sessionChannelField = sessionConnect.method.classDef.fields.filter { it.fieldType == channel.descriptor }
        .only("cloud session channel").ref

    // 21.47 combines listener setup and connection in one method. Older apps call a separate connect().
    val connect = if (is_21_47_or_greater) {
        channel.methods.filter {
            it.returnType == "V" && it.parameterTypes == listOf(listenerType, "I")
        }.only("cloud channel connect")
    } else {
        val setListener = channel.methods.filter {
            it.returnType == "V" && it.parameterTypes == listOf(listenerType)
        }.only("cloud channel set listener")
        val called = setListener.instructions.mapNotNull { it.methodRef }.firstOrNull {
            it.definingClass == channel.descriptor && it.proto == "()V"
        } ?: error("cloud channel set listener: no connect call")
        channel.methods.filter { it.name == called.name && it.proto == called.proto }.only("cloud channel connect")
    }

    return CastRoute(
        manager, addScreen, removeScreen, managerConstructor, screenType, screen, screenInfoType, screenInfo,
        screenInfoConstructor, screenInfoConstructor.parameterTypes[0], screenInfoConstructor.parameterTypes[2],
        loungeDeviceIdType, screenInfoField, loungeDeviceIdField, routes, routeScreen, routeDescription, discovery,
        discoveryRequestBundle, channel, listenerType, listenerMethod, messageType, listenerField, send,
        methodEnumType, paramsFields, state, disconnect, connect, connectParams, connectParamsMap,
        sessionConnect.method, sessionChannelField,
    )
}

private const val ROUTE_SCREEN = "castRouteScreen"
private const val ROUTE_DESCRIPTION = "castRouteDescription"

/** The fields that lead from the parameters of a message to its map, one for each wrapping class. */
private fun PatchRuntime.paramsFieldChain(paramsType: String): List<FieldRef> {
    val fields = mutableListOf<FieldRef>()
    var type = paramsType
    while (type != MAP) {
        val field = classOf(type).instanceFields.only("message parameters of $type").ref
        fields += field
        type = field.fieldType
    }
    return fields
}

/** Exposes the screens, the screen manager and the cloud channel to the extension, and hooks them. */
internal fun installCastRoute(route: CastRoute) {
    val paramsMap = installCastBridges(route)
    installCastHooks(route, paramsMap)
}

/**
 * Exposes the screens, the screen manager and the cloud channel to the extension.
 *
 * @return The method of the channel that reads the map of the parameters of a message.
 */
private fun installCastBridges(route: CastRoute): MethodTarget {
    val screen = route.screen.target()
    route.screen.addInterface(SCREEN)
    screen.addMethod("patch_getScreenInfo", "()$OBJECT") { returnValue(thisObject.field(route.screenInfoField)) }

    val screenInfo = route.screenInfo.target()
    route.screenInfo.addInterface(SCREEN_INFO)
    screenInfo.addMethod("patch_getLoungeDeviceId", "()$STRING") {
        val loungeDeviceId = thisObject.field(route.loungeDeviceIdField)
        whenNull(loungeDeviceId) { returnNull() }
        returnValue(loungeDeviceId.callVirtual(OBJECT, "toString", "()$STRING"))
    }

    val manager = route.manager.target()
    route.manager.addInterface(SCREEN_MANAGER)
    manager.addMethod("patch_addScreen", "($STRING$STRING$STRING)$OBJECT") {
        val pairingInfo = newInstance(route.pairingInfoType, "(IZ)V", int(0), bool(false))
        val screenId = newInstance(route.screenIdType, "($STRING)V", param(1))
        val loungeDeviceId = newInstance(route.loungeDeviceIdType, "($STRING)V", param(2))
        val info = newInstance(
            route.screenInfoType, constructorProto(route.screenInfoConstructor),
            pairingInfo, param(0), screenId, loungeDeviceId, nullObject, nullObject, nullObject, nullObject,
            int(SCREEN_INFO_DEFAULTS_MASK),
        )
        val newScreen = newInstance(route.screenType, "(${route.screenInfoType}Z)V", info, bool(false))
        thisObject.call(route.addScreen.target(), newScreen)
        returnValue(newScreen)
    }
    manager.addMethod("patch_removeScreen", "($OBJECT)V") {
        thisObject.call(route.removeScreen.target(), param(0).cast(route.screenType))
        returnVoid()
    }

    val channel = route.channel.target()
    route.channel.addInterface(CLOUD_CHANNEL)
    val paramsMap = channel.addMethod("patch_getParamsMap", "($OBJECT)$MAP") {
        returnValue(readParamsMap(route, param(0)))
    }
    channel.addMethod("patch_receiveMessage", "($STRING$JSON)V") {
        val listener = thisObject.field(route.listenerField)
        whenNull(listener) { returnVoid() }
        val enumClass = callStatic(
            "Ljava/lang/Class;", "forName", "($STRING)Ljava/lang/Class;", string(dotted(route.methodEnumType)),
        )
        val method = callStatic(
            "Ljava/lang/Enum;", "valueOf", "(Ljava/lang/Class;$STRING)Ljava/lang/Enum;", enumClass, param(0),
        ).cast(route.methodEnumType)
        val message = newInstance(route.messageType, "(${route.methodEnumType}$JSON)V", method, param(1))
        listener.callInterface(route.listenerType, route.listenerMethod.name, route.listenerMethod.proto, message)
        returnVoid()
    }
    channel.addMethod("patch_getConnectParams", "()$MAP") {
        val connect = thisObject.field(route.connectParams)
        whenNull(connect) { returnNull() }
        returnValue(thisObject.call(paramsMap, connect.field(route.connectParamsMap)))
    }

    return paramsMap
}

private fun constructorProto(constructor: Method) = "(${constructor.parameterTypes.joinToString("")})V"

private fun dotted(descriptor: String) = descriptor.removePrefix("L").removeSuffix(";").replace('/', '.')

/** The map of the parameters of a message, or null if the parameters or a wrapping object are missing. */
private fun CodeScope.readParamsMap(route: CastRoute, params: ValueRef): ValueRef {
    var current = params
    route.paramsFields.forEachIndexed { index, field ->
        if (index == 0) current = current.cast(field.definingClass)
        whenNull(current) { returnNull() }
        current = current.field(field)
    }
    return current
}

/** Installs the hooks of the screen manager, the route provider and the cloud channel. */
private fun installCastHooks(route: CastRoute, paramsMap: MethodTarget) {
    route.managerConstructor.target().points("Screen manager constructor return") { opcode(Opcode.RETURN_VOID) }
        .all.last().before { CastMenuLounge.setScreenManager(thisObject.cast(SCREEN_MANAGER)) }

    route.removeScreen.target().before {
        val info = param(0).field(route.screenInfoField)
        whenTrue(CastMenuLounge.keepScreen(info.cast(SCREEN_INFO))) { returnVoid() }
    }

    // Only our paired routes lose the native "Playing YouTube" description.
    route.routeDescription.before {
        capture(ROUTE_DESCRIPTION).assign(
            CastMenuLounge.getRouteDescription(capture(ROUTE_SCREEN), capture(ROUTE_DESCRIPTION)),
        )
    }

    route.discovery.target().before {
        whenNotNull(param(0)) {
            CastMenuLounge.onRouteDiscoveryRequest(param(0).field(route.discoveryRequestBundle))
        } otherwise {
            CastMenuLounge.onRouteDiscoveryRequest(nullObject)
        }
    }

    route.sessionConnect.target().before {
        CastMenuLounge.onSessionConnect(
            thisObject.field(route.sessionChannelField).cast(CLOUD_CHANNEL),
            param(0).cast(SCREEN_INFO),
        )
    }

    route.connect.target().before {
        whenTrue(CastMenuLounge.isOurChannel(thisObject)) {
            if (is_21_47_or_greater) {
                whenNotNull(param(0)) { thisObject.set(route.listenerField, param(0)) }
            }
            CastMenuLounge.connect(thisObject)
            returnVoid()
        }
    }

    route.state.target().before {
        val state = CastMenuLounge.state(thisObject)
        whenNotEqual(state, int(-1)) { returnValue(state) }
    }

    route.send.target().before {
        val params = thisObject.call(paramsMap, param(1))
        val future = CastMenuLounge.send(thisObject, param(0), params)
        whenNotNull(future) { returnValue(future) }
    }

    route.disconnect.target().before {
        whenTrue(CastMenuLounge.disconnect(thisObject)) { returnVoid() }
    }
}
