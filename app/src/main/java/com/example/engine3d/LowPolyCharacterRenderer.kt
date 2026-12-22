package com.example.engine3d

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.model.CareerCatalog
import com.example.model.CharacterVisualProfile
import com.example.model.ClimbPhase
import com.example.model.LimbType
import com.example.model.LoweringMood
import com.example.model.PhysicsSnapshot
import com.example.model.SeasonalEnvironmentProfile
import kotlin.math.sin

internal class SkinnedCharUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uBones = GLES30.glGetUniformLocation(prog, "uBones[0]")
    val uBlinkWeight = GLES30.glGetUniformLocation(prog, "uBlinkWeight")
    val uExprWeight = GLES30.glGetUniformLocation(prog, "uExprWeight")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
    val uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")
    val uAmbLow = GLES30.glGetUniformLocation(prog, "uAmbLow")
    val uAmbHigh = GLES30.glGetUniformLocation(prog, "uAmbHigh")
    val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
    val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
    val uEnableRimSss = GLES30.glGetUniformLocation(prog, "uEnableRimSss")
    val uAlpha = GLES30.glGetUniformLocation(prog, "uAlpha")
    val uGazeOffset = GLES30.glGetUniformLocation(prog, "uGazeOffset")
    val uIrisColor = GLES30.glGetUniformLocation(prog, "uIrisColor")
    val uSkinTex = GLES30.glGetUniformLocation(prog, "uSkinTex")
    val uClothTex = GLES30.glGetUniformLocation(prog, "uClothTex")
}

/**
 * Single-call GPU Skinned Stylized-PBR Character Renderer used identically across:
 * 1) Active climbing gameplay & lowering (2-bone IK + climbing expressions + eye gaze)
 * 2) Character Editor live preview (breathing + blinking + live muscle/outfit/hair updates)
 * 3) Offscreen 256x256 3D Portrait Generator (warm 3/4 Pixar-style studio portrait)
 */
internal class StylizedCharacterRenderer {

    private var cachedHash: Int = 0
    private var cachedData: SkinnedCharacterData? = null
    private var cachedGpuMesh: GlSkinnedMesh? = null

    private var clipHandHash: Int = 0
    private var clipHandL: GlSkinnedMesh? = null
    private var clipHandR: GlSkinnedMesh? = null

    private val animState = CharacterAnimState()
    private val boneMatrices = FloatArray(SkinnedBones.BONE_COUNT * 16)
    private val modelMat = FloatArray(16)
    private val mvpMat = FloatArray(16)

    private val fallbackVisual: CharacterVisualProfile by lazy {
        val c = CareerCatalog.characters.first()
        CharacterVisualProfile.from(c, com.example.model.LifeStage.ADULT_PRO, c.baseSkills)
    }

    private fun ensureCharacterAsset(visual: CharacterVisualProfile): Pair<SkinnedCharacterData, GlSkinnedMesh> {
        val h = visual.visualHash()
        val existingData = cachedData
        val existingMesh = cachedGpuMesh
        if (h == cachedHash && existingData != null && existingMesh != null) {
            return existingData to existingMesh
        }
        cachedGpuMesh?.release()
        val built = CharacterMeshBuilders.buildSkinnedCharacter(visual)
        val gpu = GlSkinnedMesh(built.bodyMesh)
        cachedHash = h
        cachedData = built
        cachedGpuMesh = gpu
        return built to gpu
    }

    private fun ensureClipHands(visual: CharacterVisualProfile) {
        val app = visual.appearance
        val h = app.skinR.hashCode() * 31 + app.skinG.hashCode() * 17 + app.skinB.hashCode()
        if (h == clipHandHash && clipHandL != null && clipHandR != null) return
        clipHandL?.release(); clipHandR?.release()
        clipHandL = GlSkinnedMesh(CharacterMeshBuilders.buildClipHandSkinnedMesh(isLeft = true, app = app))
        clipHandR = GlSkinnedMesh(CharacterMeshBuilders.buildClipHandSkinnedMesh(isLeft = false, app = app))
        clipHandHash = h
    }

    fun release() {
        cachedGpuMesh?.release(); cachedGpuMesh = null; cachedData = null; cachedHash = 0
        clipHandL?.release(); clipHandL = null
        clipHandR?.release(); clipHandR = null
        clipHandHash = 0
    }

    fun renderEditor(
        program: Int,
        cu: SkinnedCharUniforms,
        vpMatrix: FloatArray,
        camPos: Vec3,
        profile: SeasonalEnvironmentProfile,
        enableRimSss: Boolean,
        texSkinId: Int,
        texClothingId: Int,
        centerX: Float,
        z0: Float,
        visual: CharacterVisualProfile?,
        elapsedMs: Long,
        dt: Float
    ) {
        val vis = visual ?: fallbackVisual
        val (data, mesh) = ensureCharacterAsset(vis)
        val tSec = elapsedMs * 0.001f

        val gx = sin(tSec * 0.55f) * 0.08f
        val gy = 0.06f + sin(tSec * 0.41f) * 0.04f
        animState.step(dt, tSec, targetExpr = 0.68f, targetGazeX = gx, targetGazeY = gy, breathRate = 1.6f)

        SkinnedPoseSolver.fillBindPose(data.rig, boneMatrices, timeSec = tSec, breathVal = animState.breathVal)

        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, centerX, 0f, z0)
        Matrix.multiplyMM(mvpMat, 0, vpMatrix, 0, modelMat, 0)

        drawSkinnedAsset(
            program = program, cu = cu, mesh = mesh, visual = vis,
            camPos = camPos,
            sunDir = Vec3(profile.sunDirX, profile.sunDirY, profile.sunDirZ).normalized(),
            sunCol = Triple(profile.sunColor.r, profile.sunColor.g, profile.sunColor.b),
            ambLow = Triple(profile.ambientLow.r, profile.ambientLow.g, profile.ambientLow.b),
            ambHigh = Triple(profile.ambientHigh.r, profile.ambientHigh.g, profile.ambientHigh.b),
            fogCol = Triple(profile.fogColor.r, profile.fogColor.g, profile.fogColor.b),
            fogDensity = profile.fogDensity,
            enableRimSss = enableRimSss,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            blink = animState.blinkWeight,
            expr = animState.exprWeight,
            gazeX = animState.gazeX,
            gazeY = animState.gazeY
        )
    }

    fun renderClimbing(
        program: Int,
        cu: SkinnedCharUniforms,
        vpMatrix: FloatArray,
        camPos: Vec3,
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        pelvisWorld: Vec3,
        chestWorld: Vec3,
        loweringMood: LoweringMood,
        profile: SeasonalEnvironmentProfile,
        enableRimSss: Boolean,
        texSkinId: Int,
        texClothingId: Int,
        visual: CharacterVisualProfile?,
        dt: Float
    ) {
        val vis = visual ?: fallbackVisual
        val (data, mesh) = ensureCharacterAsset(vis)
        val tSec = snap.elapsedMs * 0.001f

        val lh = snap.limbs[LimbType.LEFT_HAND]
        val rh = snap.limbs[LimbType.RIGHT_HAND]
        val minStam = minOf(lh?.stamina ?: 1f, rh?.stamina ?: 1f)
        val isLowering = snap.phase == ClimbPhase.LOWERING
        val targetExpr = when {
            isLowering && loweringMood == LoweringMood.CELEBRATING -> 0.95f
            isLowering && loweringMood == LoweringMood.EXHAUSTED_LIMP -> -0.78f
            snap.phase == ClimbPhase.FALLING -> -0.92f
            minStam < 0.34f -> -0.68f
            else -> 0.14f
        }
        val activeGazeX = when {
            lh != null && !lh.isAttached -> -0.35f
            rh != null && !rh.isAttached -> 0.35f
            else -> sin(tSec * 0.8f) * 0.15f
        }
        val activeGazeY = if (isLowering && loweringMood == LoweringMood.CELEBRATING) 0.10f else 0.38f
        val breathRate = if (minStam < 0.4f) 3.4f else 1.85f
        animState.step(dt, tSec, targetExpr, activeGazeX, activeGazeY, breathRate)

        SkinnedPoseSolver.solveClimbingPose(
            rig = data.rig,
            field = field,
            snap = snap,
            pelvisWorld = pelvisWorld,
            chestWorld = chestWorld,
            loweringMood = loweringMood,
            breathVal = animState.breathVal,
            outBones = boneMatrices
        )

        Matrix.setIdentityM(modelMat, 0)
        System.arraycopy(vpMatrix, 0, mvpMat, 0, 16)

        drawSkinnedAsset(
            program = program, cu = cu, mesh = mesh, visual = vis,
            camPos = camPos,
            sunDir = Vec3(profile.sunDirX, profile.sunDirY, profile.sunDirZ).normalized(),
            sunCol = Triple(profile.sunColor.r, profile.sunColor.g, profile.sunColor.b),
            ambLow = Triple(profile.ambientLow.r, profile.ambientLow.g, profile.ambientLow.b),
            ambHigh = Triple(profile.ambientHigh.r, profile.ambientHigh.g, profile.ambientHigh.b),
            fogCol = Triple(profile.fogColor.r, profile.fogColor.g, profile.fogColor.b),
            fogDensity = profile.fogDensity,
            enableRimSss = enableRimSss,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            blink = animState.blinkWeight,
            expr = animState.exprWeight,
            gazeX = animState.gazeX,
            gazeY = animState.gazeY
        )
    }

    fun renderPortraitBust(
        program: Int,
        cu: SkinnedCharUniforms,
        vpMatrix: FloatArray,
        camPos: Vec3,
        sunDir: Vec3,
        sunCol: Triple<Float, Float, Float>,
        ambLow: Triple<Float, Float, Float>,
        ambHigh: Triple<Float, Float, Float>,
        fogCol: Triple<Float, Float, Float>,
        texSkinId: Int,
        texClothingId: Int,
        visual: CharacterVisualProfile
    ) {
        val (data, mesh) = ensureCharacterAsset(visual)
        SkinnedPoseSolver.fillBindPose(data.rig, boneMatrices, timeSec = 0.25f, breathVal = 0.1f)
        Matrix.setIdentityM(modelMat, 0)
        System.arraycopy(vpMatrix, 0, mvpMat, 0, 16)

        drawSkinnedAsset(
            program = program, cu = cu, mesh = mesh, visual = visual,
            camPos = camPos,
            sunDir = sunDir,
            sunCol = sunCol,
            ambLow = ambLow,
            ambHigh = ambHigh,
            fogCol = fogCol,
            fogDensity = 0.002f,
            enableRimSss = true,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            blink = 0f,
            expr = 0.85f,
            gazeX = 0.06f,
            gazeY = 0.04f
        )
    }

    fun renderClipHandCloseUp(
        program: Int,
        cu: SkinnedCharUniforms,
        vpMatrix: FloatArray,
        camPos: Vec3,
        handPos: Vec3,
        isLeft: Boolean,
        profile: SeasonalEnvironmentProfile,
        enableRimSss: Boolean,
        texSkinId: Int,
        texClothingId: Int,
        visual: CharacterVisualProfile?
    ) {
        val vis = visual ?: fallbackVisual
        ensureClipHands(vis)
        val mesh = (if (isLeft) clipHandL else clipHandR) ?: return

        for (b in 0 until SkinnedBones.BONE_COUNT) {
            Matrix.setIdentityM(boneMatrices, b * 16)
        }
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, handPos.x, handPos.y, handPos.z)
        Matrix.rotateM(modelMat, 0, 180f, 0f, 1f, 0f)
        val scale = (0.76f + vis.heightScale * 0.28f) * 1.16f
        Matrix.scaleM(modelMat, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMat, 0, vpMatrix, 0, modelMat, 0)

        drawSkinnedAsset(
            program = program, cu = cu, mesh = mesh, visual = vis,
            camPos = camPos,
            sunDir = Vec3(profile.sunDirX, profile.sunDirY, profile.sunDirZ).normalized(),
            sunCol = Triple(profile.sunColor.r, profile.sunColor.g, profile.sunColor.b),
            ambLow = Triple(profile.ambientLow.r, profile.ambientLow.g, profile.ambientLow.b),
            ambHigh = Triple(profile.ambientHigh.r, profile.ambientHigh.g, profile.ambientHigh.b),
            fogCol = Triple(profile.fogColor.r, profile.fogColor.g, profile.fogColor.b),
            fogDensity = profile.fogDensity,
            enableRimSss = enableRimSss,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            blink = 0f,
            expr = 0f,
            gazeX = 0f,
            gazeY = 0f
        )
    }

    private fun drawSkinnedAsset(
        program: Int,
        cu: SkinnedCharUniforms,
        mesh: GlSkinnedMesh,
        visual: CharacterVisualProfile,
        camPos: Vec3,
        sunDir: Vec3,
        sunCol: Triple<Float, Float, Float>,
        ambLow: Triple<Float, Float, Float>,
        ambHigh: Triple<Float, Float, Float>,
        fogCol: Triple<Float, Float, Float>,
        fogDensity: Float,
        enableRimSss: Boolean,
        texSkinId: Int,
        texClothingId: Int,
        blink: Float,
        expr: Float,
        gazeX: Float,
        gazeY: Float
    ) {
        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(cu.uMVP, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(cu.uModel, 1, false, modelMat, 0)
        GLES30.glUniformMatrix4fv(cu.uBones, SkinnedBones.BONE_COUNT, false, boneMatrices, 0)
        GLES30.glUniform1f(cu.uBlinkWeight, blink)
        GLES30.glUniform1f(cu.uExprWeight, expr)
        GLES30.glUniform3f(cu.uCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(cu.uSunDir, sunDir.x, sunDir.y, sunDir.z)
        GLES30.glUniform3f(cu.uSunColor, sunCol.first, sunCol.second, sunCol.third)
        GLES30.glUniform3f(cu.uAmbLow, ambLow.first, ambLow.second, ambLow.third)
        GLES30.glUniform3f(cu.uAmbHigh, ambHigh.first, ambHigh.second, ambHigh.third)
        GLES30.glUniform3f(cu.uFogColor, fogCol.first, fogCol.second, fogCol.third)
        GLES30.glUniform1f(cu.uFogDensity, fogDensity)
        GLES30.glUniform1f(cu.uEnableRimSss, if (enableRimSss) 1f else 0f)
        GLES30.glUniform1f(cu.uAlpha, 1f)
        GLES30.glUniform2f(cu.uGazeOffset, gazeX, gazeY)

        // Warm expressive iris color matching hair/character palette
        val hR = visual.appearance.hairR; val hG = visual.appearance.hairG
        val isBlonde = hR > 0.65f && hG > 0.55f
        val irisR = if (isBlonde) 0.20f else if (visual.appearance.isFemale) 0.36f else 0.30f
        val irisG = if (isBlonde) 0.52f else if (visual.appearance.isFemale) 0.26f else 0.24f
        val irisB = if (isBlonde) 0.74f else 0.16f
        GLES30.glUniform3f(cu.uIrisColor, irisR, irisG, irisB)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texSkinId)
        GLES30.glUniform1i(cu.uSkinTex, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texClothingId)
        GLES30.glUniform1i(cu.uClothTex, 1)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        mesh.draw()
        GLES30.glDisable(GLES30.GL_BLEND)
    }
}
