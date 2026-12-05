/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.patches.youtube.general.toolbar

import app.morphe.extension.youtube.patches.general.bindings.NavigationButtonsPatch
import app.morphe.patches.shared.fieldFromToString
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.shared.misc.fix.proto.protoDefaultInstanceFingerprintMatch0
import app.morphe.patches.youtube.utils.auth.AccountIdentityToStringFingerprint
import app.morphe.patches.youtube.utils.auth.IS_INCOGNITO_STRING
import app.morphe.patches.youtube.utils.navigation.BrowseFragmentOnCreateViewFingerprint
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.FieldTarget

private const val HOME_TOOLBAR =
    "Lapp/morphe/extension/youtube/patches/general/NavigationButtonsPatch\$HomeToolbar;"
private const val MESSAGE = "Lcom/google/protobuf/MessageLite;"
private const val LIST = "Ljava/util/List;"
private const val COLLECTION = "Ljava/util/Collection;"
private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"

private fun MethodTarget.invocations(vararg opcodes: Opcode) = method.instructions.asSequence()
    .filter { it.opcode in opcodes }.mapNotNull { it.methodRef }.distinct().toList()

private fun PatchRuntime.instanceField(owner: String, type: String) = bytecode.findClass(owner)?.fields
    ?.singleOrNull { it.fieldType == type && !AccessFlags.STATIC.isSet(it.accessFlags) }
    ?.let { field(owner, it.name, type) }

private fun constructor(owner: String, type: String) = methods("Native model copy constructor") {
    inClass(klass(owner))
    name("<init>")
    params(type)
}.all.singleOrNull()

private fun returnsModel(owner: String, type: String) = methods("Native model getter") {
    inClass(klass(owner))
    params()
    returns(type)
    custom { !AccessFlags.STATIC.isSet(info.accessFlags.toInt()) }
}.all.singleOrNull()

private data class AccountState(val field: FieldTarget, val signedIn: MethodTarget)

private fun PatchRuntime.accountState(browse: String): AccountState? {
    val incognito = AccountIdentityToStringFingerprint.fieldFromToString(IS_INCOGNITO_STRING).ref
    val managers = methods("Account sign-out state") {
        returns("Z")
        strings("user_signed_out")
    }.all.map { it.owner }.distinct()
    for (manager in managers) {
        val signedIn = methods("Account sign-in method") {
            inClass(klass(manager))
            params()
            returns("Z")
            custom { instructions.any { it.opcode == Opcode.IGET_BOOLEAN && it.fieldRef == incognito } }
        }.all.singleOrNull() ?: continue
        val pending = ArrayDeque(klass(manager).classDef.info.interfaces)
        val visited = mutableSetOf<String>()
        while (pending.isNotEmpty()) {
            val type = pending.removeFirst()
            if (!visited.add(type)) continue
            val account = bytecode.findClass(type) ?: continue
            pending.addAll(account.info.interfaces)
            val field = instanceField(browse, type) ?: continue
            val call = methods("Account interface sign-in method") {
                inClass(klass(type))
                name(signedIn.name)
                params()
                returns("Z")
            }.all.singleOrNull() ?: continue
            return AccountState(field, call)
        }
    }
    return null
}

/** Adds the inbox button to the resolved Home toolbar without changing shared or page-local model lists. */
internal fun PatchRuntime.hookHomeToolbarNotifications(topBar: MethodTarget): Boolean {
    val owner = topBar.owner
    val subscriptions = methods("Subscriptions toolbar policy") {
        inClass(klass(owner))
        returns("Z")
        strings("FEsubscriptions")
    }.all.singleOrNull() ?: return false
    val pane = subscriptions.invocations(Opcode.INVOKE_DIRECT, Opcode.INVOKE_DIRECT_RANGE).singleOrNull {
        it.definingClass == owner && it.parameterTypes.isEmpty()
    } ?: return false
    val static = subscriptions.invocations(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE)
    val paneKey = static.singleOrNull { it.parameterTypes.singleOrNull() == pane.returnType } ?: return false
    val browseId = static.singleOrNull { it.returnType == STRING && it.parameterTypes.size == 1 } ?: return false
    val endpoint = subscriptions.invocations(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE).singleOrNull {
        it.definingClass == paneKey.returnType && it.returnType == browseId.parameterTypes.single() &&
            it.parameterTypes.isEmpty()
    } ?: return false
    val browse = BrowseFragmentOnCreateViewFingerprint.owner
    val account = accountState(browse) ?: return false

    val constructors = topBar.invocations(Opcode.INVOKE_DIRECT, Opcode.INVOKE_DIRECT_RANGE).filter {
        it.name == "<init>" && it.parameterTypes.size == 1
    }
    val setter = methods("Toolbar model action bar setter") {
        returns("V")
        paramsLike("L")
        strings("Null actionBarModel")
    }.all.singleOrNull { candidate -> constructors.any { it.definingClass == candidate.owner } } ?: return false
    val toolbarBuilder = setter.owner
    val toolbarConstructor = constructors.singleOrNull { it.definingClass == toolbarBuilder } ?: return false
    val toolbarType = toolbarConstructor.parameterTypes.single()
    val buildToolbar = returnsModel(toolbarBuilder, toolbarType) ?: return false
    val stockToolbar = returnsModel(owner, toolbarType) ?: return false
    if (pane !in stockToolbar.invocations(Opcode.INVOKE_DIRECT, Opcode.INVOKE_DIRECT_RANGE)) return false
    val actionBarType = setter.parameterTypes.single()
    val actionBar = instanceField(toolbarType, actionBarType) ?: return false
    val setMenu = methods("Toolbar menu setter") {
        returns("V")
        paramsLike("L")
        strings("Null menuItems")
    }.all.singleOrNull { constructor(it.owner, actionBarType) != null } ?: return false
    val actionBuilder = setMenu.owner
    val buildActionBar = returnsModel(actionBuilder, actionBarType) ?: return false
    val menuType = setMenu.parameterTypes.single()
    val menuField = instanceField(actionBarType, menuType) ?: return false
    val copyMenu = methods("Native toolbar collection copy") {
        inClass(klass(menuType))
        flags(AccessFlags.STATIC)
        returns(menuType)
        params(COLLECTION)
    }.all.singleOrNull() ?: return false

    val makeButton = topBar.invocations(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE).singleOrNull {
        it.returnType.startsWith('L') && it.parameterTypes.size == 4 && it.parameterTypes[2] == LIST
    } ?: return false
    val factory = instanceField(owner, makeButton.definingClass) ?: return false
    val lifecycle = instanceField(owner, makeButton.parameterTypes[3]) ?: return false
    val logContext = topBar.invocations(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE).singleOrNull {
        it.returnType == makeButton.parameterTypes[0] && it.parameterTypes.isEmpty()
    } ?: return false
    val logOwner = instanceField(owner, logContext.definingClass) ?: return false
    val rendererType = makeButton.parameterTypes[1]
    val buttonType = makeButton.returnType
    val renderer = instanceField(buttonType, rendererType) ?: return false
    val rendererDefault = protoDefaultInstanceFingerprintMatch0(rendererType).field()

    val rendererGetter = klass(buttonType).addMethod("patch_getToolbarRenderer", "()$MESSAGE") {
        returnValue(thisObject.field(renderer))
    }
    val nativeAccount = klass(browse).addMethod("patch_isHomeToolbarSignedIn", "()Z") {
        val manager = thisObject.field(account.field)
        whenNotNull(manager) { returnValue(manager.callInterface(account.signedIn.owner, account.signedIn.name, account.signedIn.proto)) }
        returnFalse()
    }
    val toolbar = klass(owner)
    toolbar.classDef.addInterface(HOME_TOOLBAR)
    toolbar.addMethod("patch_getToolbarButtonRenderer", "($OBJECT)$MESSAGE") {
        whenInstanceOf(param(0), buttonType) { returnValue(param(0).cast(buttonType).call(rendererGetter)) }
        returnNull()
    }
    toolbar.addMethod("patch_createToolbarNotificationsButton", "($MESSAGE)$OBJECT") {
        val log = thisObject.field(logOwner).callInterface(logContext.definingClass, logContext.name, logContext.proto)
        val inbox = callStatic("Ljava/util/Collections;", "singletonList", "($OBJECT)$LIST", string("FEnotifications_inbox"))
        val button = thisObject.field(factory).callVirtual(
            makeButton.definingClass, makeButton.name, makeButton.proto,
            log, param(0).cast(rendererType), inbox, thisObject.field(lifecycle),
        )
        returnValue(button)
    }
    val paneGetter = klass(owner).method(pane.name) { params(); returns(pane.returnType) }
    stockToolbar.after {
        val original = result
        whenNotNull(original) {
            val active = thisObject.call(paneGetter)
            whenInstanceOf(active, browse) {
                val key = callStatic(paneKey.definingClass, paneKey.name, paneKey.proto, active)
                val command = key.callVirtual(endpoint.definingClass, endpoint.name, endpoint.proto)
                val id = callStatic(browseId.definingClass, browseId.name, browseId.proto, command)
                whenTrue(string("FEwhat_to_watch").callVirtual(STRING, "equals", "($OBJECT)Z", id)) {
                    val signedIn = active.cast(browse).call(nativeAccount)
                    val current = original.field(actionBar)
                    whenNotNull(current) {
                        val menu = current.field(menuField)
                        whenNotNull(menu) {
                            val changed = NavigationButtonsPatch.restoreHomeToolbarNotifications(
                                thisObject.cast(HOME_TOOLBAR), menu, id, signedIn, staticField(rendererDefault),
                            )
                            whenNotNull(changed) {
                                val action = newInstance(actionBuilder, "($actionBarType)V", current)
                                action.call(setMenu, call(copyMenu, changed))
                                val builder = newInstance(toolbarBuilder, toolbarConstructor.proto, original)
                                builder.call(setter, action.call(buildActionBar))
                                original.assign(builder.call(buildToolbar))
                            }
                        }
                    }
                }
            }
        }
    }
    return true
}
