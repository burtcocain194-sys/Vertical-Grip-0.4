package com.example.engine3d

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.R
import com.example.model.CharacterVisualProfile
import com.example.model.ClimbPhase
import com.example.model.ClimbingRoute
import com.example.model.CragClimateResolver
import com.example.model.GraphicsQuality
import com.example.model.LimbType
import com.example.model.LoweringMood
import com.example.model.ParticleKind
import com.example.model.PhysicsSnapshot
import com.example.model.QuickdrawBolt
import com.example.model.SeasonalEnvironmentProfile
import com.example.model.Vec2
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.ShortBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class CameraViewMode(val label: String) {
    FRONT("Frontal"),
    PROFILE("Profil 3D"),
    LOW_ANGLE("Blick hoch")
}

data class RenderOverlayState(
    val snapshot: PhysicsSnapshot,
    val cragId: String = "pfalz",
    val currentMonth: Int = 5,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val showHeatmap: Boolean = false,
    val brushActive: Boolean = false,
    val brushWorldPos: Vec3? = null,
    val brushRadius: Float = 0.55f,
    val brushMode: BrushMode = BrushMode.GRIP_PLUS,
    val cameraMode: CameraViewMode = CameraViewMode.FRONT,
    val pitchStop: CameraPitchStop = CameraPitchStop.FRONT,
    val yawStop: CameraYawStop = CameraYawStop.CENTER,
    val orbitYawDeg: Float = 0f,
    val orbitPitchDeg: Float = 0f,
    val cameraHeightOffset: Float = 0f,
    val characterVisual: CharacterVisualProfile? = null,
    val cragBrowseMode: Boolean = false,
    val previewRoutes: List<ClimbingRoute> = emptyList(),
    val selectedPreviewRouteId: String? = null,
    val editorMode: Boolean = false,
    val editorYawDeg: Float = 0f,
    val editorPitchDeg: Float = 6f,
    val editorZoom: Float = 2.6f,
    val loweringMood: LoweringMood = LoweringMood.CALM_ROUTINE
)

internal class GlMesh(data: MeshData) {
    val vao: Int
    val vbo: Int
    val ibo: Int
    val indexCount: Int = data.indexCount
    val useIntIndices: Boolean = data.intIndices != null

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

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        val intArr = data.intIndices
        if (intArr != null) {
            val ib: IntBuffer = ByteBuffer.allocateDirect(intArr.size * 4)
                .order(ByteOrder.nativeOrder()).asIntBuffer().apply {
                    put(intArr); position(0)
                }
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, intArr.size * 4, ib, GLES30.GL_STATIC_DRAW)
        } else {
            val ib: ShortBuffer = ByteBuffer.allocateDirect(data.indices.size * 2)
                .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                    put(data.indices); position(0)
                }
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.indices.size * 2, ib, GLES30.GL_STATIC_DRAW)
        }

        val stride = MeshBuilders.STRIDE_BYTES
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        val type = if (useIntIndices) GLES30.GL_UNSIGNED_INT else GLES30.GL_UNSIGNED_SHORT
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, type, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

internal class DynamicGlMesh {
    private var vao = 0
    private var vbo = 0
    private var ibo = 0
    private var vb: FloatBuffer? = null
    private var ib: ShortBuffer? = null
    private var vboCap = 0
    private var iboCap = 0

    fun init() {
        if (vao != 0) return
        val vaos = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, bufs, 0)
        vao = vaos[0]; vbo = bufs[0]; ibo = bufs[1]
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        val stride = MeshBuilders.STRIDE_BYTES
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glBindVertexArray(0)
    }

    fun uploadAndDraw(data: MeshData) {
        if (vao == 0 || data.indexCount <= 0) return
        val vBytes = data.vertices.size * 4
        val iBytes = data.indices.size * 2
        var curVb = vb
        if (curVb == null || curVb.capacity() < data.vertices.size) {
            curVb = ByteBuffer.allocateDirect((vBytes * 3) / 2).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vb = curVb
        }
        curVb.clear(); curVb.put(data.vertices); curVb.position(0)

        var curIb = ib
        if (curIb == null || curIb.capacity() < data.indices.size) {
            curIb = ByteBuffer.allocateDirect((iBytes * 3) / 2).order(ByteOrder.nativeOrder()).asShortBuffer()
            ib = curIb
        }
        curIb.clear(); curIb.put(data.indices); curIb.position(0)

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        if (vBytes <= vboCap) GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, vBytes, curVb)
        else {
            val alloc = (vBytes * 3) / 2
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, alloc, null, GLES30.GL_DYNAMIC_DRAW)
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, vBytes, curVb)
            vboCap = alloc
        }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        if (iBytes <= iboCap) GLES30.glBufferSubData(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0, iBytes, curIb)
        else {
            val alloc = (iBytes * 3) / 2
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, alloc, null, GLES30.GL_DYNAMIC_DRAW)
            GLES30.glBufferSubData(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0, iBytes, curIb)
            iboCap = alloc
        }
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, data.indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        GLES30.glBindVertexArray(0)
    }
}

private class RockUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
    val uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")
    val uAmbLow = GLES30.glGetUniformLocation(prog, "uAmbLow")
    val uAmbHigh = GLES30.glGetUniformLocation(prog, "uAmbHigh")
    val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
    val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
    val uSnowCover = GLES30.glGetUniformLocation(prog, "uSnowCover")
    val uEnableRimSss = GLES30.glGetUniformLocation(prog, "uEnableRimSss")
    val uClimberTorso = GLES30.glGetUniformLocation(prog, "uClimberTorso")
    val uClimberLH = GLES30.glGetUniformLocation(prog, "uClimberLH")
    val uClimberRH = GLES30.glGetUniformLocation(prog, "uClimberRH")
    val uHeatmapAlpha = GLES30.glGetUniformLocation(prog, "uHeatmapAlpha")
    val uBrushActive = GLES30.glGetUniformLocation(prog, "uBrushActive")
    val uBrushPos = GLES30.glGetUniformLocation(prog, "uBrushPos")
    val uBrushRadius = GLES30.glGetUniformLocation(prog, "uBrushRadius")
    val uBrushColor = GLES30.glGetUniformLocation(prog, "uBrushColor")
    val uAimActive = GLES30.glGetUniformLocation(prog, "uAimActive")
    val uAimPos = GLES30.glGetUniformLocation(prog, "uAimPos")
    val uAimGrip = GLES30.glGetUniformLocation(prog, "uAimGrip")
    val uRockTex = GLES30.glGetUniformLocation(prog, "uRockTex")
    val uRockMixTex = GLES30.glGetUniformLocation(prog, "uRockMixTex")
    val uGripTex = GLES30.glGetUniformLocation(prog, "uGripTex")
    val uTexTileScale = GLES30.glGetUniformLocation(prog, "uTexTileScale")
    val uWetBaseHeight = GLES30.glGetUniformLocation(prog, "uWetBaseHeight")
    val uWetness = GLES30.glGetUniformLocation(prog, "uWetness")
    val uBumpStrength = GLES30.glGetUniformLocation(prog, "uBumpStrength")
    val uRockTint = GLES30.glGetUniformLocation(prog, "uRockTint")
}

private class SkyUniforms(prog: Int) {
    val uSkyTop = GLES30.glGetUniformLocation(prog, "uSkyTop")
    val uSkyHorizon = GLES30.glGetUniformLocation(prog, "uSkyHorizon")
    val uSunScreenPos = GLES30.glGetUniformLocation(prog, "uSunScreenPos")
    val uCloudCoverage = GLES30.glGetUniformLocation(prog, "uCloudCoverage")
}

private class WaterUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uTime = GLES30.glGetUniformLocation(prog, "uTime")
    val uWaveAmp = GLES30.glGetUniformLocation(prog, "uWaveAmp")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
    val uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")
    val uSkyTop = GLES30.glGetUniformLocation(prog, "uSkyTop")
    val uSkyHorizon = GLES30.glGetUniformLocation(prog, "uSkyHorizon")
    val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
    val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
    val uDeepColor = GLES30.glGetUniformLocation(prog, "uDeepColor")
    val uShallowColor = GLES30.glGetUniformLocation(prog, "uShallowColor")
    val uFlowSpeed = GLES30.glGetUniformLocation(prog, "uFlowSpeed")
    val uShoreZ = GLES30.glGetUniformLocation(prog, "uShoreZ")
    val uHasArchShadow = GLES30.glGetUniformLocation(prog, "uHasArchShadow")
    val uArchCenterX = GLES30.glGetUniformLocation(prog, "uArchCenterX")
}

private class SpriteUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uTime = GLES30.glGetUniformLocation(prog, "uTime")
    val uWindAmt = GLES30.glGetUniformLocation(prog, "uWindAmt")
    val uSpriteTex = GLES30.glGetUniformLocation(prog, "uSpriteTex")
    val uTint = GLES30.glGetUniformLocation(prog, "uTint")
    val uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")
    val uAmbLow = GLES30.glGetUniformLocation(prog, "uAmbLow")
    val uAmbHigh = GLES30.glGetUniformLocation(prog, "uAmbHigh")
    val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
    val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uAlphaCutoff = GLES30.glGetUniformLocation(prog, "uAlphaCutoff")
}

internal class SolidUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uColor = GLES30.glGetUniformLocation(prog, "uColor")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
    val uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")
    val uAmbLow = GLES30.glGetUniformLocation(prog, "uAmbLow")
    val uAmbHigh = GLES30.glGetUniformLocation(prog, "uAmbHigh")
    val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
    val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
    val uRoughness = GLES30.glGetUniformLocation(prog, "uRoughness")
    val uAlpha = GLES30.glGetUniformLocation(prog, "uAlpha")
    val uTex = GLES30.glGetUniformLocation(prog, "uTex")
    val uUseTex = GLES30.glGetUniformLocation(prog, "uUseTex")
    val uTexScale = GLES30.glGetUniformLocation(prog, "uTexScale")
    val uTexStrength = GLES30.glGetUniformLocation(prog, "uTexStrength")
    val uMaterialMode = GLES30.glGetUniformLocation(prog, "uMaterialMode")
    val uFoldPhase = GLES30.glGetUniformLocation(prog, "uFoldPhase")
    val uEnableRimSss = GLES30.glGetUniformLocation(prog, "uEnableRimSss")

    private var lastUseTex = -1f
    private var lastTexId = -1
    private var lastScale = -1f
    private var lastStrength = -1f
    private var lastMatMode = -1f

    fun invalidateCache() {
        lastUseTex = -1f; lastTexId = -1; lastScale = -1f; lastStrength = -1f; lastMatMode = -1f
    }

    fun setMaterialMode(mode: Float) {
        if (lastMatMode == mode) return
        GLES30.glUniform1f(uMaterialMode, mode)
        lastMatMode = mode
    }

    fun bindNoTex() {
        if (lastUseTex == 0f) return
        GLES30.glUniform1f(uUseTex, 0f)
        lastUseTex = 0f
    }

    fun bindWorldTex(texId: Int, scale: Float, strength: Float) {
        if (texId == 0) { bindNoTex(); return }
        if (lastUseTex == 1f && lastTexId == texId && lastScale == scale && lastStrength == strength) return
        if (lastTexId != texId) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glUniform1i(uTex, 0)
            lastTexId = texId
        }
        if (lastUseTex != 1f) { GLES30.glUniform1f(uUseTex, 1f); lastUseTex = 1f }
        if (lastScale != scale) { GLES30.glUniform1f(uTexScale, scale); lastScale = scale }
        if (lastStrength != strength) { GLES30.glUniform1f(uTexStrength, strength); lastStrength = strength }
    }

    fun bindUvTex(texId: Int, scale: Float, strength: Float) {
        if (texId == 0) { bindNoTex(); return }
        if (lastUseTex == 2f && lastTexId == texId && lastScale == scale && lastStrength == strength) return
        if (lastTexId != texId) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glUniform1i(uTex, 0)
            lastTexId = texId
        }
        if (lastUseTex != 2f) { GLES30.glUniform1f(uUseTex, 2f); lastUseTex = 2f }
        if (lastScale != scale) { GLES30.glUniform1f(uTexScale, scale); lastScale = scale }
        if (lastStrength != strength) { GLES30.glUniform1f(uTexStrength, strength); lastStrength = strength }
    }
}

class ClimbingGLRenderer(
    private val context: Context,
    initialField: RockSurfaceField
) : GLSurfaceView.Renderer {

    @Volatile
    private var surfaceField: RockSurfaceField = initialField
    private val pendingField = AtomicReference<RockSurfaceField?>(null)
    private val overlayRef = AtomicReference<RenderOverlayState?>(null)

    private var physicsCallback: ((Float) -> PhysicsSnapshot)? = null
    private var lastFrameNanos = 0L

    private var rockProgram = 0
    private var solidProgram = 0
    private var skyProgram = 0
    private var waterProgram = 0
    private var spriteProgram = 0
    private var charSkinnedProgram = 0
    private var skyVao = 0

    private var rockU: RockUniforms? = null
    private var solidU: SolidUniforms? = null
    private var skyU: SkyUniforms? = null
    private var waterU: WaterUniforms? = null
    private var spriteU: SpriteUniforms? = null
    private var charSkinnedU: SkinnedCharUniforms? = null

    private val rockPhotoTexIds = mutableMapOf<Int, Int>()
    private var texClothingId = 0
    private var texSkinId = 0
    private var texGroundId = 0
    private var texPlantsId = 0
    private var texBeachGravelId = 0
    private var spriteBundle = EnvironmentRenderer.SpriteTexBundle()
    private var gripTexId = 0
    private var gripBuffer: ByteBuffer? = null
    private val textures = ProceduralTextureSet()
    private val stylizedChar = StylizedCharacterRenderer()

    private var cliffMesh: GlMesh? = null
    private var lastQualityBuilt: GraphicsQuality = GraphicsQuality.HIGH
    private var sphereMesh: GlMesh? = null
    private var puffMesh: GlMesh? = null
    private var cylinderMesh: GlMesh? = null
    private var boxMesh: GlMesh? = null
    private var coneMesh: GlMesh? = null
    private var mountainMesh: GlMesh? = null
    private var waterPlaneMesh: GlMesh? = null
    private var spriteQuadMesh: GlMesh? = null
    private var palmFrondMesh: GlMesh? = null
    private var pontDArcMesh: GlMesh? = null
    private var erodedSpireMeshA: GlMesh? = null
    private var erodedSpireMeshB: GlMesh? = null
    private var erodedSpireMeshC: GlMesh? = null
    private var upperBinerFrameMesh: GlMesh? = null
    private var upperBinerGateMesh: GlMesh? = null
    private var lowerBinerFrameMesh: GlMesh? = null
    private var lowerBinerGateMesh: GlMesh? = null
    private var boltHangerEyeMesh: GlMesh? = null
    private var dogboneSlingMesh: GlMesh? = null
    private var hexNutMesh: GlMesh? = null
    private var sauschwanzMesh: GlMesh? = null
    private var backupRingMesh: GlMesh? = null

    private val quickdrawEnvCache = HashMap<Long, Triple<Float, Float, Float>>()
    private val anchorEnvCache = HashMap<Long, Float>()
    private val mainRopeMesh = DynamicGlMesh()
    private val routeRibbonMesh = DynamicGlMesh()

    private var cachedClippedRouteId: String = ""
    private var cachedClippedIds: Set<String> = emptySet()
    private var cachedClippedBolts: List<QuickdrawBolt> = emptyList()

    private var viewportW = 1
    private var viewportH = 1
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tmpNearIn = FloatArray(4)
    private val tmpFarIn = FloatArray(4)
    private val tmpNearOut = FloatArray(4)
    private val tmpFarOut = FloatArray(4)

    private var curCamPos = Vec3(3.5f, 2.5f, 7.6f)
    private var curTarget = Vec3(3.5f, 2.5f, 0.0f)
    private var lastCamPos = curCamPos
    private var heatmapBlend = 0f
    private var lastFrameDt = 0.016f
    private val matrixLock = Any()
    private val smoothLimbRelTip = mutableMapOf<LimbType, Vec3>()
    private val smoothLimbTip = mutableMapOf<LimbType, Vec3>()
    private var smoothPelvisZ: Float? = null
    private var smoothChestZ: Float? = null
    private var lastSmoothRouteId: String? = null

    fun setPhysicsStepper(stepper: (Float) -> PhysicsSnapshot) {
        physicsCallback = stepper
    }

    fun setSurfaceField(field: RockSurfaceField) {
        pendingField.set(field)
    }

    fun updateState(state: RenderOverlayState) {
        overlayRef.set(state)
    }

    fun raycastRock(viewX: Float, viewY: Float): Vec3? {
        val w = viewportW.toFloat().coerceAtLeast(1f)
        val h = viewportH.toFloat().coerceAtLeast(1f)
        val ndcX = (2f * viewX) / w - 1f
        val ndcY = 1f - (2f * viewY) / h
        tmpNearIn[0] = ndcX; tmpNearIn[1] = ndcY; tmpNearIn[2] = -1f; tmpNearIn[3] = 1f
        tmpFarIn[0] = ndcX; tmpFarIn[1] = ndcY; tmpFarIn[2] = 1f; tmpFarIn[3] = 1f
        synchronized(matrixLock) {
            Matrix.multiplyMV(tmpNearOut, 0, invVpMatrix, 0, tmpNearIn, 0)
            Matrix.multiplyMV(tmpFarOut, 0, invVpMatrix, 0, tmpFarIn, 0)
        }
        if (abs(tmpNearOut[3]) < 1e-6f || abs(tmpFarOut[3]) < 1e-6f) return null
        val origin = Vec3(tmpNearOut[0] / tmpNearOut[3], tmpNearOut[1] / tmpNearOut[3], tmpNearOut[2] / tmpNearOut[3])
        val far = Vec3(tmpFarOut[0] / tmpFarOut[3], tmpFarOut[1] / tmpFarOut[3], tmpFarOut[2] / tmpFarOut[3])
        return surfaceField.raycast(origin, (far - origin).normalized())
    }

    fun raycastWallPlane(viewX: Float, viewY: Float, planeZ: Float = 0.04f): Vec3? {
        val w = viewportW.toFloat().coerceAtLeast(1f)
        val h = viewportH.toFloat().coerceAtLeast(1f)
        val ndcX = (2f * viewX) / w - 1f
        val ndcY = 1f - (2f * viewY) / h
        tmpNearIn[0] = ndcX; tmpNearIn[1] = ndcY; tmpNearIn[2] = -1f; tmpNearIn[3] = 1f
        tmpFarIn[0] = ndcX; tmpFarIn[1] = ndcY; tmpFarIn[2] = 1f; tmpFarIn[3] = 1f
        synchronized(matrixLock) {
            Matrix.multiplyMV(tmpNearOut, 0, invVpMatrix, 0, tmpNearIn, 0)
            Matrix.multiplyMV(tmpFarOut, 0, invVpMatrix, 0, tmpFarIn, 0)
        }
        if (abs(tmpNearOut[3]) < 1e-6f || abs(tmpFarOut[3]) < 1e-6f) return null
        val origin = Vec3(tmpNearOut[0] / tmpNearOut[3], tmpNearOut[1] / tmpNearOut[3], tmpNearOut[2] / tmpNearOut[3])
        val far = Vec3(tmpFarOut[0] / tmpFarOut[3], tmpFarOut[1] / tmpFarOut[3], tmpFarOut[2] / tmpFarOut[3])
        val dir = (far - origin).normalized()
        if (abs(dir.z) < 1e-4f) return null
        val t = (planeZ - origin.z) / dir.z
        return if (t > 0f) origin + dir * t else null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        rockProgram = ClimbingShaders.linkProgram(ClimbingShaders.ROCK_VERTEX, ClimbingShaders.ROCK_FRAGMENT)
        solidProgram = ClimbingShaders.linkProgram(ClimbingShaders.SOLID_VERTEX, ClimbingShaders.SOLID_FRAGMENT)
        skyProgram = ClimbingShaders.linkProgram(ClimbingShaders.SKY_VERTEX, ClimbingShaders.SKY_FRAGMENT)
        waterProgram = ClimbingShaders.linkProgram(ClimbingShaders.WATER_VERTEX, ClimbingShaders.WATER_FRAGMENT)
        spriteProgram = ClimbingShaders.linkProgram(ClimbingShaders.SPRITE_VERTEX, ClimbingShaders.SPRITE_FRAGMENT)
        charSkinnedProgram = ClimbingShaders.linkProgram(ClimbingShaders.CHAR_SKINNED_VERTEX, ClimbingShaders.CHAR_SKINNED_FRAGMENT)

        rockU = RockUniforms(rockProgram)
        solidU = SolidUniforms(solidProgram)
        skyU = SkyUniforms(skyProgram)
        waterU = WaterUniforms(waterProgram)
        spriteU = SpriteUniforms(spriteProgram)
        charSkinnedU = SkinnedCharUniforms(charSkinnedProgram)

        val skyVaos = IntArray(1)
        GLES30.glGenVertexArrays(1, skyVaos, 0)
        skyVao = skyVaos[0]

        sphereMesh = GlMesh(MeshBuilders.buildSphere(12, 16))
        puffMesh = GlMesh(MeshBuilders.buildSphere(6, 8))
        cylinderMesh = GlMesh(MeshBuilders.buildCylinder(14))
        boxMesh = GlMesh(MeshBuilders.buildBox())
        coneMesh = GlMesh(MeshBuilders.buildCone(12))
        mountainMesh = GlMesh(MeshBuilders.buildMountainBackdrop())
        waterPlaneMesh = GlMesh(MeshBuilders.buildWaterPlane(44, 36))
        spriteQuadMesh = GlMesh(MeshBuilders.buildSpriteQuad())
        palmFrondMesh = GlMesh(MeshBuilders.buildArchedPalmFrond(8, 1.85f, 0.85f))
        pontDArcMesh = GlMesh(MeshBuilders.buildPontDArcArch(30, 12))
        erodedSpireMeshA = GlMesh(MeshBuilders.buildErodedSpire(0))
        erodedSpireMeshB = GlMesh(MeshBuilders.buildErodedSpire(1))
        erodedSpireMeshC = GlMesh(MeshBuilders.buildErodedSpire(2))
        upperBinerFrameMesh = GlMesh(QuickdrawMeshBuilders.buildCarabinerFrame(false))
        upperBinerGateMesh = GlMesh(QuickdrawMeshBuilders.buildCarabinerGate(false))
        lowerBinerFrameMesh = GlMesh(QuickdrawMeshBuilders.buildCarabinerFrame(true))
        lowerBinerGateMesh = GlMesh(QuickdrawMeshBuilders.buildCarabinerGate(true))
        boltHangerEyeMesh = GlMesh(QuickdrawMeshBuilders.buildBoltHangerEye())
        dogboneSlingMesh = GlMesh(QuickdrawMeshBuilders.buildDogboneSling())
        hexNutMesh = GlMesh(QuickdrawMeshBuilders.buildHexNut())
        sauschwanzMesh = GlMesh(QuickdrawMeshBuilders.buildSauschwanzHook())
        backupRingMesh = GlMesh(QuickdrawMeshBuilders.buildBackupAnchorRing())

        rockPhotoTexIds.clear()
        texClothingId = loadTexture(R.drawable.tex_fabric_weave)
        texSkinId = loadTexture(R.drawable.tex_skin_photo)
        texGroundId = loadTexture(R.drawable.tex_ground_photo)
        texPlantsId = loadTexture(R.drawable.tex_plants_photo)
        texBeachGravelId = loadTexture(R.drawable.tex_beach_gravel)
        spriteBundle = EnvironmentRenderer.SpriteTexBundle(
            palmCrown = loadCutoutSpriteTexture(R.drawable.sprite_palm_crown),
            pineBough = loadCutoutSpriteTexture(R.drawable.sprite_pine_bough),
            broadleafCanopy = loadCutoutSpriteTexture(R.drawable.sprite_broadleaf_canopy),
            fernShrub = loadCutoutSpriteTexture(R.drawable.sprite_fern_shrub),
            wildlifeIbex = loadCutoutSpriteTexture(R.drawable.sprite_wildlife_ibex),
            wildlifeBears = loadCutoutSpriteTexture(R.drawable.sprite_wildlife_bears)
        )
        textures.init()
        mainRopeMesh.init()
        routeRibbonMesh.init()
        initGripTexture(surfaceField)
        val q = overlayRef.get()?.graphicsQuality ?: GraphicsQuality.HIGH
        lastQualityBuilt = q
        cliffMesh = GlMesh(MeshBuilders.buildCliffMesh(surfaceField, cols = q.cliffCols, rows = q.cliffRows))
        lastFrameNanos = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.25f, 90f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.100f)
        lastFrameNanos = now
        lastFrameDt = dt

        val state = overlayRef.get() ?: return
        val quality = state.graphicsQuality
        val profile = CragClimateResolver.resolve(state.cragId, state.currentMonth)

        pendingField.getAndSet(null)?.let { newField ->
            surfaceField = newField
            cliffMesh?.release()
            cliffMesh = GlMesh(MeshBuilders.buildCliffMesh(newField, cols = quality.cliffCols, rows = quality.cliffRows))
            lastQualityBuilt = quality
            initGripTexture(newField)
            smoothLimbRelTip.clear(); smoothLimbTip.clear()
            smoothPelvisZ = null; smoothChestZ = null
            quickdrawEnvCache.clear(); anchorEnvCache.clear()
        }
        if (lastQualityBuilt != quality) {
            cliffMesh?.release()
            cliffMesh = GlMesh(MeshBuilders.buildCliffMesh(surfaceField, cols = quality.cliffCols, rows = quality.cliffRows))
            lastQualityBuilt = quality
        }

        val field = surfaceField
        if (field.textureDirty) {
            uploadGripTexture(field)
            field.markTextureUploaded()
        }

        val snap = physicsCallback?.invoke(dt) ?: state.snapshot
        val targetHeat = if (state.showHeatmap || state.brushActive) 1f else 0f
        heatmapBlend += (targetHeat - heatmapBlend) * 0.14f

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val isFpvClip = snap.ropeClip.isHoldingRope &&
            (snap.ropeClip.nearbyBoltPos ?: snap.ropeClip.clippedSnapBoltPos) != null &&
            !state.cragBrowseMode && !state.editorMode

        val shakeX = if (snap.screenShake > 0f && !state.editorMode && !state.cragBrowseMode) sin(snap.elapsedMs * 0.08f) * snap.screenShake * 0.12f else 0f
        val shakeY = if (snap.screenShake > 0f && !state.editorMode && !state.cragBrowseMode) cos(snap.elapsedMs * 0.11f) * snap.screenShake * 0.09f else 0f

        val targetPos: Vec3
        val desiredCam: Vec3
        val camLerp: Float

        when {
            state.editorMode -> {
                val yaw = Math.toRadians(state.editorYawDeg.toDouble()).toFloat()
                val pitch = Math.toRadians(state.editorPitchDeg.toDouble()).toFloat()
                val center = Vec3(field.worldWidth * 0.5f, 1.05f, 3.6f)
                val dist = state.editorZoom.coerceIn(1.5f, 4.4f)
                targetPos = center
                desiredCam = Vec3(
                    center.x + sin(yaw) * cos(pitch) * dist,
                    center.y + sin(pitch) * dist + 0.08f,
                    center.z + cos(yaw) * cos(pitch) * dist
                )
                camLerp = 0.25f
            }
            state.cragBrowseMode -> {
                val sel = state.previewRoutes.firstOrNull { it.id == state.selectedPreviewRouteId }
                val fx = (sel?.bolts?.firstOrNull()?.x ?: (field.worldWidth * 0.5f)).coerceIn(1.8f, field.worldWidth - 1.8f)
                val fy = (field.worldHeight * 0.48f).coerceIn(2.6f, 7.5f)
                val dist = if (aspect < 0.7f) (field.worldHeight * 1.15f).coerceIn(8.8f, 14.5f) else 9.6f
                val yaw = Math.toRadians(state.orbitYawDeg.toDouble()).toFloat()
                val pitch = Math.toRadians((state.orbitPitchDeg + 4f).toDouble()).toFloat()
                targetPos = Vec3(fx, fy, 0.2f)
                desiredCam = Vec3(
                    targetPos.x + sin(yaw) * cos(pitch) * dist,
                    (targetPos.y + sin(pitch) * dist + 0.4f).coerceAtLeast(1.2f),
                    targetPos.z + cos(yaw) * cos(pitch) * dist
                )
                camLerp = 0.16f
            }
            isFpvClip -> {
                val bp = snap.ropeClip.nearbyBoltPos ?: snap.ropeClip.clippedSnapBoltPos!!
                val (_, _, binerZ) = quickdrawWallEnvelope(field, bp.x, bp.y)
                val clipHand = snap.ropeClip.holdingRopeLimb?.let { snap.limbs[it]?.position } ?: Vec2(bp.x, bp.y - 0.48f)
                val clipTip = snap.ropeClip.clipRopeTip ?: (clipHand + Vec2(0f, 0.145f))
                val sideSign = if (snap.ropeClip.quickdrawGateOnRight) 1f else -1f
                val midX = bp.x * 0.68f + clipTip.x * 0.32f
                val midY = bp.y * 0.12f + (bp.y - 0.245f) * 0.56f + clipHand.y * 0.32f
                val clipDist = if (aspect < 0.7f) 1.56f else 1.32f
                targetPos = Vec3(midX, midY, binerZ)
                desiredCam = Vec3(midX + sideSign * 0.14f, midY - 0.03f, binerZ + clipDist)
                camLerp = (dt * 28f).coerceIn(0.45f, 0.92f)
            }
            else -> {
                val fx = snap.pelvis.x.coerceIn(1.0f, field.worldWidth - 1.0f)
                val fy = if (snap.isStandingOnGround) {
                    (snap.pelvis.y + 0.58f + state.cameraHeightOffset).coerceIn(1.30f, field.worldHeight - 0.8f)
                } else {
                    (snap.chest.y + 0.16f + state.cameraHeightOffset).coerceIn(1.50f, (field.worldHeight - 0.4f).coerceAtLeast(1.8f))
                }
                val fz = field.surfaceZ(fx, fy)
                val camDist = if (aspect < 0.7f) 6.3f else 5.2f
                val yaw = Math.toRadians(state.orbitYawDeg.toDouble()).toFloat()
                val pitch = Math.toRadians(state.orbitPitchDeg.toDouble()).toFloat()
                targetPos = Vec3(fx, fy, fz + 0.18f)
                desiredCam = Vec3(
                    targetPos.x + sin(yaw) * cos(pitch) * camDist + shakeX,
                    (targetPos.y + sin(pitch) * camDist + 0.25f + shakeY).coerceAtLeast(0.75f),
                    targetPos.z + cos(yaw) * cos(pitch) * camDist
                )
                camLerp = (dt * 22f).coerceIn(0.32f, 0.88f)
            }
        }

        curCamPos += (desiredCam - curCamPos) * camLerp
        curTarget += (targetPos - curTarget) * (camLerp * 1.1f).coerceAtMost(0.95f)
        lastCamPos = curCamPos

        Matrix.setLookAtM(viewMatrix, 0, curCamPos.x, curCamPos.y, curCamPos.z, curTarget.x, curTarget.y, curTarget.z, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        synchronized(matrixLock) { Matrix.invertM(invVpMatrix, 0, vpMatrix, 0) }

        EnvironmentRenderer.clearColorFor(profile)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Dynamic Seasonal Sky Dome
        skyU?.let { suSky ->
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glUseProgram(skyProgram)
            GLES30.glUniform3f(suSky.uSkyTop, profile.skyTop.r, profile.skyTop.g, profile.skyTop.b)
            GLES30.glUniform3f(suSky.uSkyHorizon, profile.skyHorizon.r, profile.skyHorizon.g, profile.skyHorizon.b)
            GLES30.glUniform2f(suSky.uSunScreenPos, (0.5f + profile.sunDirX * 0.45f).coerceIn(0.15f, 0.88f), (0.45f + profile.sunDirY * 0.55f).coerceIn(0.45f, 0.90f))
            val clouds = (0.18f + profile.rainIntensity * 0.65f + profile.snowIntensity * 0.45f + (profile.fogDensity * 10f).coerceIn(0f, 0.25f)).coerceIn(0.08f, 0.95f)
            GLES30.glUniform1f(suSky.uCloudCoverage, clouds)
            GLES30.glBindVertexArray(skyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            GLES30.glBindVertexArray(0)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        }

        // 2. Climate-zone Outdoor Environment + Rock Cliff
        val su = solidU ?: return
        GLES30.glUseProgram(solidProgram)
        setSolidGlobals(su, profile, quality, 1f)

        val activeRockStyle = RockPhotoStyles.forRouteId(field.route.id)
        val activeRockTex = getOrLoadRockPhotoTexture(activeRockStyle.primaryResId)
        val tSecWorld = snap.elapsedMs * 0.001f

        EnvironmentRenderer.renderOutdoorWorld(
            profile = profile,
            quality = quality,
            elapsedMs = snap.elapsedMs,
            worldWidth = field.worldWidth,
            worldHeight = field.worldHeight,
            drawBox = { pos, sx, sy, sz, r, g, b, rough ->
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
                Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
                drawSolidMesh(su, boxMesh!!, r, g, b, rough)
            },
            drawSphere = { pos, rad, r, g, b, rough -> drawSphere(su, pos, rad, r, g, b, rough) },
            drawCyl = { a, b, rad, r, g, bl, rough -> drawCylSegment(su, a, b, rad, r, g, bl, rough) },
            drawEllipsoid = { pos, rx, ry, rz, r, g, b, rough -> drawEllipsoid(su, pos, rx, ry, rz, r, g, b, rough) },
            drawCone = { pos, rad, h, r, g, b, rough ->
                coneMesh?.let { cm ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
                    Matrix.scaleM(modelMatrix, 0, rad, h, rad)
                    drawSolidMesh(su, cm, r, g, b, rough)
                }
            },
            drawWater = { pos, sx, sz, dR, dG, dB, sR, sG, sB, waveAmp, flowSpeed, shoreZ, hasArchShadow, archCenterX ->
                drawWaterSurface(profile, tSecWorld, pos, sx, sz, dR, dG, dB, sR, sG, sB, waveAmp, flowSpeed, shoreZ, hasArchShadow, archCenterX)
                GLES30.glUseProgram(solidProgram)
                setSolidGlobals(su, profile, quality, 1f)
            },
            drawSpriteCard = { texId, pos, w, h, yawDeg, pitchDeg, tr, tg, tb, windAmt, cutoff ->
                drawCutoutSprite(profile, tSecWorld, spriteQuadMesh, texId, pos, w, h, 1f, yawDeg, pitchDeg, tr, tg, tb, windAmt, cutoff)
                GLES30.glUseProgram(solidProgram)
                setSolidGlobals(su, profile, quality, 1f)
            },
            drawPalmFrondCard = { texId, pivot, yawDeg, scale, tr, tg, tb, windAmt ->
                drawCutoutSprite(profile, tSecWorld, palmFrondMesh, texId, pivot, scale, scale, scale, yawDeg, 0f, tr, tg, tb, windAmt, 0.42f)
                GLES30.glUseProgram(solidProgram)
                setSolidGlobals(su, profile, quality, 1f)
            },
            drawPontDArc = { pos, sx, sy, sz, r, g, b, rough ->
                pontDArcMesh?.let { arch ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
                    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
                    drawSolidMesh(su, arch, r, g, b, rough)
                }
            },
            drawSpire = { variant, pos, sx, sy, sz, yawDeg, r, g, b, rough ->
                val spire = when (variant % 3) {
                    0 -> erodedSpireMeshA
                    1 -> erodedSpireMeshB
                    else -> erodedSpireMeshC
                }
                spire?.let { sp ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
                    if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
                    drawSolidMesh(su, sp, r, g, b, rough)
                }
            },
            drawMountains = {
                val mTex = activeRockTex.takeIf { it != 0 } ?: textures.rockDetail
                val snow = profile.snowCover
                su.bindNoTex()
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, -4.5f, 2.2f, -15.5f)
                Matrix.scaleM(modelMatrix, 0, 1.38f, 1.56f, 1.0f)
                drawSolidMesh(su, mountainMesh!!, 0.66f + snow * 0.24f, 0.74f + snow * 0.20f, 0.85f + snow * 0.12f, 0.98f)
                su.bindWorldTex(mTex, 0.08f, 0.34f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, 2.8f, 0.6f, -6.5f)
                Matrix.scaleM(modelMatrix, 0, 1.12f, 1.08f, 1.0f)
                drawSolidMesh(su, mountainMesh!!, 0.44f * profile.rockTempR, 0.50f * profile.rockTempG, 0.58f * profile.rockTempB, 0.96f)
            },
            drawRockCliff = {
                if (!state.editorMode) {
                    renderRockCliff(field, state, snap, profile, quality)
                    GLES30.glUseProgram(solidProgram)
                    setSolidGlobals(su, profile, quality, 1f)
                }
            },
            textures = textures,
            groundTexId = texGroundId,
            plantsTexId = texPlantsId,
            beachGravelTexId = texBeachGravelId,
            rockTexId = activeRockTex,
            sprites = spriteBundle,
            bindWorldTex = { id, sc, st -> su.bindWorldTex(id, sc, st) },
            bindNoTex = { su.bindNoTex() }
        )

        // 3. Routes preview OR active climbing hardware, rope & character
        GLES30.glUseProgram(solidProgram)
        setSolidGlobals(su, profile, quality, 1f)
        su.bindNoTex()

        when {
            state.editorMode -> {
                renderEditorCharacter(su, field.worldWidth * 0.5f, state.characterVisual, snap.elapsedMs, profile, quality)
            }
            state.cragBrowseMode -> {
                renderRoutePreviewLines(su, field, state.previewRoutes, state.selectedPreviewRouteId)
            }
            else -> {
                if (snap.hasRope) {
                    renderQuickdrawsAndAnchor(su, field, snap)
                    renderDynamicRope(su, field, snap)
                }
                if (isFpvClip) {
                    renderClipHandCloseUp(field, snap, state.characterVisual, profile, quality)
                } else {
                    renderClimberHuman3D(field, snap, state.characterVisual, state.loweringMood, profile, quality)
                }
            }
        }

        if (snap.particles.isNotEmpty() && !state.editorMode) {
            GLES30.glUseProgram(solidProgram)
            setSolidGlobals(su, profile, quality, 1f)
            su.bindNoTex()
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            renderParticles(su, field, snap)
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun renderRockCliff(
        field: RockSurfaceField,
        state: RenderOverlayState,
        snap: PhysicsSnapshot,
        profile: SeasonalEnvironmentProfile,
        quality: GraphicsQuality
    ) {
        val ru = rockU ?: return
        GLES30.glUseProgram(rockProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(ru.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(ru.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(ru.uCamPos, lastCamPos.x, lastCamPos.y, lastCamPos.z)
        val sun = Vec3(profile.sunDirX, profile.sunDirY, profile.sunDirZ).normalized()
        GLES30.glUniform3f(ru.uSunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(ru.uSunColor, profile.sunColor.r, profile.sunColor.g, profile.sunColor.b)
        GLES30.glUniform3f(ru.uAmbLow, profile.ambientLow.r, profile.ambientLow.g, profile.ambientLow.b)
        GLES30.glUniform3f(ru.uAmbHigh, profile.ambientHigh.r, profile.ambientHigh.g, profile.ambientHigh.b)
        GLES30.glUniform3f(ru.uFogColor, profile.fogColor.r, profile.fogColor.g, profile.fogColor.b)
        GLES30.glUniform1f(ru.uFogDensity, profile.fogDensity)
        GLES30.glUniform1f(ru.uSnowCover, profile.snowCover)
        GLES30.glUniform1f(ru.uEnableRimSss, if (quality.enableRimAndSss) 1f else 0f)

        val lh = snap.limbs[LimbType.LEFT_HAND]?.position ?: snap.chest
        val rh = snap.limbs[LimbType.RIGHT_HAND]?.position ?: snap.chest
        GLES30.glUniform3f(ru.uClimberTorso, snap.chest.x, snap.chest.y, 0f)
        GLES30.glUniform3f(ru.uClimberLH, lh.x, lh.y, 0f)
        GLES30.glUniform3f(ru.uClimberRH, rh.x, rh.y, 0f)
        GLES30.glUniform1f(ru.uHeatmapAlpha, heatmapBlend)

        val bp = state.brushWorldPos
        GLES30.glUniform1f(ru.uBrushActive, if (state.brushActive && bp != null) 1f else 0f)
        if (bp != null) GLES30.glUniform3f(ru.uBrushPos, bp.x, bp.y, bp.z)
        GLES30.glUniform1f(ru.uBrushRadius, state.brushRadius)
        when (state.brushMode) {
            BrushMode.GRIP_PLUS -> GLES30.glUniform3f(ru.uBrushColor, 0.25f, 0.85f, 0.56f)
            BrushMode.GRIP_MINUS -> GLES30.glUniform3f(ru.uBrushColor, 0.88f, 0.36f, 0.30f)
            BrushMode.CHALK_ONLY -> GLES30.glUniform3f(ru.uBrushColor, 0.95f, 0.94f, 0.90f)
        }

        val dragLimb = snap.activeDragLimb?.let { snap.limbs[it] }
        if (dragLimb != null && !state.brushActive && !snap.ropeClip.isHoldingRope) {
            val s = field.sampleSurface(dragLimb.position.x, dragLimb.position.y)
            GLES30.glUniform1f(ru.uAimActive, 1f)
            GLES30.glUniform3f(ru.uAimPos, dragLimb.position.x, dragLimb.position.y, s.z)
            GLES30.glUniform1f(ru.uAimGrip, s.grip)
        } else {
            GLES30.glUniform1f(ru.uAimActive, 0f)
        }

        val style = RockPhotoStyles.forRouteId(field.route.id)
        val primaryTex = getOrLoadRockPhotoTexture(style.primaryResId)
        val secondaryTex = if (style.wetBaseHeight > 0.01f) getOrLoadRockPhotoTexture(style.secondaryResId) else primaryTex

        GLES30.glUniform1f(ru.uTexTileScale, style.tileScale)
        GLES30.glUniform1f(ru.uWetBaseHeight, style.wetBaseHeight)
        GLES30.glUniform1f(ru.uWetness, (style.wetness + profile.wetnessBoost).coerceIn(0f, 1f))
        GLES30.glUniform1f(ru.uBumpStrength, style.bumpStrength)
        GLES30.glUniform3f(ru.uRockTint, style.tintR * profile.rockTempR, style.tintG * profile.rockTempG, style.tintB * profile.rockTempB)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, primaryTex)
        GLES30.glUniform1i(ru.uRockTex, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
        GLES30.glUniform1i(ru.uGripTex, 1)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, secondaryTex)
        GLES30.glUniform1i(ru.uRockMixTex, 2)

        cliffMesh?.draw()
    }

    private fun renderRoutePreviewLines(
        su: SolidUniforms,
        field: RockSurfaceField,
        routes: List<ClimbingRoute>,
        selectedId: String?
    ) {
        if (routes.isEmpty()) return
        su.bindNoTex()
        for (r in routes) {
            val isSel = r.id == selectedId
            val pts = r.bolts.map { Vec3(it.x, it.y, field.surfaceZ(it.x, it.y) + 0.16f) }
            if (pts.size < 2) continue
            val ribbon = MeshBuilders.buildRouteRibbon(pts, halfWidth = if (isSel) 0.085f else 0.040f)
            val hue = r.difficultyLevel
            val cr = when { hue <= 3 -> 0.24f; hue <= 6 -> 0.94f; else -> 0.92f }
            val cg = when { hue <= 3 -> 0.80f; hue <= 6 -> 0.72f; else -> 0.30f }
            val cb = when { hue <= 3 -> 0.44f; hue <= 6 -> 0.24f; else -> 0.26f }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(su.uMVP, 1, false, mvpMatrix, 0)
            GLES30.glUniformMatrix4fv(su.uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform3f(su.uColor, cr, cg, cb)
            GLES30.glUniform1f(su.uAlpha, if (isSel) 0.94f else 0.45f)
            GLES30.glUniform1f(su.uRoughness, 0.4f)
            routeRibbonMesh.uploadAndDraw(ribbon)
        }
        GLES30.glUniform1f(su.uAlpha, 1f)
    }

    private fun envCacheKey(bx: Float, by: Float): Long {
        val ix = (bx * 100f).toInt().toLong() and 0xFFFFFL
        val iy = (by * 100f).toInt().toLong() and 0xFFFFFL
        return (ix shl 20) or iy
    }

    private fun quickdrawWallEnvelope(field: RockSurfaceField, bx: Float, by: Float): Triple<Float, Float, Float> {
        val key = envCacheKey(bx, by)
        quickdrawEnvCache[key]?.let { return it }
        val zBolt = field.surfaceZ(bx, by)
        var maxNear = zBolt
        var ox = -0.16f
        while (ox <= 0.161f) {
            var oy = -0.12f
            while (oy <= 0.101f) {
                val wz = field.surfaceZ(bx + ox, by + oy)
                if (wz > maxNear) maxNear = wz
                oy += 0.08f
            }
            ox += 0.08f
        }
        var maxLower = maxNear
        ox = -0.18f
        while (ox <= 0.181f) {
            var oy = -0.38f
            while (oy <= -0.14f) {
                val wz = field.surfaceZ(bx + ox, by + oy)
                if (wz > maxLower) maxLower = wz
                oy += 0.08f
            }
            ox += 0.09f
        }
        val hangerZ = maxOf(zBolt + 0.085f, maxNear + 0.075f, maxLower - 0.015f)
        val lowerZ = maxOf(hangerZ + 0.165f, maxLower + 0.22f)
        return Triple(zBolt, hangerZ, lowerZ).also { quickdrawEnvCache[key] = it }
    }

    private fun quickdrawChainPose(
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        bx: Float,
        by: Float,
        qScale: Float,
        isTarget: Boolean
    ): Triple<Vec3, Vec3, Vec3> {
        val (_, hangerZ, lowerZ) = quickdrawWallEnvelope(field, bx, by)
        val swingDeg = if (isTarget) snap.ropeClip.binerSwingAngleDeg else 0f
        val pitchDeg = if (isTarget) snap.ropeClip.binerPitchDeg else 0f
        val sr = Math.toRadians(swingDeg.toDouble()).toFloat()
        val pr = Math.toRadians(-pitchDeg.toDouble()).toFloat()
        val cs = cos(sr); val ss = sin(sr); val cp = cos(pr); val sp = sin(pr)
        val eyePivot = Vec3(bx, by - 0.016f * qScale, hangerZ + 0.056f * qScale)
        val topBinerCenter = eyePivot + Vec3(0f, -0.058f * qScale, (lowerZ - eyePivot.z) * 0.22f)
        val slingTop = topBinerCenter + Vec3(0f, -0.056f * qScale, 0.008f * qScale)
        val binerDrop = 0.200f * qScale
        val dropRest = Vec3(0f, -binerDrop, (lowerZ - slingTop.z).coerceAtLeast(0.01f) * 0.45f)
        val dy1 = dropRest.y * cp - dropRest.z * sp
        val dz1 = (dropRest.y * sp + dropRest.z * cp).coerceAtLeast(dropRest.z - 0.008f)
        val lowerCenter = slingTop + Vec3(dropRest.x * cs - dy1 * ss, dropRest.x * ss + dy1 * cs, dz1)
        return Triple(topBinerCenter, slingTop, lowerCenter)
    }

    private fun renderQuickdrawsAndAnchor(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val targetBoltId = snap.ropeClip.nearbyBoltId
        val isFpvClip = snap.ropeClip.isHoldingRope
        for (bolt in snap.route.bolts) {
            val (zBolt, hangerZ, _) = quickdrawWallEnvelope(field, bolt.x, bolt.y)
            val isClipped = bolt.id in snap.clippedBoltIds
            val snapBoltPos = snap.ropeClip.clippedSnapBoltPos
            val isSnapTarget = snap.ropeClip.clipSnapConfirmTimer > 0f && snapBoltPos != null &&
                abs(bolt.x - snapBoltPos.x) < 0.02f && abs(bolt.y - snapBoltPos.y) < 0.02f
            val isTarget = (bolt.id == targetBoltId && !isClipped) || isSnapTarget
            val gateOnRight = if (isTarget) snap.ropeClip.quickdrawGateOnRight else ((bolt.id.hashCode() and 1) == 0)
            val gateSign = if (gateOnRight) 1f else -1f

            if (bolt.isAnchor) {
                // === PHOTO-ACCURATE FRANKENJURA TOP LOWER-OFF ANCHOR ===
                // Brushed stainless steel Sauschwanz (pigtail spiral hook) + adjacent dark rusted backup ring bolt!
                val aKey = envCacheKey(bolt.x, bolt.y)
                val az = anchorEnvCache.getOrPut(aKey) {
                    var mx = zBolt
                    for (ox in floatArrayOf(-0.20f, 0f, 0.24f)) {
                        for (oy in floatArrayOf(-0.18f, 0f, 0.14f)) {
                            val wz = field.surfaceZ(bolt.x + ox, bolt.y + oy)
                            if (wz > mx) mx = wz
                        }
                    }
                    mx + 0.065f
                }
                su.bindNoTex()
                // Upper bolted stainless eye mounting plate
                drawCylSegment(su, Vec3(bolt.x, bolt.y + 0.14f, zBolt - 0.04f), Vec3(bolt.x, bolt.y + 0.14f, az + 0.015f), 0.017f, 0.72f, 0.74f, 0.76f, 0.20f)
                drawEllipsoid(su, Vec3(bolt.x, bolt.y + 0.14f, az + 0.014f), 0.042f, 0.048f, 0.012f, 0.78f, 0.79f, 0.80f, 0.18f)
                // Brushed stainless Sauschwanz pigtail hook
                sauschwanzMesh?.let { pig ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, bolt.x, bolt.y, az)
                    val s = if (isTarget) 1.25f else 1.12f
                    Matrix.scaleM(modelMatrix, 0, s, s, s)
                    val tr = if (isClipped) 0.56f else if (isTarget) 0.96f else 0.78f
                    val tg = if (isClipped) 0.90f else if (isTarget) 0.86f else 0.76f
                    val tb = if (isClipped) 0.66f else if (isTarget) 0.58f else 0.72f
                    drawSolidMesh(su, pig, tr, tg, tb, 0.22f)
                }
                // Adjacent patinated dark rust-brown backup ring bolt (~0.24 m right!)
                val rx = bolt.x + 0.24f
                val ry = bolt.y - 0.02f
                val rz = field.surfaceZ(rx, ry) + 0.048f
                drawCylSegment(su, Vec3(rx, ry, rz - 0.07f), Vec3(rx, ry, rz + 0.02f), 0.014f, 0.34f, 0.18f, 0.11f, 0.66f)
                backupRingMesh?.let { ring ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, rx, ry, rz + 0.024f)
                    Matrix.scaleM(modelMatrix, 0, 1.05f, 1.05f, 1.05f)
                    drawSolidMesh(su, ring, 0.36f, 0.19f, 0.11f, 0.68f)
                }
            } else {
                val qScale = if (isTarget && isFpvClip) 1.38f else if (isTarget) 1.18f else 1.08f
                val hangerPlate = Vec3(bolt.x, bolt.y, hangerZ)
                val swingDeg = if (isTarget) snap.ropeClip.binerSwingAngleDeg else 0f
                val pitchDeg = if (isTarget) snap.ropeClip.binerPitchDeg else 0f
                val (topBinerCenter, slingTop, lowerCenter) = quickdrawChainPose(field, snap, bolt.x, bolt.y, qScale, isTarget)

                su.bindNoTex()
                if (hangerZ > zBolt + 0.018f) {
                    drawCylSegment(su, Vec3(bolt.x, bolt.y, zBolt - 0.05f), hangerPlate + Vec3(0f, 0f, 0.004f), 0.015f * qScale, 0.68f, 0.67f, 0.63f, 0.26f)
                }
                drawEllipsoid(su, hangerPlate, 0.042f * qScale, 0.048f * qScale, 0.010f * qScale, 0.74f, 0.72f, 0.66f, 0.24f)
                hexNutMesh?.let { nut ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, hangerPlate.x, hangerPlate.y + 0.012f * qScale, hangerPlate.z + 0.016f * qScale)
                    Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.016f * qScale, 0.014f * qScale, 0.016f * qScale)
                    drawSolidMesh(su, nut, 0.80f, 0.77f, 0.68f, 0.18f)
                }
                boltHangerEyeMesh?.let { eye ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, hangerPlate.x, hangerPlate.y - 0.012f * qScale, hangerPlate.z + 0.004f)
                    Matrix.scaleM(modelMatrix, 0, qScale, qScale, qScale)
                    drawSolidMesh(su, eye, 0.78f, 0.78f, 0.76f, 0.18f)
                }
                val upperRotY = if (gateSign > 0f) 0f else 180f
                upperBinerFrameMesh?.let { frame ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, topBinerCenter.x, topBinerCenter.y, topBinerCenter.z)
                    Matrix.rotateM(modelMatrix, 0, upperRotY, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.94f * qScale, 0.94f * qScale, 0.94f * qScale)
                    drawSolidMesh(su, frame, 0.10f, 0.20f, 0.64f, 0.15f)
                }
                upperBinerGateMesh?.let { gate ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, topBinerCenter.x, topBinerCenter.y, topBinerCenter.z)
                    Matrix.rotateM(modelMatrix, 0, upperRotY, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.94f * qScale, 0.94f * qScale, 0.94f * qScale)
                    drawSolidMesh(su, gate, 0.86f, 0.89f, 0.92f, 0.12f)
                }
                val slingMid = (slingTop + lowerCenter) * 0.5f
                su.bindUvTex(textures.dogboneSling, 1.0f, 0.96f)
                dogboneSlingMesh?.let { sling ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, slingMid.x, slingMid.y + 0.032f * qScale, slingMid.z)
                    Matrix.rotateM(modelMatrix, 0, swingDeg, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, qScale * 1.04f, qScale, qScale * 1.04f)
                    drawSolidMesh(su, sling, if (isClipped) 0.80f else 0.98f, if (isClipped) 0.96f else 0.97f, if (isClipped) 0.84f else 0.93f, 0.90f)
                }
                su.bindNoTex()
                val metalR = if (isClipped) 0.16f else 0.10f
                val metalG = if (isClipped) 0.72f else 0.21f
                val metalB = if (isClipped) 0.46f else 0.68f
                val openAngleDeg = if (isTarget && isFpvClip) snap.ropeClip.gateOpenAngleDeg.coerceIn(0f, 36f) else 0f
                lowerBinerFrameMesh?.let { frame ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, lowerCenter.x, lowerCenter.y, lowerCenter.z)
                    Matrix.rotateM(modelMatrix, 0, swingDeg, 0f, 0f, 1f)
                    Matrix.rotateM(modelMatrix, 0, -pitchDeg, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, upperRotY, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, qScale, qScale, qScale)
                    drawSolidMesh(su, frame, metalR, metalG, metalB, 0.13f)
                }
                lowerBinerGateMesh?.let { gate ->
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, lowerCenter.x, lowerCenter.y, lowerCenter.z)
                    Matrix.rotateM(modelMatrix, 0, swingDeg, 0f, 0f, 1f)
                    Matrix.rotateM(modelMatrix, 0, -pitchDeg, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, upperRotY, 0f, 1f, 0f)
                    if (openAngleDeg != 0f) {
                        val hx = 0.033f * qScale; val hy = -0.044f * qScale
                        Matrix.translateM(modelMatrix, 0, hx, hy, 0f)
                        Matrix.rotateM(modelMatrix, 0, openAngleDeg, 0f, 0f, 1f)
                        Matrix.translateM(modelMatrix, 0, -hx, -hy, 0f)
                    }
                    Matrix.scaleM(modelMatrix, 0, qScale, qScale, qScale)
                    drawSolidMesh(su, gate, 0.88f, 0.90f, 0.94f, 0.12f)
                }
            }
        }
    }

    private fun renderDynamicRope(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val coreSag = (1f - snap.coreTension) * 0.14f
        val pelvisEnvZ = maxSurfaceZAround(field, snap.pelvis.x, snap.pelvis.y, 0.22f)
        val pelvisZ = (smoothPelvisZ ?: (pelvisEnvZ + 0.44f + coreSag)).coerceAtLeast(pelvisEnvZ + 0.36f)
        // Tie-in at front waist belay loop (never emerging from below crotch!)
        val tieIn = Vec3(snap.pelvis.x, snap.pelvis.y + 0.04f, pelvisZ + 0.09f)
        val taut = snap.ropeTension > 0.18f || snap.phase == ClimbPhase.LOWERING
        val rCol = if (taut) 0.42f else 0.36f
        val gCol = if (taut) 0.78f else 0.68f
        val bCol = if (taut) 0.36f else 0.32f // Green braided rope matching anchor reference photo!

        if (snap.route.id != cachedClippedRouteId || snap.clippedBoltIds != cachedClippedIds) {
            cachedClippedRouteId = snap.route.id
            cachedClippedIds = snap.clippedBoltIds
            cachedClippedBolts = snap.route.bolts.filter { it.id in snap.clippedBoltIds }.sortedByDescending { it.y }
        }
        val clipped = cachedClippedBolts
        val pts = mutableListOf(tieIn)
        for (b in clipped) {
            val (_, _, bLowerZ) = quickdrawWallEnvelope(field, b.x, b.y)
            val yOff = if (b.isAnchor) -0.088f else -0.245f
            pts += Vec3(b.x, b.y + yOff, if (b.isAnchor) field.surfaceZ(b.x, b.y) + 0.118f else bLowerZ)
        }
        val groundX = clipped.lastOrNull()?.x ?: snap.pelvis.x
        pts += Vec3(groundX + 0.12f, 0.02f, field.surfaceZ(groundX, 0.1f) + 0.56f)

        val ctrlPts = mutableListOf<Vec3>()
        val tSec = snap.elapsedMs * 0.001f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]; val b = pts[i + 1]
            if (i == 0) ctrlPts += a
            val len = (b - a).length()
            val sag = if (taut) 0.012f else (len * 0.065f).coerceIn(0.03f, 0.18f)
            val sway = if (taut) 0f else sin(tSec * 1.9f + i * 1.2f) * 0.022f
            ctrlPts += Vec3(a.x + (b.x - a.x) * 0.5f + sway, a.y + (b.y - a.y) * 0.5f - sag, a.z + (b.z - a.z) * 0.5f + sag * 0.35f)
            ctrlPts += b
        }

        su.bindUvTex(textures.ropeOutdoor, 1.0f, 0.88f)
        val tube = MeshBuilders.buildSmoothRopeTube(ctrlPts, radius = 0.0125f, radialSlices = 8, subdivisionsPerSpan = 5, uvRepeatPerMeter = 7.5f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(su.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(su.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(su.uColor, rCol, gCol, bCol)
        GLES30.glUniform1f(su.uRoughness, 0.78f)
        mainRopeMesh.uploadAndDraw(tube)
        su.bindNoTex()
        drawSphere(su, tieIn, 0.024f, rCol * 0.9f, gCol * 0.9f, bCol * 0.9f, 0.82f)
    }

    private fun renderClipHandCloseUp(
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        visual: CharacterVisualProfile?,
        profile: SeasonalEnvironmentProfile,
        quality: GraphicsQuality
    ) {
        val cu = charSkinnedU ?: return
        val holdLimb = snap.ropeClip.holdingRopeLimb ?: return
        val tip2 = snap.ropeClip.clipRopeTip ?: return
        val binerBolt = snap.ropeClip.nearbyBoltPos ?: return
        val (_, _, bz) = quickdrawWallEnvelope(field, binerBolt.x, binerBolt.y)
        val handCenter = Vec3(tip2.x, tip2.y - 0.145f, bz + 0.028f)
        stylizedChar.renderClipHandCloseUp(
            program = charSkinnedProgram,
            cu = cu,
            vpMatrix = vpMatrix,
            camPos = lastCamPos,
            handPos = handCenter,
            isLeft = holdLimb.isLeft,
            profile = profile,
            enableRimSss = quality.enableRimAndSss,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            visual = visual
        )
    }

    private fun renderEditorCharacter(
        su: SolidUniforms,
        centerX: Float,
        visual: CharacterVisualProfile?,
        elapsedMs: Long,
        profile: SeasonalEnvironmentProfile,
        quality: GraphicsQuality
    ) {
        val z0 = 3.6f
        // Rock pedestal disc cleanly underneath character soles (soles at y = 0)
        su.bindNoTex()
        drawCylSegment(su, Vec3(centerX, -0.09f, z0), Vec3(centerX, -0.002f, z0), 0.72f, 0.24f, 0.27f, 0.30f, 0.88f)

        val cu = charSkinnedU ?: return
        stylizedChar.renderEditor(
            program = charSkinnedProgram,
            cu = cu,
            vpMatrix = vpMatrix,
            camPos = lastCamPos,
            profile = profile,
            enableRimSss = quality.enableRimAndSss,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            centerX = centerX,
            z0 = z0,
            visual = visual,
            elapsedMs = elapsedMs,
            dt = lastFrameDt
        )
    }

    private fun renderClimberHuman3D(
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        visual: CharacterVisualProfile?,
        loweringMood: LoweringMood,
        profile: SeasonalEnvironmentProfile,
        quality: GraphicsQuality
    ) {
        val cu = charSkinnedU ?: return
        val pelvisEnv = maxSurfaceZAround(field, snap.pelvis.x, snap.pelvis.y, 0.26f)
        val chestEnv = maxSurfaceZAround(field, snap.chest.x, snap.chest.y, 0.28f)
        val torsoEnv = maxOf(pelvisEnv, chestEnv)
        val isLowering = snap.phase == ClimbPhase.LOWERING
        val loweringSway = if (isLowering) sin(snap.elapsedMs * 0.0042f) * 0.08f else 0f

        // Generous dynamic wall clearance so climber limbs/chest/knees NEVER clip into rock ledges
        val minClearZ = torsoEnv + 0.40f
        val targetPZ = if (snap.isStandingOnGround) maxOf(pelvisEnv + 0.62f, minClearZ) else torsoEnv + 0.46f + if (isLowering) 0.18f else 0f
        val zAlpha = 0.36f
        val pelvisZ = (smoothPelvisZ?.let { it + (targetPZ - it) * zAlpha } ?: targetPZ).coerceAtLeast(minClearZ)
        val chestZ = (smoothChestZ?.let { it + (targetPZ - it) * zAlpha } ?: targetPZ).coerceAtLeast(chestEnv + 0.40f)
        smoothPelvisZ = pelvisZ; smoothChestZ = chestZ

        val pelvis3 = Vec3(snap.pelvis.x + loweringSway, snap.pelvis.y, pelvisZ)
        val chest3 = Vec3(snap.chest.x + loweringSway * 0.6f, snap.chest.y, chestZ)

        stylizedChar.renderClimbing(
            program = charSkinnedProgram,
            cu = cu,
            vpMatrix = vpMatrix,
            camPos = lastCamPos,
            field = field,
            snap = snap,
            pelvisWorld = pelvis3,
            chestWorld = chest3,
            loweringMood = loweringMood,
            profile = profile,
            enableRimSss = quality.enableRimAndSss,
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            visual = visual,
            dt = lastFrameDt
        )
    }

    private fun renderParticles(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val count = snap.particles.size.coerceAtMost(28)
        for (i in 0 until count) {
            val p = snap.particles[i]
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            GLES30.glUniform1f(su.uAlpha, alpha * if (p.kind == ParticleKind.CHALK) 0.48f else 0.90f)
            val pos = Vec3(p.position.x, p.position.y, field.surfaceZ(p.position.x, p.position.y) + 0.18f)
            when (p.kind) {
                ParticleKind.CHALK -> drawPuff(su, pos, p.radius * 1.15f, 0.94f, 0.93f, 0.90f)
                ParticleKind.PEBBLE -> drawPuff(su, pos, p.radius * 0.70f, 0.34f, 0.31f, 0.28f)
                ParticleKind.SPARK -> drawPuff(su, pos, p.radius * 0.85f, 0.96f, 0.78f, 0.34f)
            }
        }
        GLES30.glUniform1f(su.uAlpha, 1f)
    }

    private fun setSolidGlobals(su: SolidUniforms, profile: SeasonalEnvironmentProfile, quality: GraphicsQuality, alpha: Float) {
        su.invalidateCache()
        val sun = Vec3(profile.sunDirX, profile.sunDirY, profile.sunDirZ).normalized()
        GLES30.glUniform3f(su.uCamPos, lastCamPos.x, lastCamPos.y, lastCamPos.z)
        GLES30.glUniform3f(su.uSunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(su.uSunColor, profile.sunColor.r, profile.sunColor.g, profile.sunColor.b)
        GLES30.glUniform3f(su.uAmbLow, profile.ambientLow.r, profile.ambientLow.g, profile.ambientLow.b)
        GLES30.glUniform3f(su.uAmbHigh, profile.ambientHigh.r, profile.ambientHigh.g, profile.ambientHigh.b)
        GLES30.glUniform3f(su.uFogColor, profile.fogColor.r, profile.fogColor.g, profile.fogColor.b)
        GLES30.glUniform1f(su.uFogDensity, profile.fogDensity)
        GLES30.glUniform1f(su.uEnableRimSss, if (quality.enableRimAndSss) 1f else 0f)
        GLES30.glUniform1f(su.uFoldPhase, 0f)
        GLES30.glUniform1f(su.uAlpha, alpha)
    }

    private fun drawSphere(su: SolidUniforms, pos: Vec3, radius: Float, r: Float, g: Float, b: Float, rough: Float) {
        Matrix.setIdentityM(modelMatrix, 0); Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, radius, radius, radius)
        drawSolidMesh(su, sphereMesh!!, r, g, b, rough)
    }

    private fun drawEllipsoid(su: SolidUniforms, pos: Vec3, rx: Float, ry: Float, rz: Float, r: Float, g: Float, b: Float, rough: Float) {
        Matrix.setIdentityM(modelMatrix, 0); Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, rx, ry, rz)
        drawSolidMesh(su, sphereMesh!!, r, g, b, rough)
    }

    private fun drawPuff(su: SolidUniforms, pos: Vec3, radius: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0); Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, radius, radius, radius)
        drawSolidMesh(su, puffMesh!!, r, g, b, 1f)
    }

    private fun drawCylSegment(su: SolidUniforms, from: Vec3, to: Vec3, radius: Float, r: Float, g: Float, b: Float, rough: Float) {
        val diff = to - from; val len = diff.length(); if (len < 1e-4f) return
        Matrix.setIdentityM(modelMatrix, 0); Matrix.translateM(modelMatrix, 0, from.x, from.y, from.z)
        orientYTo(diff * (1f / len)); Matrix.scaleM(modelMatrix, 0, radius, len, radius)
        drawSolidMesh(su, cylinderMesh!!, r, g, b, rough)
    }

    private fun drawTaperedSegment(su: SolidUniforms, mesh: GlMesh, from: Vec3, to: Vec3, r: Float, g: Float, b: Float, rough: Float, thickness: Float) {
        val diff = to - from; val len = diff.length(); if (len < 1e-4f) return
        Matrix.setIdentityM(modelMatrix, 0); Matrix.translateM(modelMatrix, 0, from.x, from.y, from.z)
        orientYTo(diff * (1f / len)); Matrix.scaleM(modelMatrix, 0, thickness, len, thickness)
        drawSolidMesh(su, mesh, r, g, b, rough)
    }

    private fun orientYTo(dir: Vec3) {
        val dot = dir.y.coerceIn(-1f, 1f)
        if (dot < -0.9999f) Matrix.rotateM(modelMatrix, 0, 180f, 1f, 0f, 0f)
        else if (dot < 0.9999f) Matrix.rotateM(modelMatrix, 0, Math.toDegrees(acos(dot.toDouble())).toFloat(), dir.z, 0f, -dir.x)
    }

    private fun drawSolidMesh(su: SolidUniforms, mesh: GlMesh, r: Float, g: Float, b: Float, rough: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(su.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(su.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(su.uColor, r, g, b)
        GLES30.glUniform1f(su.uRoughness, rough)
        mesh.draw()
    }

    private fun getOrLoadRockPhotoTexture(resId: Int): Int {
        rockPhotoTexIds[resId]?.let { return it }
        val id = loadTexture(resId)
        rockPhotoTexIds[resId] = id
        return id
    }

    private fun loadTexture(resId: Int): Int {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        BitmapFactory.decodeResource(context.resources, resId, opts)?.let { bmp ->
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            bmp.recycle()
        }
        return texId
    }

    private fun initGripTexture(field: RockSurfaceField) {
        if (gripTexId == 0) {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            gripTexId = ids[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        }
        val buf = ByteBuffer.allocateDirect(field.rgbaBytes.size).order(ByteOrder.nativeOrder())
        buf.put(field.rgbaBytes); buf.position(0)
        gripBuffer = buf
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, field.mapWidth, field.mapHeight, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
        field.markTextureUploaded()
    }

    private fun maxSurfaceZAround(field: RockSurfaceField, x: Float, y: Float, r: Float): Float {
        var mx = field.surfaceZ(x, y)
        val z1 = field.surfaceZ(x - r, y)
        val z2 = field.surfaceZ(x + r, y)
        val z3 = field.surfaceZ(x, y + r)
        val z4 = field.surfaceZ(x, y - r)
        if (z1 > mx) mx = z1
        if (z2 > mx) mx = z2
        if (z3 > mx) mx = z3
        if (z4 > mx) mx = z4
        return mx
    }

    private fun drawWaterSurface(
        profile: SeasonalEnvironmentProfile,
        tSec: Float,
        pos: Vec3,
        sx: Float,
        sz: Float,
        deepR: Float, deepG: Float, deepB: Float,
        shalR: Float, shalG: Float, shalB: Float,
        waveAmp: Float,
        flowSpeed: Float,
        shoreZ: Float,
        hasArchShadow: Boolean,
        archCenterX: Float
    ) {
        val wu = waterU ?: return
        val mesh = waterPlaneMesh ?: return
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUseProgram(waterProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, sx, 1f, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(wu.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(wu.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform1f(wu.uTime, tSec)
        GLES30.glUniform1f(wu.uWaveAmp, waveAmp)
        GLES30.glUniform3f(wu.uCamPos, lastCamPos.x, lastCamPos.y, lastCamPos.z)
        val sun = Vec3(profile.sunDirX, profile.sunDirY, profile.sunDirZ).normalized()
        GLES30.glUniform3f(wu.uSunDir, sun.x, sun.y, sun.z)
        GLES30.glUniform3f(wu.uSunColor, profile.sunColor.r, profile.sunColor.g, profile.sunColor.b)
        GLES30.glUniform3f(wu.uSkyTop, profile.skyTop.r, profile.skyTop.g, profile.skyTop.b)
        GLES30.glUniform3f(wu.uSkyHorizon, profile.skyHorizon.r, profile.skyHorizon.g, profile.skyHorizon.b)
        GLES30.glUniform3f(wu.uFogColor, profile.fogColor.r, profile.fogColor.g, profile.fogColor.b)
        GLES30.glUniform1f(wu.uFogDensity, profile.fogDensity)
        GLES30.glUniform3f(wu.uDeepColor, deepR, deepG, deepB)
        GLES30.glUniform3f(wu.uShallowColor, shalR, shalG, shalB)
        GLES30.glUniform1f(wu.uFlowSpeed, flowSpeed)
        GLES30.glUniform1f(wu.uShoreZ, shoreZ)
        GLES30.glUniform1f(wu.uHasArchShadow, if (hasArchShadow) 1f else 0f)
        GLES30.glUniform1f(wu.uArchCenterX, archCenterX)
        mesh.draw()
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawCutoutSprite(
        profile: SeasonalEnvironmentProfile,
        tSec: Float,
        mesh: GlMesh?,
        texId: Int,
        pos: Vec3,
        sx: Float, sy: Float, sz: Float,
        yawDeg: Float,
        pitchDeg: Float,
        tintR: Float, tintG: Float, tintB: Float,
        windAmt: Float,
        alphaCutoff: Float
    ) {
        val spu = spriteU ?: return
        if (mesh == null || texId == 0) return
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(spriteProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(spu.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(spu.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform1f(spu.uTime, tSec)
        GLES30.glUniform1f(spu.uWindAmt, windAmt)
        GLES30.glUniform3f(spu.uTint, tintR, tintG, tintB)
        GLES30.glUniform3f(spu.uSunColor, profile.sunColor.r, profile.sunColor.g, profile.sunColor.b)
        GLES30.glUniform3f(spu.uAmbLow, profile.ambientLow.r, profile.ambientLow.g, profile.ambientLow.b)
        GLES30.glUniform3f(spu.uAmbHigh, profile.ambientHigh.r, profile.ambientHigh.g, profile.ambientHigh.b)
        GLES30.glUniform3f(spu.uFogColor, profile.fogColor.r, profile.fogColor.g, profile.fogColor.b)
        GLES30.glUniform1f(spu.uFogDensity, profile.fogDensity)
        GLES30.glUniform3f(spu.uCamPos, lastCamPos.x, lastCamPos.y, lastCamPos.z)
        GLES30.glUniform1f(spu.uAlphaCutoff, alphaCutoff)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(spu.uSpriteTex, 0)
        mesh.draw()
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    /**
     * Loads a pure-#FFFFFF-background cutout JPG into an RGBA texture, converting white pixels
     * smoothly into transparent alpha with slight edge defringing so zero white halo remains.
     */
    private fun loadCutoutSpriteTexture(resId: Int): Int {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return 0
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        bmp.recycle()

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val minC = minOf(r, minOf(g, b))
            val sat = maxOf(r, maxOf(g, b)) - minC
            // Pure white or near-white neutral pixels become transparent
            val alpha = if (minC > 224 && sat < 26) {
                ((248 - minC) * 10).coerceIn(0, 255)
            } else {
                255
            }
            // Defringe bright semi-transparent border pixels to avoid white outline
            val nr = if (alpha < 255 && alpha > 0) (r * 0.72f).toInt() else r
            val ng = if (alpha < 255 && alpha > 0) (g * 0.76f).toInt() else g
            val nb = if (alpha < 255 && alpha > 0) (b * 0.68f).toInt() else b
            pixels[i] = (alpha shl 24) or (nr shl 16) or (ng shl 8) or nb
        }

        val outBmp = android.graphics.Bitmap.createBitmap(pixels, w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, outBmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        outBmp.recycle()
        return texId
    }

    private fun uploadGripTexture(field: RockSurfaceField) {
        val buf = gripBuffer ?: return
        if (buf.capacity() != field.rgbaBytes.size) { initGripTexture(field); return }
        buf.position(0); buf.put(field.rgbaBytes); buf.position(0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
        GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, field.mapWidth, field.mapHeight, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
    }
}
