/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5137
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.youtube.video.effects

import app.morphe.extension.youtube.patches.bindings.VideoEffectsPatch
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.insertLiteralOverride
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.dismiss.dismissPlayerHookPatch
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_20_51_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.morphe.patches.youtube.video.videoid.videoIdPatch
import app.reseam.patch.ExtMethod
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.methodTarget
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.redirectTo
import app.reseam.patch.replace
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val GL_VIDEO_RENDERER_FLAG = 45727453L

private const val GLES20 = "Landroid/opengl/GLES20;"
private const val EGL14 = "Landroid/opengl/EGL14;"
private const val IMAGE = "Landroid/media/Image;"
private const val SURFACE_TEXTURE = "Landroid/graphics/SurfaceTexture;"
private const val MEDIA_FORMAT = "Landroid/media/MediaFormat;"
private const val EGL_CONFIG = "Landroid/opengl/EGLConfig;"
private const val EGL_SURFACE = "Landroid/opengl/EGLSurface;"
private const val SURFACE = "Landroid/view/Surface;"

private const val IMAGE_READER_RENDERER =
    "Lcom/google/android/libraries/youtube/media/player/exo2/ImageReaderMediaGlRenderer;"

private const val VERTEX_SHADER_PART = "texCoordVar = (texTransMat * vTexCoord).xy;"
private const val FRAGMENT_SHADER_PART = "gl_FragColor = texture2D(texture, texCoordVar);"
private const val VIEW_TYPE_STRING = ";vdgsv."
private const val SURFACE_SETUP_STRING = "c.MediaViewManager"
private val VIEW_TYPE_ENUM_CONSTANTS = listOf("GL_SURFACE", "DUAL_SURFACE")

private const val EGL_HELPER_INTERFACE = $$"Lapp/morphe/extension/youtube/patches/VideoEffectsPatch$EglHelper;"
private const val VIDEO_RENDERER_INTERFACE = $$"Lapp/morphe/extension/youtube/patches/VideoEffectsPatch$VideoRenderer;"

private const val RESOURCES = "youtube/videoeffects"

private val rows = SettingsRows()

/** A part of the app's video renderer this version does not have, named for the warning. */
private class MissingRendererPart(part: String) : Exception(part)

private fun <T : Any> T?.orMissing(part: String): T = this ?: throw MissingRendererPart(part)

private fun requireRendererPart(condition: Boolean, part: String) {
    if (!condition) throw MissingRendererPart(part)
}

private class EglSurfaceHook(
    val method: MethodTarget,
    val configField: FieldRef,
    val eglSurfaceField: FieldRef,
    val surfaceField: FieldRef,
)

/** A renderer class that reads a frame, and the call that reads its time stamp: the frame is ready by then. */
private class DrawFrameHook(
    val method: MethodTarget,
    val eglHelperField: FieldRef,
    val frameType: String,
    val timestampCall: PointTarget,
    val setDataSpace: ExtMethod,
)

private class RendererHooks(
    val glRendererFlagReads: List<PointTarget>,
    val shaderConstructor: MethodTarget,
    val shaderDraw: MethodTarget,
    val eglSurface: EglSurfaceHook,
    val drawFrames: List<DrawFrameHook>,
    val videoFrameListeners: List<MethodTarget>,
    val chooseConfigCall: PointTarget,
    val secureViewChecks: List<MethodTarget>,
    val viewTypeReads: List<PointTarget>,
    val viewTypeEnum: String,
    val rendererInUseCheck: PointTarget?,
)

@Suppress("unused")
val videoEffectsPatch = patch(YouTubePatchStrings.videoEffects) {
    description(YouTubePatchStrings.videoEffectsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    // The video is reloaded when the effect changes, which needs the dismiss hook.
    dependsOn(sharedExtensionPatch, settingsPatch, versionCheckPatch, videoIdPatch, dismissPlayerHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        // The OpenGL video renderer that the effects use was added to the app in 20.51.
        if (!is_20_51_or_greater) {
            return@execute log.warn("Video effects: this patch needs YouTube 20.51 or newer. Skipping it.")
        }

        // The app is left unchanged if any part of its video renderer is not found.
        val hooks = try {
            findRendererHooks()
        } catch (missing: MissingRendererPart) {
            return@execute log.warn("Video effects: the video renderer has no ${missing.message}. Skipping it.")
        }

        hookVideoId(VideoEffectsPatch.setVideoId)
        hooks.addGlVideoRendererFlagHook()
        val rendererInUseCheck = hooks.rendererInUseCheck
        if (rendererInUseCheck == null) {
            log.warn(
                "Video effects: the video surface setup was not found. " +
                    "The first video after the app starts needs to load again to show an effect.",
            )
        } else {
            rendererInUseCheck.insertLiteralOverride(VideoEffectsPatch.useGlVideoRenderer)
        }
        hooks.addShaderHooks()
        hooks.addColorSpaceHooks()
        hooks.addSurfaceViewHooks()

        resources.copyResources(
            RESOURCES, "drawable", "morphe_ic_video_effect.xml", "morphe_ic_video_effect_delete.xml",
        )
        rows.addPreference(arrayOf("PREFERENCE_SCREEN: VIDEO", "SETTINGS: VIDEO_EFFECTS"))
        VideoEffectsPatch.isPatchIncluded.target.replace { returnTrue() }
    }
}

private fun PatchRuntime.findRendererHooks(): RendererHooks {
    val glRendererFlagReads = findGlRendererFlagReads()
    val shaderDraw = findShaderDraw()
    val shaderConstructor = findShaderConstructor(shaderDraw)
    val eglChooseConfig = findEglChooseConfig()
    val eglSurface = findEglSurface(eglChooseConfig)
    val drawFrames = findDrawFrames(eglSurface.method.owner)
    val videoFrameListeners = methods("Video frame listener") {
        flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        // Presentation time, release time, format and decoder output format.
        paramCount(4)
        param(0, "J")
        param(1, "J")
        param(3, MEDIA_FORMAT)
        // Skip the copies of the player that the fork bundles for audio, which never draw the video.
        custom { parameterTypes[2].startsWith("L") && !owner.startsWith("Lrvx/") }
    }.all.takeIf { it.isNotEmpty() }.orMissing("video frame listeners")
    val chooseConfigCall = eglChooseConfig.points("EGL choose config call") {
        invokeStatic { owner(EGL14); name("eglChooseConfig") }
    }.all.firstOrNull().orMissing("EGL config call")

    val picker = findViewTypePicker()
    val secureViewChecks = findSecureViewChecks(picker)
    val viewTypeFields = findViewTypeFields()
    val viewTypeReads = viewTypeFields.flatMap { viewType ->
        picker.points("Video view type read") {
            opcode(Opcode.SGET_OBJECT)
            field { owner(viewType.definingClass); name(viewType.name) }
        }.all
    }
    requireRendererPart(viewTypeReads.isNotEmpty(), "video view type reads")

    return RendererHooks(
        glRendererFlagReads, shaderConstructor, shaderDraw, eglSurface, drawFrames, videoFrameListeners,
        chooseConfigCall, secureViewChecks, viewTypeReads, viewTypeFields.first().fieldType,
        findRendererInUseCheck(drawFrames),
    )
}

/** The first read of the renderer flag in each method that reads it, which a result follows. */
private fun findGlRendererFlagReads(): List<PointTarget> {
    val flagMethods = methods("OpenGL video renderer flag") { literals(GL_VIDEO_RENDERER_FLAG) }.all
        .takeIf { it.isNotEmpty() }.orMissing("OpenGL video renderer flag")

    return flagMethods.map { flagMethod ->
        val read = flagMethod.points("OpenGL video renderer flag read") { literal(GL_VIDEO_RENDERER_FLAG) }.all
            .firstOrNull().orMissing("OpenGL video renderer flag")
        requireRendererPart(
            read.method.method.indexOfFirst(Opcode.MOVE_RESULT, read.index) != null,
            "OpenGL video renderer flag result",
        )
        read
    }
}

private fun findShaderDraw(): MethodTarget = methods("Passthrough shader draw") {
    returns("V")
    calls { owner(GLES20); name("glUseProgram") }
    calls { owner(GLES20); name("glUniformMatrix4fv") }
    calls { owner(GLES20); name("glDrawArrays") }
    strings("null shader input for recomposition")
}.all.firstOrNull().orMissing("passthrough shader draw method")

private fun PatchRuntime.findShaderConstructor(shaderDraw: MethodTarget): MethodTarget {
    val shaderClass = classTarget("Passthrough shader class") { checkNotNull(bytecode.findClass(shaderDraw.owner)) }
    return methods("Passthrough shader constructor") {
        inClass(shaderClass)
        name("<init>")
        stringsContaining(VERTEX_SHADER_PART, FRAGMENT_SHADER_PART)
    }.all.firstOrNull().orMissing("passthrough shader constructor")
}

private fun findEglChooseConfig(): MethodTarget = methods("EGL choose config") {
    returns("V")
    params()
    calls { owner(EGL14); name("eglChooseConfig") }
    strings("createEglConfig: eglChooseConfig#2")
}.all.firstOrNull().orMissing("EGL config method")

/** The fields this class keeps its config, window surface and input surface in. */
private fun PatchRuntime.findEglSurface(eglChooseConfig: MethodTarget): EglSurfaceHook {
    val eglClass = classTarget("EGL helper class") { checkNotNull(bytecode.findClass(eglChooseConfig.owner)) }
    val createSurface = methods("EGL create surface") {
        inClass(eglClass)
        returns("V")
        params(SURFACE)
        calls { owner(EGL14); name("eglCreateWindowSurface") }
    }.all.firstOrNull().orMissing("EGL surface method")

    val method = createSurface.method
    return EglSurfaceHook(
        createSurface,
        method.ownFieldAccess(Opcode.IGET_OBJECT, EGL_CONFIG).orMissing("EGL surface config field"),
        method.ownFieldAccess(Opcode.IPUT_OBJECT, EGL_SURFACE).orMissing("EGL window surface field"),
        method.ownFieldAccess(Opcode.IPUT_OBJECT, SURFACE).orMissing("EGL input surface field"),
    )
}

private fun PatchRuntime.findDrawFrames(eglHelperType: String): List<DrawFrameHook> {
    val imageReaderClass = bytecode.findClass(IMAGE_READER_RENDERER).orMissing("image reader draw method")
    val imageReader = methods("Image reader draw frame") {
        inClass(classTarget("Image reader renderer") { imageReaderClass })
        returns("V")
        params()
        accesses { type(eglHelperType) }
        calls { owner(IMAGE); name("getTimestamp") }
    }.all.firstOrNull().orMissing("image reader draw method")
    val imageTimestamp = imageReader.points("Image time stamp") {
        invokeVirtual { owner(IMAGE); name("getTimestamp") }
    }.all.firstOrNull().orMissing("renderer draw frame call")

    val surfaceTexture = methods("Surface texture draw frame") {
        returns("V")
        params()
        accesses { type(eglHelperType) }
        calls { owner(SURFACE_TEXTURE); name("updateTexImage") }
        calls { owner(SURFACE_TEXTURE); name("getTimestamp") }
    }.all.firstOrNull().orMissing("surface texture draw method")
    val textureTimestamp = surfaceTexture.points("Surface texture time stamp") {
        invokeVirtual { owner(SURFACE_TEXTURE); name("updateTexImage") }
        then(within = 10) { invokeVirtual { owner(SURFACE_TEXTURE); name("getTimestamp") } }
    }.all.firstOrNull().orMissing("renderer draw frame call")

    // Each renderer class gets its own method of the interface.
    requireRendererPart(imageReader.owner != surfaceTexture.owner, "separate renderer classes")

    return listOf(
        DrawFrameHook(
            imageReader,
            imageReader.method.ownFieldAccess(Opcode.IGET_OBJECT, eglHelperType).orMissing("image reader helper field"),
            IMAGE,
            imageTimestamp,
            VideoEffectsPatch.setImageDataSpace,
        ),
        DrawFrameHook(
            surfaceTexture,
            surfaceTexture.method.ownFieldAccess(Opcode.IGET_OBJECT, eglHelperType)
                .orMissing("surface texture helper field"),
            SURFACE_TEXTURE,
            textureTimestamp,
            VideoEffectsPatch.setTextureDataSpace,
        ),
    )
}

/**
 * The call where the surface setup of a video asks the renderer if it is in use: the setup draws the video
 * on the OpenGL renderer only if the answer is yes. The renderer answers no until the app gives it the
 * first video of the player, which happens after the surface setup of that first video.
 *
 * @return The call, or null if this version sets up the surface another way. The other hooks work without it.
 */
private fun PatchRuntime.findRendererInUseCheck(drawFrames: List<DrawFrameHook>): PointTarget? {
    // The interface that the renderer classes share.
    val rendererInterfaces = drawFrames
        .map { hook -> bytecode.findClass(hook.method.owner)?.interfaces.orEmpty().toSet() }
        .reduce { shared, interfaces -> shared intersect interfaces }
    val surfaceSetup = methods("Video surface setup") {
        returns("Ljava/lang/Boolean;")
        strings(SURFACE_SETUP_STRING)
    }.all.firstOrNull() ?: return null

    return rendererInterfaces.firstNotNullOfOrNull { rendererInterface ->
        surfaceSetup.points("Renderer in use call") {
            invokeInterface { owner(rendererInterface); returns("Z"); params() }
        }.all.singleOrNull()
    }
}

private fun findViewTypePicker(): MethodTarget = methods("Video view type picker") {
    returns("Z")
    paramCount(4)
    param(2, "Z")
    param(3, "Z")
    strings(VIEW_TYPE_STRING)
    custom { parameterTypes[0].startsWith("L") && parameterTypes[1].startsWith("L") }
}.all.firstOrNull().orMissing("video view type method")

/**
 * A surface view becomes a secure surface view if the cold config or the player config says so:
 * two calls without parameters that read a boolean, one after the other.
 */
private fun PatchRuntime.findSecureViewChecks(picker: MethodTarget): List<MethodTarget> {
    val checks = picker.method.secureViewCheckCalls().orMissing("secure surface view check")

    return checks.map { reference ->
        val check = methodTarget("Secure surface view check ${reference.name}") {
            bytecode.findClass(reference.definingClass)?.method(reference.name, reference.proto)
                .orMissing("secure surface view check")
        }
        requireRendererPart(
            check.method.instructions.any { it.opcode == Opcode.RETURN },
            "secure surface view check return",
        )
        check
    }
}

/** The fields that hold the GL and the dual surface view type of the enum that is set up in its initializer. */
private fun findViewTypeFields(): List<FieldRef> {
    val initializer = methods("Video view type enum") {
        name("<clinit>")
        strings(*VIEW_TYPE_ENUM_CONSTANTS.toTypedArray())
    }.all.firstOrNull().orMissing("video view type enum")

    return VIEW_TYPE_ENUM_CONSTANTS.map { constant ->
        initializer.method.enumConstantField(constant).orMissing("video view type enum")
    }
}

/** The field of [this] class that an instruction of this kind reads or writes, with this type. */
private fun Method.ownFieldAccess(access: Opcode, type: String): FieldRef? = instructions.firstNotNullOfOrNull {
    it.fieldRef?.takeIf { field -> it.opcode == access && field.fieldType == type && field.definingClass == owner }
}

private const val SECURE_VIEW_CHECK_GAP = 5

private fun Instruction.booleanGetterCall(): MethodRef? =
    methodRef?.takeIf { it.parameterTypes.isEmpty() && it.returnType == "Z" }

/**
 * The two checks after [VIEW_TYPE_STRING]: if-ne, a boolean getter, its result, if-nez, a second
 * getter within a few instructions, its result, if-eqz, and the read of a view type.
 */
private fun Method.secureViewCheckCalls(): List<MethodRef>? {
    val code = instructions
    val loaded = indexOfFirstString(VIEW_TYPE_STRING) ?: return null

    for (ifNe in loaded + 1 until code.size) {
        if (code[ifNe].opcode != Opcode.IF_NE) continue

        val first = code.getOrNull(ifNe + 1)?.booleanGetterCall() ?: continue
        if (code.getOrNull(ifNe + 2)?.opcode != Opcode.MOVE_RESULT) continue
        val ifNez = ifNe + 3
        if (code.getOrNull(ifNez)?.opcode != Opcode.IF_NEZ) continue

        for (second in ifNez + 1..ifNez + 1 + SECURE_VIEW_CHECK_GAP) {
            val reference = code.getOrNull(second)?.booleanGetterCall() ?: continue
            if (code.getOrNull(second + 1)?.opcode != Opcode.MOVE_RESULT) continue
            if (code.getOrNull(second + 2)?.opcode != Opcode.IF_EQZ) continue
            if (code.getOrNull(second + 3)?.opcode != Opcode.SGET_OBJECT) continue
            return listOf(first, reference)
        }
    }
    return null
}

private const val ENUM_FIELD_GAP = 10

/** The field the enum initializer stores the constant [name] in, shortly after it loads the name. */
private fun Method.enumConstantField(name: String): FieldRef? {
    val code = instructions
    val loaded = indexOfFirstString(name) ?: return null

    return (loaded + 1..minOf(loaded + ENUM_FIELD_GAP, code.lastIndex)).firstNotNullOfOrNull {
        code[it].fieldRef?.takeIf { _ -> code[it].opcode == Opcode.SPUT_OBJECT }
    }
}

private fun RendererHooks.addGlVideoRendererFlagHook() {
    glRendererFlagReads.forEach { it.insertLiteralOverride(VideoEffectsPatch.useGlVideoRenderer) }
}

private fun RendererHooks.addShaderHooks() {
    shaderConstructor.point { stringContains(VERTEX_SHADER_PART) }.captureAs("vertex").after {
        capture("vertex").assign(call(VideoEffectsPatch.getVertexShader, capture("vertex")))
    }
    shaderConstructor.point { stringContains(FRAGMENT_SHADER_PART) }.captureAs("fragment").after {
        capture("fragment").assign(call(VideoEffectsPatch.getFragmentShader, capture("fragment")))
    }

    shaderDraw.point { invokeStatic { owner(GLES20); name("glUseProgram") } }
        .redirectTo(VideoEffectsPatch.useProgram)
    shaderDraw.point { invokeStatic { owner(GLES20); name("glUniformMatrix4fv") } }
        .redirectTo(VideoEffectsPatch.setTextureTransform)
}

private fun RendererHooks.addColorSpaceHooks() {
    val eglClass = classTarget("EGL surface class") { eglSurface.method.method.classDef }
    eglSurface.method.method.classDef.addInterface(EGL_HELPER_INTERFACE)
    eglClass.addMethod("patch_getEglConfig", "()$EGL_CONFIG") {
        returnValue(thisObject.field(eglSurface.configField))
    }
    eglClass.addMethod("patch_setEglSurface", "($EGL_SURFACE)V") {
        thisObject.set(eglSurface.eglSurfaceField, param(0))
        returnVoid()
    }
    eglClass.addMethod("patch_getSurface", "()$SURFACE") {
        returnValue(thisObject.field(eglSurface.surfaceField))
    }

    drawFrames.forEach { hook ->
        hook.method.method.classDef.addInterface(VIDEO_RENDERER_INTERFACE)
        classTarget("${hook.method.owner} renderer") { hook.method.method.classDef }
            .addMethod("patch_getEglHelper", "()$EGL_HELPER_INTERFACE") {
                returnValue(thisObject.field(hook.eglHelperField).cast(EGL_HELPER_INTERFACE))
            }

        hook.timestampCall.captureArgumentAs("frame", 0, hook.frameType).before {
            call(hook.setDataSpace, capture("frame"))
            call(VideoEffectsPatch.updateOutputColorSpace, thisObject.cast(VIDEO_RENDERER_INTERFACE))
        }
    }

    videoFrameListeners.forEach { it.before { call(VideoEffectsPatch.setVideoFormat, param(3)) } }

    chooseConfigCall.redirectTo(VideoEffectsPatch.chooseEglConfig)
}

private fun RendererHooks.addSurfaceViewHooks() {
    // Videos with DRM get a secure surface view before these checks. The checks are hooked
    // where they are declared, so the other code that uses them also sees the surface view.
    secureViewChecks.forEach { check ->
        check.after { result.assign(call(VideoEffectsPatch.useSecureSurfaceView, result)) }
    }

    // A/B tests can draw the videos of hardware decoders on a GL or dual surface view.
    // Software decoders pick their view in another method.
    viewTypeReads.forEach { read ->
        read.captureAs("viewType").after {
            capture("viewType").assign(
                call(VideoEffectsPatch.getVideoViewType, capture("viewType")).cast(viewTypeEnum),
            )
        }
    }
}
