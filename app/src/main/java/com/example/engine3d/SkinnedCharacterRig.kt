package com.example.engine3d

import android.opengl.GLES30
import com.example.model.CharacterVisualProfile
import com.example.model.ClimbPhase
import com.example.model.LimbType
import com.example.model.LoweringMood
import com.example.model.PhysicsSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 20-bone skeletal skinning & animation solver for stylized Pixar-inspired climbers.
 * Bind pose stands upright on +Y with soles at y = 0, facing +Z (character Left = +X, Right = -X).
 */
object SkinnedBones {
    const val PELVIS = 0
    const val SPINE = 1
    const val CHEST = 2
    const val NECK = 3
    const val HEAD = 4
    const val L_CLAVICLE = 5
    const val L_UPPER_ARM = 6
    const val L_FOREARM = 7
    const val L_HAND = 8
    const val R_CLAVICLE = 9
    const val R_UPPER_ARM = 10
    const val R_FOREARM = 11
    const val R_HAND = 12
    const val L_THIGH = 13
    const val L_SHIN = 14
    const val L_FOOT = 15
    const val R_THIGH = 16
    const val R_SHIN = 17
    const val R_FOOT = 18
    const val HAIR_TAIL = 19
    const val BONE_COUNT = 20

    const val STRIDE_FLOATS = 22
    const val STRIDE_BYTES = STRIDE_FLOATS * 4
}

class SkinnedMeshData(
    val vertices: FloatArray, // 22 floats/vert: pos(3), n(3), uv(2), colorMat(4), boneIds(2), weights(2), blinkDelta(3), exprDelta(3)
    val indices: IntArray
) {
    val vertexCount: Int get() = vertices.size / SkinnedBones.STRIDE_FLOATS
    val indexCount: Int get() = indices.size
}

data class RigJoints(
    val heightScale: Float,
    val shoulderHalfWidth: Float,
    val hipHalfWidth: Float,
    val pelvis: Vec3,
    val spine: Vec3,
    val chest: Vec3,
    val neck: Vec3,
    val headCenter: Vec3,
    val lClavicle: Vec3,
    val lShoulder: Vec3,
    val lElbow: Vec3,
    val lWrist: Vec3,
    val rClavicle: Vec3,
    val rShoulder: Vec3,
    val rElbow: Vec3,
    val rWrist: Vec3,
    val lHip: Vec3,
    val lKnee: Vec3,
    val lAnkle: Vec3,
    val rHip: Vec3,
    val rKnee: Vec3,
    val rAnkle: Vec3,
    val hairAnchor: Vec3,
    val upperArmLen: Float,
    val forearmLen: Float,
    val thighLen: Float,
    val shinLen: Float,
    val bindInverse: Array<FloatArray>
) {
    companion object {
        fun forVisual(visual: CharacterVisualProfile): RigJoints {
            val hs = visual.heightScale.coerceIn(0.82f, 1.18f)
            val isFemale = visual.appearance.isFemale
            val broad = if (visual.appearance.hasBroadShoulders) 1.07f else 1.0f
            val shW = (if (isFemale) 0.168f else 0.194f) * hs * broad
            val hipW = (if (isFemale) 0.104f else 0.094f) * hs

            val pelvis = Vec3(0f, 0.92f * hs, 0f)
            val spine = Vec3(0f, 1.12f * hs, 0.008f * hs)
            val chest = Vec3(0f, 1.35f * hs, 0f)
            val neck = Vec3(0f, 1.495f * hs, -0.006f * hs)
            val headCenter = Vec3(0f, 1.635f * hs, 0.006f * hs)

            // Relaxed A-pose arms (~44 deg below horizontal, slight forward elbow)
            val lClav = Vec3(0.06f * hs, 1.43f * hs, 0.004f * hs)
            val lSh = Vec3(shW, 1.415f * hs, -0.010f * hs)
            val lEl = Vec3(shW + 0.185f * hs, 1.225f * hs, -0.018f * hs)
            val lWr = Vec3(shW + 0.365f * hs, 1.055f * hs, 0.012f * hs)

            val rClav = Vec3(-lClav.x, lClav.y, lClav.z)
            val rSh = Vec3(-lSh.x, lSh.y, lSh.z)
            val rEl = Vec3(-lEl.x, lEl.y, lEl.z)
            val rWr = Vec3(-lWr.x, lWr.y, lWr.z)

            val lHip = Vec3(hipW, 0.895f * hs, 0f)
            val lKnee = Vec3(hipW + 0.006f * hs, 0.485f * hs, 0.010f * hs)
            val lAnkle = Vec3(hipW + 0.010f * hs, 0.085f * hs, -0.014f * hs)

            val rHip = Vec3(-lHip.x, lHip.y, lHip.z)
            val rKnee = Vec3(-lKnee.x, lKnee.y, lKnee.z)
            val rAnkle = Vec3(-lAnkle.x, lAnkle.y, lAnkle.z)

            val hairAnchor = Vec3(0f, 1.665f * hs, -0.105f * hs)

            val bindFrames = Array(SkinnedBones.BONE_COUNT) { FloatArray(16) }
            val fwd = Vec3(0f, 0f, 1f)
            val up = Vec3(0f, 1f, 0f)

            setFrameFromYAndZ(bindFrames[SkinnedBones.PELVIS], pelvis, (spine - pelvis).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.SPINE], spine, (chest - spine).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.CHEST], chest, (neck - chest).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.NECK], neck, (headCenter - neck).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.HEAD], headCenter, up, fwd)

            setFrameFromXAndZ(bindFrames[SkinnedBones.L_CLAVICLE], lClav, (lSh - lClav).normalized(), fwd)
            setFrameFromXAndZ(bindFrames[SkinnedBones.L_UPPER_ARM], lSh, (lEl - lSh).normalized(), fwd)
            setFrameFromXAndZ(bindFrames[SkinnedBones.L_FOREARM], lEl, (lWr - lEl).normalized(), fwd)
            setFrameFromXAndZ(bindFrames[SkinnedBones.L_HAND], lWr, (lWr - lEl).normalized(), fwd)

            setFrameFromXAndZ(bindFrames[SkinnedBones.R_CLAVICLE], rClav, (rClav - rSh).normalized(), fwd)
            setFrameFromXAndZ(bindFrames[SkinnedBones.R_UPPER_ARM], rSh, (rSh - rEl).normalized(), fwd)
            setFrameFromXAndZ(bindFrames[SkinnedBones.R_FOREARM], rEl, (rEl - rWr).normalized(), fwd)
            setFrameFromXAndZ(bindFrames[SkinnedBones.R_HAND], rWr, (rEl - rWr).normalized(), fwd)

            setFrameFromYAndZ(bindFrames[SkinnedBones.L_THIGH], lHip, (lHip - lKnee).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.L_SHIN], lKnee, (lKnee - lAnkle).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.L_FOOT], lAnkle, up, fwd)

            setFrameFromYAndZ(bindFrames[SkinnedBones.R_THIGH], rHip, (rHip - rKnee).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.R_SHIN], rKnee, (rKnee - rAnkle).normalized(), fwd)
            setFrameFromYAndZ(bindFrames[SkinnedBones.R_FOOT], rAnkle, up, fwd)

            setFrameFromYAndZ(bindFrames[SkinnedBones.HAIR_TAIL], hairAnchor, up, fwd)

            val invs = Array(SkinnedBones.BONE_COUNT) { b ->
                FloatArray(16).also { invertRigid4x4(it, bindFrames[b]) }
            }

            return RigJoints(
                heightScale = hs,
                shoulderHalfWidth = shW,
                hipHalfWidth = hipW,
                pelvis = pelvis,
                spine = spine,
                chest = chest,
                neck = neck,
                headCenter = headCenter,
                lClavicle = lClav,
                lShoulder = lSh,
                lElbow = lEl,
                lWrist = lWr,
                rClavicle = rClav,
                rShoulder = rSh,
                rElbow = rEl,
                rWrist = rWr,
                lHip = lHip,
                lKnee = lKnee,
                lAnkle = lAnkle,
                rHip = rHip,
                rKnee = rKnee,
                rAnkle = rAnkle,
                hairAnchor = hairAnchor,
                upperArmLen = (lEl - lSh).length(),
                forearmLen = (lWr - lEl).length(),
                thighLen = (lKnee - lHip).length(),
                shinLen = (lAnkle - lKnee).length(),
                bindInverse = invs
            )
        }
    }
}

/** Smooth per-character animation state (blinking, breathing, facial expression, eye gaze). */
internal class CharacterAnimState {
    private var blinkClock = 1.4f
    private var nextBlinkAt = 3.2f
    private var isBlinking = false
    private var blinkProgress = 0f

    var blinkWeight = 0f; private set
    var exprWeight = 0.6f; private set
    var breathVal = 0f; private set
    var gazeX = 0f; private set
    var gazeY = 0.05f; private set

    private var smoothExpr = 0.6f
    private var smoothGazeX = 0f
    private var smoothGazeY = 0.05f

    fun step(
        dtRaw: Float,
        timeSec: Float,
        targetExpr: Float,
        targetGazeX: Float,
        targetGazeY: Float,
        breathRate: Float = 1.65f
    ) {
        val dt = dtRaw.coerceIn(0.001f, 0.08f)
        breathVal = sin(timeSec * breathRate)

        blinkClock += dt
        if (!isBlinking && blinkClock >= nextBlinkAt) {
            isBlinking = true
            blinkProgress = 0f
            blinkClock = 0f
            nextBlinkAt = 2.6f + ((sin(timeSec * 3.7f) * 0.5f + 0.5f) * 2.1f)
        }
        if (isBlinking) {
            blinkProgress += dt / 0.19f
            if (blinkProgress >= 1f) {
                isBlinking = false
                blinkWeight = 0f
            } else {
                // Fast close, smooth open
                blinkWeight = sin(blinkProgress * PI.toFloat()).coerceIn(0f, 1f)
            }
        } else {
            blinkWeight = 0f
        }

        val alpha = (dt * 6.5f).coerceIn(0.05f, 0.35f)
        smoothExpr += (targetExpr - smoothExpr) * alpha
        smoothGazeX += (targetGazeX - smoothGazeX) * alpha
        smoothGazeY += (targetGazeY - smoothGazeY) * alpha
        exprWeight = smoothExpr
        gazeX = smoothGazeX
        gazeY = smoothGazeY
    }
}

internal class GlSkinnedMesh(data: SkinnedMeshData) {
    val vao: Int
    val vbo: Int
    val ibo: Int
    val indexCount: Int = data.indexCount

    init {
        val vaos = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, bufs, 0)
        vao = vaos[0]; vbo = bufs[0]; ibo = bufs[1]

        val vb: FloatBuffer = ByteBuffer.allocateDirect(data.vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(data.vertices); position(0)
            }
        val ib: IntBuffer = ByteBuffer.allocateDirect(data.indices.size * 4)
            .order(ByteOrder.nativeOrder()).asIntBuffer().apply {
                put(data.indices); position(0)
            }

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.indices.size * 4, ib, GLES30.GL_STATIC_DRAW)

        val stride = SkinnedBones.STRIDE_BYTES
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)   // pos
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)  // normal
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)  // uv
        GLES30.glEnableVertexAttribArray(3); GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, stride, 32)  // colorMat
        GLES30.glEnableVertexAttribArray(4); GLES30.glVertexAttribPointer(4, 2, GLES30.GL_FLOAT, false, stride, 48)  // boneIds
        GLES30.glEnableVertexAttribArray(5); GLES30.glVertexAttribPointer(5, 2, GLES30.GL_FLOAT, false, stride, 56)  // boneWeights
        GLES30.glEnableVertexAttribArray(6); GLES30.glVertexAttribPointer(6, 3, GLES30.GL_FLOAT, false, stride, 64)  // blinkDelta
        GLES30.glEnableVertexAttribArray(7); GLES30.glVertexAttribPointer(7, 3, GLES30.GL_FLOAT, false, stride, 76)  // exprDelta
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

/**
 * Computes orthonormal 4x4 bone skinning matrices (`WorldFrame * BindInverse`) for:
 * - Portrait bust (friendly 3/4 pose)
 * - Character Editor (relaxed standing athletic pose with breathing & swaying ponytail)
 * - Climbing & Lowering (2-bone IK limbs facing rock wall with smooth torso/head alignment)
 */
object SkinnedPoseSolver {

    private val tmpWorld = FloatArray(16)
    private val tmpResult = FloatArray(16)

    fun fillBindPose(rig: RigJoints, outBones: FloatArray, timeSec: Float = 0f, breathVal: Float = 0f) {
        val hs = rig.heightScale
        val sway = sin(timeSec * 1.4f) * 0.015f
        val fwd = Vec3(0f, 0f, 1f)
        val breathScale = 1f + breathVal * 0.016f

        setSkin(outBones, SkinnedBones.PELVIS, rig.pelvis, (rig.spine - rig.pelvis).normalized(), fwd, rig.bindInverse[SkinnedBones.PELVIS])
        setSkin(outBones, SkinnedBones.SPINE, rig.spine, (rig.chest - rig.spine).normalized(), fwd, rig.bindInverse[SkinnedBones.SPINE])
        setSkin(outBones, SkinnedBones.CHEST, rig.chest, (rig.neck - rig.chest).normalized(), fwd, rig.bindInverse[SkinnedBones.CHEST], breathScale, 1f, breathScale)
        setSkin(outBones, SkinnedBones.NECK, rig.neck, (rig.headCenter - rig.neck).normalized(), fwd, rig.bindInverse[SkinnedBones.NECK])

        val headLook = Vec3(sin(timeSec * 0.7f) * 0.04f, 1f, sin(timeSec * 0.9f) * 0.02f).normalized()
        setSkin(outBones, SkinnedBones.HEAD, rig.headCenter, headLook, fwd, rig.bindInverse[SkinnedBones.HEAD])

        // Slightly relaxed editor stance (arms gently lowered from A-pose, elbows slightly bent forward)
        val lSh = rig.lShoulder + Vec3(0f, breathVal * 0.005f * hs, 0f)
        val lEl = lSh + Vec3(0.085f * hs, -0.265f * hs, -0.022f * hs)
        val lWr = lEl + Vec3(0.032f * hs, -0.255f * hs, 0.088f * hs)

        val rSh = rig.rShoulder + Vec3(0f, breathVal * 0.005f * hs, 0f)
        val rEl = rSh + Vec3(-0.085f * hs, -0.265f * hs, -0.022f * hs)
        val rWr = rEl + Vec3(-0.032f * hs, -0.255f * hs, 0.088f * hs)

        setSkinX(outBones, SkinnedBones.L_CLAVICLE, rig.lClavicle, (lSh - rig.lClavicle).normalized(), fwd, rig.bindInverse[SkinnedBones.L_CLAVICLE])
        setSkinX(outBones, SkinnedBones.L_UPPER_ARM, lSh, (lEl - lSh).normalized(), fwd, rig.bindInverse[SkinnedBones.L_UPPER_ARM])
        setSkinX(outBones, SkinnedBones.L_FOREARM, lEl, (lWr - lEl).normalized(), fwd, rig.bindInverse[SkinnedBones.L_FOREARM])
        setSkinX(outBones, SkinnedBones.L_HAND, lWr, (lWr - lEl).normalized(), fwd, rig.bindInverse[SkinnedBones.L_HAND])

        setSkinX(outBones, SkinnedBones.R_CLAVICLE, rig.rClavicle, (rig.rClavicle - rSh).normalized(), fwd, rig.bindInverse[SkinnedBones.R_CLAVICLE])
        setSkinX(outBones, SkinnedBones.R_UPPER_ARM, rSh, (rSh - rEl).normalized(), fwd, rig.bindInverse[SkinnedBones.R_UPPER_ARM])
        setSkinX(outBones, SkinnedBones.R_FOREARM, rEl, (rEl - rWr).normalized(), fwd, rig.bindInverse[SkinnedBones.R_FOREARM])
        setSkinX(outBones, SkinnedBones.R_HAND, rWr, (rEl - rWr).normalized(), fwd, rig.bindInverse[SkinnedBones.R_HAND])

        // Natural hip stance
        val lHip = rig.lHip
        val lKnee = Vec3(lHip.x + 0.024f * hs, 0.485f * hs, 0.022f * hs)
        val lAnkle = Vec3(lHip.x + 0.028f * hs, 0.085f * hs, -0.010f * hs)
        val rHip = rig.rHip
        val rKnee = Vec3(rHip.x - 0.024f * hs, 0.485f * hs, 0.022f * hs)
        val rAnkle = Vec3(rHip.x - 0.028f * hs, 0.085f * hs, -0.010f * hs)

        setSkin(outBones, SkinnedBones.L_THIGH, lHip, (lHip - lKnee).normalized(), fwd, rig.bindInverse[SkinnedBones.L_THIGH])
        setSkin(outBones, SkinnedBones.L_SHIN, lKnee, (lKnee - lAnkle).normalized(), fwd, rig.bindInverse[SkinnedBones.L_SHIN])
        setSkin(outBones, SkinnedBones.L_FOOT, lAnkle, Vec3(0f, 1f, 0f), Vec3(0.08f, 0f, 1f).normalized(), rig.bindInverse[SkinnedBones.L_FOOT])

        setSkin(outBones, SkinnedBones.R_THIGH, rHip, (rHip - rKnee).normalized(), fwd, rig.bindInverse[SkinnedBones.R_THIGH])
        setSkin(outBones, SkinnedBones.R_SHIN, rKnee, (rKnee - rAnkle).normalized(), fwd, rig.bindInverse[SkinnedBones.R_SHIN])
        setSkin(outBones, SkinnedBones.R_FOOT, rAnkle, Vec3(0f, 1f, 0f), Vec3(-0.08f, 0f, 1f).normalized(), rig.bindInverse[SkinnedBones.R_FOOT])

        val hairUp = Vec3(sway, 1f, 0.06f).normalized()
        setSkin(outBones, SkinnedBones.HAIR_TAIL, rig.hairAnchor, hairUp, fwd, rig.bindInverse[SkinnedBones.HAIR_TAIL])
    }

    fun solveClimbingPose(
        rig: RigJoints,
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        pelvisWorld: Vec3,
        chestWorld: Vec3,
        loweringMood: LoweringMood,
        breathVal: Float,
        outBones: FloatArray
    ) {
        val hs = rig.heightScale
        val isLowering = snap.phase == ClimbPhase.LOWERING
        val wallFwd = Vec3(0f, 0f, -1f) // Facing rock face (-Z)
        val torsoUp = (chestWorld - pelvisWorld).let { if (it.length() > 1e-4f) it.normalized() else Vec3(0f, 1f, 0f) }
        val rightAxis = torsoUp.cross(wallFwd).let { if (it.length() > 1e-4f) it.normalized() else Vec3(1f, 0f, 0f) }
        val orthoFwd = rightAxis.cross(torsoUp).normalized()

        val spinePos = pelvisWorld + (chestWorld - pelvisWorld) * 0.46f
        val neckPos = chestWorld + torsoUp * (0.145f * hs) - orthoFwd * (0.006f * hs)
        val headUp = if (isLowering && loweringMood == LoweringMood.CELEBRATING) {
            (torsoUp + orthoFwd * 0.14f).normalized()
        } else {
            // Slight upward gaze toward next holds when climbing
            (torsoUp - orthoFwd * 0.18f).normalized()
        }
        val headPos = neckPos + torsoUp * (0.14f * hs) + orthoFwd * (0.012f * hs)
        val breathScale = 1f + breathVal * 0.018f

        setSkin(outBones, SkinnedBones.PELVIS, pelvisWorld, torsoUp, orthoFwd, rig.bindInverse[SkinnedBones.PELVIS])
        setSkin(outBones, SkinnedBones.SPINE, spinePos, torsoUp, orthoFwd, rig.bindInverse[SkinnedBones.SPINE])
        setSkin(outBones, SkinnedBones.CHEST, chestWorld, torsoUp, orthoFwd, rig.bindInverse[SkinnedBones.CHEST], breathScale, 1f, breathScale)
        setSkin(outBones, SkinnedBones.NECK, neckPos, headUp, orthoFwd, rig.bindInverse[SkinnedBones.NECK])
        setSkin(outBones, SkinnedBones.HEAD, headPos, headUp, orthoFwd, rig.bindInverse[SkinnedBones.HEAD])

        // Note: while facing -Z (wallFwd), character's LEFT is -rightAxis (wait: torsoUp(0,1,0) x wallFwd(0,0,-1) = (-1,0,0)!)
        // Check: In right-handed coords, +Y x (-Z) = -X! So `rightAxis` computed as `torsoUp.cross(wallFwd)` is (-1,0,0) = wall-left = character's LEFT!
        // Let's use explicit worldX = orthoFwd.cross(torsoUp):
        // With orthoFwd = (0,0,-1) and torsoUp = (0,1,0), `orthoFwd x torsoUp = (+1, 0, 0)` (wall RIGHT = character RIGHT!).
        // And `-worldX = (-1, 0, 0)` (wall LEFT = character LEFT!).
        val charRight = orthoFwd.cross(torsoUp).normalized() // +X when facing -Z
        val charLeft = charRight * -1f                       // -X when facing -Z

        val shY = 0.065f * hs
        val lClavWorld = chestWorld + charLeft * (0.06f * hs) + torsoUp * (0.08f * hs)
        val rClavWorld = chestWorld + charRight * (0.06f * hs) + torsoUp * (0.08f * hs)
        val lShWorld = chestWorld + charLeft * rig.shoulderHalfWidth + torsoUp * shY - orthoFwd * (0.01f * hs)
        val rShWorld = chestWorld + charRight * rig.shoulderHalfWidth + torsoUp * shY - orthoFwd * (0.01f * hs)

        val lHipWorld = pelvisWorld + charLeft * rig.hipHalfWidth - torsoUp * (0.025f * hs)
        val rHipWorld = pelvisWorld + charRight * rig.hipHalfWidth - torsoUp * (0.025f * hs)

        // 2-bone IK for Arms
        solveLimb(
            snap = snap, limbType = LimbType.LEFT_HAND, isLeft = true, isHand = true,
            anchor = lShWorld, lenA = rig.upperArmLen, lenB = rig.forearmLen,
            field = field, chestWorld = chestWorld, pelvisWorld = pelvisWorld, hs = hs,
            isLowering = isLowering, loweringMood = loweringMood, orthoFwd = orthoFwd, charSideDir = charLeft
        ) { joint, tip ->
            setSkinX(outBones, SkinnedBones.L_CLAVICLE, lClavWorld, (lShWorld - lClavWorld).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.L_CLAVICLE])
            setSkinX(outBones, SkinnedBones.L_UPPER_ARM, lShWorld, (joint - lShWorld).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.L_UPPER_ARM])
            setSkinX(outBones, SkinnedBones.L_FOREARM, joint, (tip - joint).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.L_FOREARM])
            setSkinX(outBones, SkinnedBones.L_HAND, tip, (tip - joint).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.L_HAND])
        }

        solveLimb(
            snap = snap, limbType = LimbType.RIGHT_HAND, isLeft = false, isHand = true,
            anchor = rShWorld, lenA = rig.upperArmLen, lenB = rig.forearmLen,
            field = field, chestWorld = chestWorld, pelvisWorld = pelvisWorld, hs = hs,
            isLowering = isLowering, loweringMood = loweringMood, orthoFwd = orthoFwd, charSideDir = charRight
        ) { joint, tip ->
            setSkinX(outBones, SkinnedBones.R_CLAVICLE, rClavWorld, (rClavWorld - rShWorld).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.R_CLAVICLE])
            setSkinX(outBones, SkinnedBones.R_UPPER_ARM, rShWorld, (rShWorld - joint).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.R_UPPER_ARM])
            setSkinX(outBones, SkinnedBones.R_FOREARM, joint, (joint - tip).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.R_FOREARM])
            setSkinX(outBones, SkinnedBones.R_HAND, tip, (joint - tip).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.R_HAND])
        }

        // 2-bone IK for Legs
        solveLimb(
            snap = snap, limbType = LimbType.LEFT_FOOT, isLeft = true, isHand = false,
            anchor = lHipWorld, lenA = rig.thighLen, lenB = rig.shinLen,
            field = field, chestWorld = chestWorld, pelvisWorld = pelvisWorld, hs = hs,
            isLowering = isLowering, loweringMood = loweringMood, orthoFwd = orthoFwd, charSideDir = charLeft
        ) { joint, tip ->
            setSkin(outBones, SkinnedBones.L_THIGH, lHipWorld, (lHipWorld - joint).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.L_THIGH])
            setSkin(outBones, SkinnedBones.L_SHIN, joint, (joint - tip).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.L_SHIN])
            setSkin(outBones, SkinnedBones.L_FOOT, tip, torsoUp, (orthoFwd * 0.92f + charLeft * 0.36f).normalized(), rig.bindInverse[SkinnedBones.L_FOOT])
        }

        solveLimb(
            snap = snap, limbType = LimbType.RIGHT_FOOT, isLeft = false, isHand = false,
            anchor = rHipWorld, lenA = rig.thighLen, lenB = rig.shinLen,
            field = field, chestWorld = chestWorld, pelvisWorld = pelvisWorld, hs = hs,
            isLowering = isLowering, loweringMood = loweringMood, orthoFwd = orthoFwd, charSideDir = charRight
        ) { joint, tip ->
            setSkin(outBones, SkinnedBones.R_THIGH, rHipWorld, (rHipWorld - joint).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.R_THIGH])
            setSkin(outBones, SkinnedBones.R_SHIN, joint, (joint - tip).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.R_SHIN])
            setSkin(outBones, SkinnedBones.R_FOOT, tip, torsoUp, (orthoFwd * 0.92f + charRight * 0.36f).normalized(), rig.bindInverse[SkinnedBones.R_FOOT])
        }

        val swayX = sin(snap.elapsedMs * 0.0026f) * 0.08f
        val hairBase = headPos - orthoFwd * (0.11f * hs) + torsoUp * (0.03f * hs)
        setSkin(outBones, SkinnedBones.HAIR_TAIL, hairBase, (torsoUp + Vec3(swayX, 0f, 0.14f)).normalized(), orthoFwd, rig.bindInverse[SkinnedBones.HAIR_TAIL])
    }

    private inline fun solveLimb(
        snap: PhysicsSnapshot,
        limbType: LimbType,
        isLeft: Boolean,
        isHand: Boolean,
        anchor: Vec3,
        lenA: Float,
        lenB: Float,
        field: RockSurfaceField,
        chestWorld: Vec3,
        pelvisWorld: Vec3,
        hs: Float,
        isLowering: Boolean,
        loweringMood: LoweringMood,
        orthoFwd: Vec3,
        charSideDir: Vec3,
        apply: (joint: Vec3, tip: Vec3) -> Unit
    ) {
        val ls = snap.limbs[limbType]
        val sideSign = if (isLeft) -1f else 1f
        val rawTip = when {
            isLowering && isHand && loweringMood == LoweringMood.CELEBRATING ->
                chestWorld + Vec3(sideSign * 0.34f * hs, 0.48f * hs + sin(snap.elapsedMs * 0.008f + sideSign) * 0.06f, 0.08f)
            isLowering && isHand && loweringMood == LoweringMood.EXHAUSTED_LIMP ->
                pelvisWorld + Vec3(sideSign * 0.24f * hs, -0.18f * hs, 0.12f)
            isLowering && !isHand && loweringMood == LoweringMood.EXHAUSTED_LIMP ->
                pelvisWorld + Vec3(sideSign * 0.15f * hs, -0.78f * hs, 0.14f)
            ls != null -> Vec3(
                ls.position.x,
                ls.position.y,
                field.surfaceZ(ls.position.x, ls.position.y) + if (isHand) 0.11f else 0.12f
            )
            else -> anchor + Vec3(0f, -0.5f, 0f)
        }

        val dVec = rawTip - anchor
        val rawD = dVec.length().coerceAtLeast(1e-4f)
        val dist = rawD.coerceIn(0.16f, (lenA + lenB) * 0.985f)
        val dir = dVec * (1f / rawD)
        val tipClamped = anchor + dir * dist

        // Pole vector: elbows flare outward & slightly away from wall (+Z), knees flare outward & slightly toward wall
        val pole = if (isHand) {
            (charSideDir * 0.72f + Vec3(0f, -0.34f, 0.56f)).normalized()
        } else {
            (charSideDir * 0.78f + Vec3(0f, 0.26f, 0.42f)).normalized()
        }
        var bend = pole - dir * pole.dot(dir)
        bend = if (bend.length() < 1e-4f) (charSideDir + Vec3(0f, 0f, 0.4f)).normalized() else bend.normalized()
        val along = (lenA * lenA - lenB * lenB + dist * dist) / (2f * dist)
        val h = sqrt((lenA * lenA - along * along).coerceAtLeast(0f))
        val rawJoint = anchor + dir * along + bend * h
        val minJointZ = field.surfaceZ(rawJoint.x, rawJoint.y) + 0.14f
        val joint = if (rawJoint.z < minJointZ) Vec3(rawJoint.x, rawJoint.y, minJointZ) else rawJoint
        apply(joint, tipClamped)
    }

    private fun setSkin(
        out: FloatArray, boneIdx: Int, origin: Vec3, yAxis: Vec3, zHint: Vec3, bindInv: FloatArray,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f
    ) {
        setFrameFromYAndZ(tmpWorld, origin, yAxis, zHint, sx, sy, sz)
        mulMat4(tmpResult, tmpWorld, bindInv)
        System.arraycopy(tmpResult, 0, out, boneIdx * 16, 16)
    }

    private fun setSkinX(
        out: FloatArray, boneIdx: Int, origin: Vec3, xAxis: Vec3, zHint: Vec3, bindInv: FloatArray
    ) {
        setFrameFromXAndZ(tmpWorld, origin, xAxis, zHint)
        mulMat4(tmpResult, tmpWorld, bindInv)
        System.arraycopy(tmpResult, 0, out, boneIdx * 16, 16)
    }
}

private fun invertRigid4x4(out: FloatArray, m: FloatArray) {
    // Transpose 3x3 rotation (column-major)
    out[0] = m[0]; out[1] = m[4]; out[2] = m[8];  out[3] = 0f
    out[4] = m[1]; out[5] = m[5]; out[6] = m[9];  out[7] = 0f
    out[8] = m[2]; out[9] = m[6]; out[10] = m[10]; out[11] = 0f
    val tx = m[12]; val ty = m[13]; val tz = m[14]
    out[12] = -(out[0] * tx + out[4] * ty + out[8] * tz)
    out[13] = -(out[1] * tx + out[5] * ty + out[9] * tz)
    out[14] = -(out[2] * tx + out[6] * ty + out[10] * tz)
    out[15] = 1f
}

private fun mulMat4(out: FloatArray, a: FloatArray, b: FloatArray) {
    for (c in 0 until 4) {
        val c4 = c * 4
        val b0 = b[c4]; val b1 = b[c4 + 1]; val b2 = b[c4 + 2]; val b3 = b[c4 + 3]
        out[c4]     = a[0] * b0 + a[4] * b1 + a[8]  * b2 + a[12] * b3
        out[c4 + 1] = a[1] * b0 + a[5] * b1 + a[9]  * b2 + a[13] * b3
        out[c4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3
        out[c4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3
    }
}

private fun setFrameFromYAndZ(
    m: FloatArray, origin: Vec3, yDir: Vec3, zHint: Vec3,
    sx: Float = 1f, sy: Float = 1f, sz: Float = 1f
) {
    val y = yDir.normalized()
    var x = y.cross(zHint)
    if (x.length() < 1e-4f) x = y.cross(Vec3(1f, 0f, 0f))
    x = x.normalized()
    val z = x.cross(y).normalized()
    m[0] = x.x * sx; m[1] = x.y * sx; m[2] = x.z * sx; m[3] = 0f
    m[4] = y.x * sy; m[5] = y.y * sy; m[6] = y.z * sy; m[7] = 0f
    m[8] = z.x * sz; m[9] = z.y * sz; m[10] = z.z * sz; m[11] = 0f
    m[12] = origin.x; m[13] = origin.y; m[14] = origin.z; m[15] = 1f
}

private fun setFrameFromXAndZ(m: FloatArray, origin: Vec3, xDir: Vec3, zHint: Vec3) {
    val x = xDir.normalized()
    var y = zHint.cross(x)
    if (y.length() < 1e-4f) y = Vec3(0f, 1f, 0f).cross(x)
    y = y.normalized()
    val z = x.cross(y).normalized()
    m[0] = x.x; m[1] = x.y; m[2] = x.z; m[3] = 0f
    m[4] = y.x; m[5] = y.y; m[6] = y.z; m[7] = 0f
    m[8] = z.x; m[9] = z.y; m[10] = z.z; m[11] = 0f
    m[12] = origin.x; m[13] = origin.y; m[14] = origin.z; m[15] = 1f
}
