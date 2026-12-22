package com.example.engine3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.R
import com.example.model.CharacterVisualProfile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * Generates crisp 256x256 stylized 3D character bust portraits directly from the new
 * OpenGL ES 3.0 Skinned Stylized-PBR pipeline using an offscreen EGL14 PBuffer context.
 * Cached by (characterId, visualHash) in filesDir/portraits/.
 */
class PortraitCacheManager(private val context: Context) {

    private val portraitsDir: File by lazy {
        File(context.filesDir, "portraits").apply { mkdirs() }
    }
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "vg-portrait-gl").apply { isDaemon = true }
    }
    private val glDispatcher: CoroutineDispatcher = executor.asCoroutineDispatcher()

    private var session: OffscreenPortraitSession? = null
    @Volatile
    private var disposed = false

    private val _portraits = MutableStateFlow<Map<String, String>>(emptyMap())
    val portraits: StateFlow<Map<String, String>> = _portraits.asStateFlow()

    suspend fun ensurePortrait(characterId: String, visual: CharacterVisualProfile) {
        if (disposed) return
        val hash = visual.visualHash()
        val fileName = "${characterId}_${hash}.png"
        val targetFile = File(portraitsDir, fileName)

        if (targetFile.exists() && targetFile.length() > 512L) {
            _portraits.value = _portraits.value + (characterId to targetFile.absolutePath)
            return
        }

        val generatedPath = withContext(glDispatcher) {
            if (disposed) return@withContext null
            if (targetFile.exists() && targetFile.length() > 512L) {
                return@withContext targetFile.absolutePath
            }
            try {
                val activeSession = session ?: OffscreenPortraitSession(context).also { session = it }
                val bmp = activeSession.renderPortrait(visual) ?: return@withContext null
                val tmpFile = File(portraitsDir, "${fileName}.tmp")
                FileOutputStream(tmpFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 96, fos)
                }
                bmp.recycle()
                if (tmpFile.exists()) {
                    portraitsDir.listFiles { _, name ->
                        name.startsWith("${characterId}_") && name.endsWith(".png") && name != fileName
                    }?.forEach { old -> old.delete() }
                    if (targetFile.exists()) targetFile.delete()
                    tmpFile.renameTo(targetFile)
                }
                if (targetFile.exists()) targetFile.absolutePath else null
            } catch (t: Throwable) {
                Log.w("PortraitCacheManager", "Offscreen portrait render skipped: ${t.message}")
                null
            }
        }

        if (generatedPath != null && !disposed) {
            _portraits.value = _portraits.value + (characterId to generatedPath)
        }
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        executor.execute {
            runCatching { session?.release() }
            session = null
        }
        executor.shutdown()
    }
}

private class OffscreenPortraitSession(private val context: Context) {

    private val size = 256
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var charSkinnedProgram = 0
    private var skyProgram = 0
    private var skyVao = 0
    private var charU: SkinnedCharUniforms? = null

    private var uSkyTop = -1
    private var uSkyHorizon = -1
    private var uSunScreenPos = -1
    private var uCloudCoverage = -1

    private val stylizedChar = StylizedCharacterRenderer()
    private var texClothingId = 0
    private var texSkinId = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private val pixelBuf: ByteBuffer = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder())

    init {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "EGL_NO_DISPLAY" }
        val ver = IntArray(2)
        check(EGL14.eglInitialize(eglDisplay, ver, 0, ver, 1)) { "eglInitialize failed" }

        val configAttribs = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        check(EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) && numConfigs[0] > 0) {
            "eglChooseConfig failed"
        }
        val config = configs[0]!!

        val ctxAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
            EGL14.EGL_NONE
        )
        eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        check(eglContext != EGL14.EGL_NO_CONTEXT) { "eglCreateContext failed" }

        val pbufAttribs = intArrayOf(
            EGL14.EGL_WIDTH, size,
            EGL14.EGL_HEIGHT, size,
            EGL14.EGL_NONE
        )
        eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, config, pbufAttribs, 0)
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface failed" }
        check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) { "eglMakeCurrent failed" }

        GLES30.glViewport(0, 0, size, size)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        skyProgram = ClimbingShaders.linkProgram(ClimbingShaders.SKY_VERTEX, ClimbingShaders.SKY_FRAGMENT)
        charSkinnedProgram = ClimbingShaders.linkProgram(ClimbingShaders.CHAR_SKINNED_VERTEX, ClimbingShaders.CHAR_SKINNED_FRAGMENT)
        charU = SkinnedCharUniforms(charSkinnedProgram)

        uSkyTop = GLES30.glGetUniformLocation(skyProgram, "uSkyTop")
        uSkyHorizon = GLES30.glGetUniformLocation(skyProgram, "uSkyHorizon")
        uSunScreenPos = GLES30.glGetUniformLocation(skyProgram, "uSunScreenPos")
        uCloudCoverage = GLES30.glGetUniformLocation(skyProgram, "uCloudCoverage")

        val vaos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        skyVao = vaos[0]

        texClothingId = loadTexture(R.drawable.tex_fabric_weave)
        texSkinId = loadTexture(R.drawable.tex_skin_photo)
    }

    fun renderPortrait(visual: CharacterVisualProfile): Bitmap? {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE) return null
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return null

        val cu = charU ?: return null
        val hs = visual.heightScale.coerceIn(0.82f, 1.18f)

        val accentHex = visual.appearance.accentHex
        val ar = ((accentHex ushr 16) and 0xFF) / 255f
        val ag = ((accentHex ushr 8) and 0xFF) / 255f
        val ab = (accentHex and 0xFF) / 255f

        val topR = (0.09f + ar * 0.16f).coerceIn(0f, 1f)
        val topG = (0.12f + ag * 0.16f).coerceIn(0f, 1f)
        val topB = (0.17f + ab * 0.20f).coerceIn(0f, 1f)
        val horR = (0.20f + ar * 0.38f).coerceIn(0f, 1f)
        val horG = (0.23f + ag * 0.36f).coerceIn(0f, 1f)
        val horB = (0.28f + ab * 0.36f).coerceIn(0f, 1f)

        GLES30.glClearColor(topR, topG, topB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Studio radial backdrop gradient matching character accent
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniform3f(uSkyTop, topR, topG, topB)
        GLES30.glUniform3f(uSkyHorizon, horR, horG, horB)
        GLES30.glUniform2f(uSunScreenPos, 0.22f, 0.78f)
        GLES30.glUniform1f(uCloudCoverage, 0.04f)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // 2. 3/4 portrait studio camera framed tightly on sculpted head, hair & shoulders
        val camPos = Vec3(0.28f, 1.56f * hs, 1.06f)
        val target = Vec3(0.0f, 1.54f * hs, 0.02f)
        Matrix.perspectiveM(projMatrix, 0, 28f, 1f, 0.2f, 12f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, target.x, target.y, target.z, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        stylizedChar.renderPortraitBust(
            program = charSkinnedProgram,
            cu = cu,
            vpMatrix = vpMatrix,
            camPos = camPos,
            sunDir = Vec3(-0.48f, 0.62f, 0.64f).normalized(),
            sunCol = Triple(1.48f, 1.38f, 1.24f),
            ambLow = Triple(0.32f, 0.34f, 0.40f),
            ambHigh = Triple(0.58f, 0.66f, 0.80f),
            fogCol = Triple(topR, topG, topB),
            texSkinId = texSkinId,
            texClothingId = texClothingId,
            visual = visual
        )

        GLES30.glFinish()
        pixelBuf.position(0)
        GLES30.glReadPixels(0, 0, size, size, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixelBuf)
        pixelBuf.position(0)

        val raw = ByteArray(size * size * 4)
        pixelBuf.get(raw)
        val argb = IntArray(size * size)
        for (y in 0 until size) {
            val srcRow = y * size * 4
            val dstRow = (size - 1 - y) * size
            for (x in 0 until size) {
                val p = srcRow + x * 4
                val r = raw[p].toInt() and 0xFF
                val g = raw[p + 1].toInt() and 0xFF
                val b = raw[p + 2].toInt() and 0xFF
                val a = raw[p + 3].toInt() and 0xFF
                argb[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(argb, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun loadTexture(resId: Int): Int {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.RGB_565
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

    fun release() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
            stylizedChar.release()
            if (skyVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(skyVao), 0)
            if (texClothingId != 0 || texSkinId != 0) GLES30.glDeleteTextures(2, intArrayOf(texClothingId, texSkinId), 0)
            if (charSkinnedProgram != 0) GLES30.glDeleteProgram(charSkinnedProgram)
            if (skyProgram != 0) GLES30.glDeleteProgram(skyProgram)
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }
}
