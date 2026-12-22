package com.example.engine3d

import android.opengl.GLES30
import com.example.model.GraphicsQuality
import com.example.model.SeasonalEnvironmentProfile
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rich outdoor 12-climate-zone × 4-season scenery renderer for Vertical Grip:
 * - Zero rectangular concrete/rock boxes anywhere: cliffs taper seamlessly into natural
 *   flanking slopes, eroded sandstone spires, pine/broadleaf hillsides, coastal coves, lakes, or rivers.
 * - Monumental Pont d'Arc 3D natural limestone arch, cave hollows, gravel beaches & summer kayaks.
 * - Modern animated Fresnel shader water (turquoise sea, boreal/alpine lakes, emerald Ardèche river).
 * - Multi-stream cascading animated waterfalls with plunge mist for Goa & Kanada.
 * - Hybrid 3D-trunk + photorealistic 2D alpha-cutout trees & 2D wildlife (ibexes, bears).
 */
object EnvironmentRenderer {

    fun clearColorFor(profile: SeasonalEnvironmentProfile) {
        GLES30.glClearColor(
            profile.fogColor.r * 0.9f,
            profile.fogColor.g * 0.9f,
            profile.fogColor.b * 0.9f,
            1f
        )
    }

    private val flankTreeOffsets = arrayOf(
        floatArrayOf(-1f, -3.4f, -0.18f, -1.6f, 1.55f),
        floatArrayOf(-1f, -6.2f, -0.14f, -3.4f, 2.05f),
        floatArrayOf(-1f, -9.2f, -0.02f, -4.8f, 2.25f),
        floatArrayOf(-1f, -6.8f, -0.06f, -6.8f, 2.10f),
        floatArrayOf(-1f, -12.0f, 0.04f, -8.2f, 2.40f),
        floatArrayOf( 1f,  3.3f, -0.18f, -1.8f, 1.60f),
        floatArrayOf( 1f,  6.0f, -0.14f, -3.6f, 2.02f),
        floatArrayOf( 1f,  9.0f, -0.02f, -5.0f, 2.30f),
        floatArrayOf( 1f,  7.0f, -0.06f, -7.1f, 2.15f),
        floatArrayOf( 1f, 11.8f,  0.04f, -8.6f, 2.38f)
    )

    data class SpriteTexBundle(
        val palmCrown: Int = 0,
        val pineBough: Int = 0,
        val broadleafCanopy: Int = 0,
        val fernShrub: Int = 0,
        val wildlifeIbex: Int = 0,
        val wildlifeBears: Int = 0
    )

    fun renderOutdoorWorld(
        profile: SeasonalEnvironmentProfile,
        quality: GraphicsQuality,
        elapsedMs: Long,
        worldWidth: Float,
        worldHeight: Float,
        drawBox: (pos: Vec3, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, rough: Float) -> Unit,
        drawSphere: (pos: Vec3, radius: Float, r: Float, g: Float, b: Float, rough: Float) -> Unit,
        drawCyl: (a: Vec3, b: Vec3, radius: Float, r: Float, g: Float, blue: Float, rough: Float) -> Unit,
        drawEllipsoid: (pos: Vec3, rx: Float, ry: Float, rz: Float, r: Float, g: Float, b: Float, rough: Float) -> Unit,
        drawCone: (pos: Vec3, rad: Float, height: Float, r: Float, g: Float, b: Float, rough: Float) -> Unit,
        drawWater: (pos: Vec3, sx: Float, sz: Float, deepR: Float, deepG: Float, deepB: Float, shalR: Float, shalG: Float, shalB: Float, waveAmp: Float, flowSpeed: Float, shoreZ: Float, hasArchShadow: Boolean, archCenterX: Float) -> Unit,
        drawSpriteCard: (texId: Int, pos: Vec3, w: Float, h: Float, yawDeg: Float, pitchDeg: Float, tintR: Float, tintG: Float, tintB: Float, windAmt: Float, alphaCutoff: Float) -> Unit,
        drawPalmFrondCard: (texId: Int, pivot: Vec3, yawDeg: Float, scale: Float, tintR: Float, tintG: Float, tintB: Float, windAmt: Float) -> Unit,
        drawPontDArc: (pos: Vec3, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, rough: Float) -> Unit,
        drawSpire: (variant: Int, pos: Vec3, sx: Float, sy: Float, sz: Float, yawDeg: Float, r: Float, g: Float, b: Float, rough: Float) -> Unit,
        drawMountains: () -> Unit,
        drawRockCliff: () -> Unit,
        textures: ProceduralTextureSet?,
        groundTexId: Int,
        plantsTexId: Int,
        beachGravelTexId: Int,
        rockTexId: Int,
        sprites: SpriteTexBundle,
        bindWorldTex: (Int, Float, Float) -> Unit,
        bindNoTex: () -> Unit
    ) {
        val cx = worldWidth * 0.5f
        val gTint = profile.groundTint
        val fCol = profile.foliageColor
        val snow = profile.snowCover
        val tSec = elapsedMs * 0.001f

        val wallTex = if (rockTexId != 0) rockTexId else textures?.rockDetail ?: 0
        val gTex = if (groundTexId != 0) groundTexId else textures?.parkGrass ?: 0
        val pTex = if (plantsTexId != 0) plantsTexId else textures?.parkGrass ?: 0
        val beachTex = if (beachGravelTexId != 0) beachGravelTexId else gTex

        val rr = 0.86f * profile.rockTempR
        val rg = 0.84f * profile.rockTempG
        val rb = 0.82f * profile.rockTempB

        // 1. Distant mountain / mesa silhouette
        drawMountains()

        // 2. Water bodies & sculpted natural earth / beaches (zero flat rectangular ground blocks!)
        when {
            profile.isRiver -> {
                val w = profile.waterTint
                drawWater(
                    Vec3(cx, 0.04f, 4.2f), 78f, 46f,
                    w.r * 0.45f, w.g * 0.58f, w.b * 0.46f,
                    w.r * 0.85f + 0.10f, w.g * 0.96f + 0.08f, w.b * 0.72f,
                    0.042f, 0.55f, 0.85f,
                    profile.hasArch, cx + 10.5f
                )
                if (beachTex != 0) bindWorldTex(beachTex, 0.42f, 0.78f)
                drawEllipsoid(Vec3(cx, -0.04f, 1.35f), worldWidth * 0.65f + 3.2f, 0.24f, 2.8f, 0.82f, 0.78f, 0.70f, 0.95f)
                if (profile.hasGravelBeach) {
                    drawEllipsoid(Vec3(cx + 12.2f, -0.08f, -11.5f), 12.0f, 0.26f, 4.4f, 0.84f, 0.80f, 0.72f, 0.96f)
                    drawEllipsoid(Vec3(-6.4f, -0.06f, -5.8f), 7.8f, 0.24f, 3.8f, 0.80f, 0.77f, 0.69f, 0.96f)
                }
                bindNoTex()
                if (profile.hasKayaks) {
                    renderKayaks(tSec, cx, drawEllipsoid, drawBox)
                }
            }
            profile.isCoastal -> {
                val w = profile.waterTint
                drawWater(
                    Vec3(cx, 0.02f, 6.4f), 82f, 48f,
                    w.r * 0.35f, w.g * 0.52f, w.b * 0.72f,
                    (w.r + 0.14f).coerceIn(0f, 1f), (w.g + 0.26f).coerceIn(0f, 1f), (w.b + 0.22f).coerceIn(0f, 1f),
                    0.075f, 0.28f, 1.05f,
                    false, 0f
                )
                // Belay stone platform & flanking natural cove shore
                if (beachTex != 0) bindWorldTex(beachTex, 0.48f, 0.72f)
                drawEllipsoid(Vec3(cx, 0.02f, 1.15f), 3.6f, 0.26f, 1.75f, gTint.r, gTint.g, gTint.b, 0.92f)
                if (profile.cragId == "goa") {
                    // Golden-laterite beach tongue sweeping from left shoreline
                    drawEllipsoid(Vec3(-5.8f, -0.06f, 1.1f), 6.4f, 0.28f, 3.4f, 0.64f, 0.38f, 0.22f, 0.94f)
                } else {
                    // Pale limestone beach shelf on left Mediterranean headland
                    drawEllipsoid(Vec3(-6.2f, -0.04f, 0.6f), 6.8f, 0.30f, 3.2f, 0.80f, 0.76f, 0.66f, 0.94f)
                }
                bindNoTex()
            }
            else -> {
                // Rolling natural ground valley floor (wide sculpted dome skirt, zero box corners)
                if (gTex != 0) bindWorldTex(gTex, 0.34f, 0.76f)
                drawEllipsoid(Vec3(cx, -1.12f, -1.2f), 52f, 1.10f, 34f, gTint.r, gTint.g, gTint.b, 0.96f)
                val trailTex = if (beachTex != 0 && (profile.cragId == "dolomiten" || profile.cragId == "arizona" || profile.cragId == "utah")) {
                    beachTex
                } else gTex
                if (trailTex != 0) bindWorldTex(trailTex, 0.52f, 0.78f)
                val tR = gTint.r * 0.85f + 0.15f * snow
                val tG = gTint.g * 0.80f + 0.18f * snow
                val tB = gTint.b * 0.72f + 0.26f * snow
                drawEllipsoid(Vec3(cx, -0.14f, 1.25f), worldWidth * 0.62f + 4.4f, 0.20f, 3.4f, tR, tG, tB, 0.98f)
                bindNoTex()

                if (profile.hasLake) {
                    val w = profile.waterTint
                    // Mountain lake / fjord cove hugging the left cliff flank
                    drawWater(
                        Vec3(-12.5f, 0.02f, -3.5f), 26f, 18f,
                        w.r * 0.36f, w.g * 0.52f, w.b * 0.68f,
                        (w.r + 0.12f).coerceIn(0f, 1f), (w.g + 0.20f).coerceIn(0f, 1f), (w.b + 0.18f).coerceIn(0f, 1f),
                        0.028f, 0.18f, -1.2f,
                        false, 0f
                    )
                    if (beachTex != 0) bindWorldTex(beachTex, 0.50f, 0.74f)
                    drawEllipsoid(Vec3(-4.2f, -0.08f, 0.4f), 4.6f, 0.22f, 2.4f, 0.66f, 0.63f, 0.56f, 0.96f)
                    bindNoTex()
                }
            }
        }

        // 3. Creative per-crag natural landscape formations (all sculpted spires, mounds & arches — NO box blocks!)
        when (profile.cragId) {
            "pfalz" -> {
                // Lush rolling forest hills left & right + mossy sandstone outcrops
                if (pTex != 0) bindWorldTex(pTex, 0.28f, 0.76f)
                drawEllipsoid(Vec3(-9.8f, -0.10f, -4.5f), 11.2f, 3.6f, 6.8f, fCol.r * 0.72f, fCol.g * 0.78f, fCol.b * 0.65f, 0.95f)
                drawEllipsoid(Vec3(worldWidth + 10.2f, -0.05f, -5.0f), 11.8f, 3.9f, 7.2f, fCol.r * 0.68f, fCol.g * 0.75f, fCol.b * 0.62f, 0.95f)
                if (wallTex != 0) bindWorldTex(wallTex, 0.34f, 0.72f)
                drawSpire(2, Vec3(-5.8f, -0.2f, -2.6f), 2.8f, 4.6f, 2.2f, 22f, rr * 0.90f, rg * 0.80f, rb * 0.72f, 0.94f)
                drawSpire(2, Vec3(worldWidth + 6.4f, -0.2f, -3.1f), 3.1f, 4.1f, 2.4f, -35f, rr * 0.88f, rg * 0.78f, rb * 0.70f, 0.94f)
            }
            "elbsandstein" -> {
                // Iconic towering eroded sandstone Tafelberg needles rising through valley mist
                if (wallTex != 0) bindWorldTex(wallTex, 0.24f, 0.78f)
                drawSpire(0, Vec3(-9.4f, -0.2f, -6.8f), 2.4f, 10.8f, 2.2f, 18f, rr * 0.95f, rg * 0.90f, rb * 0.78f, 0.94f)
                drawSpire(0, Vec3(worldWidth + 8.8f, -0.2f, -6.2f), 2.8f, 9.6f, 2.5f, -26f, rr * 0.92f, rg * 0.87f, rb * 0.76f, 0.94f)
                drawSpire(2, Vec3(worldWidth + 14.5f, -0.2f, -10.5f), 4.6f, 8.2f, 3.8f, 12f, rr * 0.82f, rg * 0.80f, rb * 0.74f, 0.95f)
            }
            "mittelmeer" -> {
                // Sun-bleached karst headland on left plunging steeply into coastal sea right
                if (wallTex != 0) bindWorldTex(wallTex, 0.28f, 0.74f)
                drawSpire(2, Vec3(-7.4f, -0.2f, -3.2f), 4.2f, 5.8f, 3.4f, 14f, rr * 0.98f, rg * 0.96f, rb * 0.90f, 0.93f)
                drawEllipsoid(Vec3(-11.2f, 0.4f, -7.8f), 7.5f, 3.6f, 5.5f, rr * 0.92f, rg * 0.90f, rb * 0.84f, 0.94f)
                // Low sea stack emerging from surf on the far right
                drawSpire(1, Vec3(worldWidth + 8.2f, -0.3f, 0.8f), 1.6f, 2.9f, 1.4f, -40f, rr * 0.90f, rg * 0.88f, rb * 0.84f, 0.92f)
            }
            "goa" -> {
                // Red laterite jungle outcrop framing the roaring monsoon waterfall on the right
                if (wallTex != 0) bindWorldTex(wallTex, 0.30f, 0.76f)
                drawSpire(2, Vec3(worldWidth + 6.8f, -0.2f, -2.4f), 3.6f, 7.2f, 2.8f, -18f, 0.72f * profile.rockTempR, 0.40f * profile.rockTempG, 0.26f * profile.rockTempB, 0.92f)
                drawSpire(0, Vec3(-8.2f, -0.2f, -4.8f), 3.2f, 4.4f, 2.6f, 28f, 0.68f * profile.rockTempR, 0.38f * profile.rockTempG, 0.24f * profile.rockTempB, 0.94f)
            }
            "ardeche" -> {
                // Monumental Pont d'Arc 3D limestone arch bridging the gorge on the right + steep sculpted abutment
                val archCenter = Vec3(cx + 10.5f, -0.1f, -3.2f)
                if (wallTex != 0) bindWorldTex(wallTex, 0.24f, 0.76f)
                drawPontDArc(archCenter, 11.8f, 12.6f, 7.2f, rr * 0.98f, rg * 0.96f, rb * 0.93f, 0.94f)
                drawSpire(2, Vec3(cx + 21.2f, -0.4f, -3.6f), 5.2f, 13.8f, 4.2f, -15f, rr * 0.92f, rg * 0.90f, rb * 0.88f, 0.94f)
                drawSpire(2, Vec3(-8.8f, -0.3f, -5.2f), 4.4f, 5.4f, 3.4f, 24f, rr * 0.90f, rg * 0.88f, rb * 0.86f, 0.95f)
                bindNoTex()
                if (profile.hasCave) {
                    drawEllipsoid(Vec3(cx + 18.4f, 7.8f, -0.65f), 0.95f, 1.40f, 0.50f, 0.08f, 0.07f, 0.07f, 0.98f)
                    drawEllipsoid(Vec3(cx + 4.4f, 1.2f, -1.6f), 1.45f, 1.20f, 0.95f, 0.09f, 0.08f, 0.08f, 0.98f)
                }
                if (pTex != 0) bindWorldTex(pTex, 0.26f, 0.74f)
                drawEllipsoid(Vec3(cx + 9.8f, 0.9f, -18.5f), 16.5f, 5.4f, 7.2f, fCol.r * 0.96f, fCol.g * 1.02f, fCol.b * 0.88f, 0.95f)
            }
            "arizona" -> {
                // Iconic crimson Sonoran hoodoo spires & stratified desert canyon buttes
                if (wallTex != 0) bindWorldTex(wallTex, 0.24f, 0.78f)
                drawSpire(0, Vec3(-9.6f, -0.2f, -8.5f), 2.8f, 9.8f, 2.4f, 15f, 0.84f * profile.rockTempR, 0.43f * profile.rockTempG, 0.28f * profile.rockTempB, 0.94f)
                drawSpire(0, Vec3(worldWidth + 9.2f, -0.2f, -8.8f), 2.5f, 11.4f, 2.2f, -32f, 0.86f * profile.rockTempR, 0.45f * profile.rockTempG, 0.29f * profile.rockTempB, 0.94f)
                drawSpire(2, Vec3(worldWidth + 15.2f, -0.2f, -13.0f), 5.4f, 8.6f, 4.0f, 42f, 0.78f * profile.rockTempR, 0.40f * profile.rockTempG, 0.27f * profile.rockTempB, 0.95f)
            }
            "russland" -> {
                // Stepped basalt slope dropping to boreal lake left + mossy taiga hill right for bears
                if (wallTex != 0) bindWorldTex(wallTex, 0.28f, 0.74f)
                drawSpire(2, Vec3(worldWidth + 8.6f, -0.2f, -5.6f), 4.2f, 6.2f, 3.2f, -20f, rr * 0.76f, rg * 0.78f, rb * 0.82f, 0.94f)
                if (pTex != 0) bindWorldTex(pTex, 0.30f, 0.76f)
                drawEllipsoid(Vec3(worldWidth + 7.5f, -0.25f, -2.8f), 8.2f, 1.4f, 5.4f, fCol.r * 0.74f, fCol.g * 0.84f, fCol.b * 0.68f, 0.96f)
            }
            "utah" -> {
                // Warm red-ochre eroded sandstone arch spanning left canyon + Moab desert towers right!
                if (wallTex != 0) bindWorldTex(wallTex, 0.24f, 0.78f)
                drawPontDArc(Vec3(-9.2f, -0.2f, -6.2f), 8.2f, 8.8f, 4.8f, 0.86f * profile.rockTempR, 0.46f * profile.rockTempG, 0.29f * profile.rockTempB, 0.94f)
                drawSpire(0, Vec3(worldWidth + 8.4f, -0.2f, -7.2f), 2.4f, 10.6f, 2.2f, -24f, 0.88f * profile.rockTempR, 0.47f * profile.rockTempG, 0.30f * profile.rockTempB, 0.94f)
                drawSpire(1, Vec3(worldWidth + 13.8f, -0.2f, -11.4f), 3.4f, 12.2f, 3.0f, 18f, 0.82f * profile.rockTempR, 0.43f * profile.rockTempG, 0.28f * profile.rockTempB, 0.94f)
            }
            "dolomiten" -> {
                // Pale towering jagged Dolomite peaks behind + sculpted left ibex rock terrace
                if (wallTex != 0) bindWorldTex(wallTex, 0.25f, 0.74f)
                drawSpire(1, Vec3(-8.8f, 0.2f, -10.8f), 4.8f, 14.8f, 4.0f, 12f, 0.90f, 0.86f, 0.82f, 0.92f)
                drawSpire(1, Vec3(worldWidth + 8.2f, 0.4f, -11.4f), 5.2f, 16.4f, 4.4f, -18f, 0.92f, 0.88f, 0.84f, 0.92f)
                // Natural stepped rock shelf on left where the 2D Alpine ibexes stand
                drawSpire(2, Vec3(-4.0f, -0.2f, -1.4f), 2.6f, 4.2f, 2.2f, 30f, 0.86f, 0.83f, 0.78f, 0.94f)
            }
            "rushmore" -> {
                // Sculpted Black Hills granite domes beside pine lake
                if (wallTex != 0) bindWorldTex(wallTex, 0.28f, 0.74f)
                drawSpire(2, Vec3(worldWidth + 7.8f, -0.2f, -5.2f), 4.4f, 8.2f, 3.6f, -25f, rr * 0.90f, rg * 0.88f, rb * 0.86f, 0.94f)
                drawSpire(1, Vec3(-9.4f, -0.2f, -8.8f), 3.6f, 7.6f, 3.2f, 20f, rr * 0.88f, rg * 0.86f, rb * 0.84f, 0.94f)
            }
            "kanada" -> {
                // Granite waterfall gorge tiers right & pine-rimmed glacial lake left
                if (wallTex != 0) bindWorldTex(wallTex, 0.26f, 0.74f)
                drawSpire(2, Vec3(worldWidth + 6.4f, -0.2f, -3.2f), 3.8f, 9.8f, 3.0f, -12f, rr * 0.82f, rg * 0.84f, rb * 0.88f, 0.92f)
                drawSpire(1, Vec3(worldWidth + 11.8f, -0.2f, -7.8f), 4.6f, 12.8f, 3.8f, 24f, rr * 0.80f, rg * 0.82f, rb * 0.86f, 0.93f)
            }
            "rockies" -> {
                // High-alpine jagged granite horns receding into snowy distance + glacial tarn lake left
                if (wallTex != 0) bindWorldTex(wallTex, 0.26f, 0.74f)
                drawSpire(1, Vec3(-9.6f, -0.2f, -11.2f), 4.8f, 14.5f, 4.0f, 16f, 0.84f, 0.86f, 0.90f, 0.92f)
                drawSpire(1, Vec3(worldWidth + 8.8f, -0.2f, -10.2f), 5.0f, 15.6f, 4.2f, -22f, 0.86f, 0.88f, 0.92f, 0.92f)
                drawSpire(2, Vec3(worldWidth + 5.2f, -0.2f, -3.6f), 3.2f, 6.8f, 2.8f, 35f, 0.80f, 0.82f, 0.86f, 0.94f)
            }
        }
        bindNoTex()

        // 4. Rolling low flank terrain hills (ground skirts)
        if (!profile.isCoastal && !profile.isRiver) {
            if (pTex != 0) bindWorldTex(pTex, 0.30f, 0.78f)
            val hillR = gTint.r * (1f - snow * 0.7f) + 0.88f * snow * 0.7f
            val hillG = gTint.g * (1f - snow * 0.7f) + 0.91f * snow * 0.7f
            val hillB = gTint.b * (1f - snow * 0.7f) + 0.96f * snow * 0.7f
            if (!profile.hasLake) {
                drawEllipsoid(Vec3(-11.4f, -0.45f, -6.2f), 11.2f, 2.4f, 6.4f, hillR, hillG, hillB, 0.96f)
            }
            drawEllipsoid(Vec3(worldWidth + 11.6f, -0.40f, -6.8f), 11.8f, 2.6f, 6.8f, hillR * 0.96f, hillG * 0.97f, hillB, 0.96f)
            bindNoTex()
        }

        // 5. Multi-stream cascading animated waterfall + plunge pool for Goa & Kanada
        if (profile.hasWaterfall) {
            val fallX = worldWidth + 3.4f
            val anim = (elapsedMs % 1600L) / 1600f
            val fallDrop = worldHeight * 0.92f
            // Shimmering plunge pool below waterfall
            drawWater(
                Vec3(fallX, 0.04f, -0.2f), 6.2f, 4.4f,
                0.10f, 0.44f, 0.56f,
                0.38f, 0.78f, 0.86f,
                0.065f, 0.42f, 0.4f,
                false, 0f
            )
            // Organic cylindrical water ribbons + animated frothy foam mist
            for (stream in 0 until 3) {
                val sxOff = (stream - 1) * 0.36f
                val pulse = sin(anim * 6.283f + stream * 1.9f)
                val rad = (0.24f - stream * 0.04f + pulse * 0.025f).coerceAtLeast(0.10f)
                drawCyl(
                    Vec3(fallX + sxOff, fallDrop, -0.75f + stream * 0.08f),
                    Vec3(fallX + sxOff * 1.15f, 0.12f, -0.25f + stream * 0.10f),
                    rad, 0.78f + stream * 0.05f, 0.92f, 0.98f, 0.18f
                )
            }
            for (m in 0 until 4) {
                val ph = anim * 6.283f + m * 1.57f
                drawSphere(
                    Vec3(fallX + (m - 1.5f) * 0.38f, 0.28f + sin(ph) * 0.12f, 0.10f + cos(ph) * 0.18f),
                    0.58f + (m % 2) * 0.24f, 0.92f, 0.96f, 1.0f, 0.76f
                )
            }
        }

        // 6. Natural base boulders & talus scree
        if (wallTex != 0) bindWorldTex(wallTex, 0.55f, 0.58f)
        drawEllipsoid(Vec3(-2.35f, 0.14f, 0.95f), 1.35f, 0.58f, 0.92f, 0.54f * profile.rockTempR, 0.52f * profile.rockTempG, 0.49f * profile.rockTempB, 0.95f)
        drawEllipsoid(Vec3(worldWidth + 2.15f, 0.16f, 0.88f), 1.48f, 0.64f, 0.96f, 0.52f * profile.rockTempR, 0.50f * profile.rockTempG, 0.47f * profile.rockTempB, 0.95f)
        bindNoTex()

        // 7. Climber's base gear (crash pad, rope bag, coiled rope)
        textures?.let { bindWorldTex(it.hallMat, 0.72f, 0.52f) }
        drawBox(Vec3(cx, -0.02f, 1.18f), 2.35f, 0.20f, 1.42f, 0.18f, 0.25f, 0.30f, 0.92f)
        bindNoTex()
        drawBox(Vec3(cx, 0.085f, 1.18f), 0.04f, 0.02f, 1.40f, 0.95f, 0.64f, 0.20f, 0.85f)
        drawEllipsoid(Vec3(cx + 1.68f, 0.16f, 1.16f), 0.20f, 0.26f, 0.15f, 0.78f, 0.30f, 0.18f, 0.88f)
        drawEllipsoid(Vec3(cx + 1.34f, -0.03f, 1.30f), 0.18f, 0.06f, 0.17f, 0.94f, 0.58f, 0.22f, 0.80f)

        // 8. Hybrid 3D-trunk + photorealistic 2D alpha-cutout trees & shrubs
        val maxTrees = (flankTreeOffsets.size * quality.treeDensity.coerceAtLeast(0.3f)).toInt().coerceIn(4, flankTreeOffsets.size)
        for (i in 0 until maxTrees) {
            val t = flankTreeOffsets[i]
            val tx = if (t[0] > 0f) worldWidth + t[1] else t[1]
            // Avoid placing trees inside the lake water zone on lake crags
            if (profile.hasLake && t[0] < 0f && t[1] < -5.5f) continue
            drawHybridClimateTree(
                kind = profile.treeKind,
                pos = Vec3(tx, t[2], t[3]),
                scale = t[4],
                fr = fCol.r, fg = fCol.g, fb = fCol.b,
                snow = snow,
                sprites = sprites,
                yawBase = (i * 47f) % 360f,
                drawCyl = drawCyl,
                drawCone = drawCone,
                drawSpriteCard = drawSpriteCard,
                drawPalmFrondCard = drawPalmFrondCard
            )
        }
        if (sprites.fernShrub != 0) {
            for (fx in floatArrayOf(-1.8f, -3.1f, worldWidth + 1.7f, worldWidth + 3.2f)) {
                drawSpriteCard(
                    sprites.fernShrub, Vec3(fx, -0.04f, 0.75f), 1.35f, 1.05f,
                    (fx * 23f) % 40f - 20f, 0f,
                    (fCol.r * 0.95f + 0.12f).coerceIn(0f, 1f),
                    (fCol.g * 0.98f + 0.10f).coerceIn(0f, 1f),
                    (fCol.b * 0.90f + 0.08f).coerceIn(0f, 1f),
                    0.04f, 0.42f
                )
            }
        }

        // 9. Photorealistic 2D Wildlife Cutouts (Alpine ibexes in Dolomiten, bear family in Russland)
        when (profile.wildlifeKind) {
            "ibex" -> if (sprites.wildlifeIbex != 0) {
                drawSpriteCard(
                    sprites.wildlifeIbex, Vec3(-3.8f, 3.85f, -0.8f), 1.95f, 1.35f,
                    12f, 0f, 1.0f, 0.98f, 0.95f, 0.0f, 0.45f
                )
            }
            "bears" -> if (sprites.wildlifeBears != 0) {
                drawSpriteCard(
                    sprites.wildlifeBears, Vec3(worldWidth + 4.8f, -0.08f, -2.0f), 2.85f, 1.75f,
                    -14f, 0f, 1.0f, 0.97f, 0.92f, 0.0f, 0.45f
                )
            }
        }

        // 10. Render main sculpted cliff face (with wide tapering flanks & undulating summits)
        drawRockCliff()

        // 11. Live seasonal weather particles
        renderWeatherParticles(profile, quality, elapsedMs, cx, worldWidth, worldHeight, drawBox, drawSphere)
    }

    private fun renderKayaks(
        tSec: Float,
        cx: Float,
        drawEllipsoid: (Vec3, Float, Float, Float, Float, Float, Float, Float) -> Unit,
        drawBox: (Vec3, Float, Float, Float, Float, Float, Float, Float) -> Unit
    ) {
        val driftA = sin(tSec * 0.16f) * 2.2f
        val driftB = cos(tSec * 0.12f) * 1.8f
        drawEllipsoid(Vec3(cx + 8.5f + driftA, 0.12f, 4.4f), 0.72f, 0.12f, 0.22f, 0.94f, 0.34f, 0.16f, 0.36f)
        drawBox(Vec3(cx + 8.5f + driftA, 0.24f, 4.4f), 0.18f, 0.22f, 0.18f, 0.18f, 0.42f, 0.78f, 0.75f)
        drawEllipsoid(Vec3(cx + 12.8f + driftB, 0.12f, -3.8f), 0.68f, 0.12f, 0.21f, 0.95f, 0.78f, 0.18f, 0.38f)
        drawBox(Vec3(cx + 12.8f + driftB, 0.24f, -3.8f), 0.18f, 0.22f, 0.18f, 0.88f, 0.26f, 0.22f, 0.75f)
    }

    private fun drawHybridClimateTree(
        kind: String,
        pos: Vec3,
        scale: Float,
        fr: Float, fg: Float, fb: Float,
        snow: Float,
        sprites: SpriteTexBundle,
        yawBase: Float,
        drawCyl: (Vec3, Vec3, Float, Float, Float, Float, Float) -> Unit,
        drawCone: (Vec3, Float, Float, Float, Float, Float, Float) -> Unit,
        drawSpriteCard: (Int, Vec3, Float, Float, Float, Float, Float, Float, Float, Float, Float) -> Unit,
        drawPalmFrondCard: (Int, Vec3, Float, Float, Float, Float, Float, Float) -> Unit
    ) {
        val sr = (fr * (1f - snow * 0.45f) + 0.92f * snow * 0.45f).coerceIn(0f, 1.15f)
        val sg = (fg * (1f - snow * 0.45f) + 0.94f * snow * 0.45f).coerceIn(0f, 1.15f)
        val sb = (fb * (1f - snow * 0.45f) + 0.98f * snow * 0.45f).coerceIn(0f, 1.15f)
        when (kind) {
            "cactus" -> {
                drawCyl(pos, pos + Vec3(0f, 1.75f * scale, 0f), 0.12f * scale, 0.24f, 0.44f, 0.22f, 0.92f)
                drawCyl(pos + Vec3(-0.32f * scale, 0.88f * scale, 0f), pos + Vec3(0f, 0.74f * scale, 0f), 0.085f * scale, 0.24f, 0.44f, 0.22f, 0.92f)
                drawCyl(pos + Vec3(-0.32f * scale, 0.88f * scale, 0f), pos + Vec3(-0.32f * scale, 1.38f * scale, 0f), 0.085f * scale, 0.24f, 0.44f, 0.22f, 0.92f)
                drawCyl(pos + Vec3(0.30f * scale, 1.02f * scale, 0f), pos + Vec3(0f, 0.88f * scale, 0f), 0.08f * scale, 0.24f, 0.44f, 0.22f, 0.92f)
                drawCyl(pos + Vec3(0.30f * scale, 1.02f * scale, 0f), pos + Vec3(0.30f * scale, 1.54f * scale, 0f), 0.08f * scale, 0.24f, 0.44f, 0.22f, 0.92f)
            }
            "palm" -> {
                val p0 = pos
                val p1 = pos + Vec3(0.16f * scale, 0.85f * scale, 0.08f * scale)
                val p2 = pos + Vec3(0.34f * scale, 1.72f * scale, 0.12f * scale)
                val top = pos + Vec3(0.46f * scale, 2.55f * scale, 0.10f * scale)
                drawCyl(p0, p1, 0.115f * scale, 0.46f, 0.35f, 0.24f, 0.90f)
                drawCyl(p1, p2, 0.092f * scale, 0.48f, 0.37f, 0.25f, 0.90f)
                drawCyl(p2, top, 0.072f * scale, 0.50f, 0.39f, 0.26f, 0.88f)
                if (sprites.palmCrown != 0) {
                    for (f in 0 until 8) {
                        val yaw = yawBase + f * 45f
                        drawPalmFrondCard(
                            sprites.palmCrown, top, yaw, scale * (0.94f + (f % 2) * 0.16f),
                            0.85f + fr * 0.25f, 0.96f + fg * 0.14f, 0.80f + fb * 0.15f, 0.035f
                        )
                    }
                }
            }
            "birch" -> {
                drawCyl(pos, pos + Vec3(0f, 2.35f * scale, 0f), 0.075f * scale, 0.84f, 0.82f, 0.78f, 0.86f)
                if (sprites.broadleafCanopy != 0) {
                    drawSpriteCard(sprites.broadleafCanopy, pos + Vec3(0f, 1.25f * scale, 0f), 2.15f * scale, 2.15f * scale, yawBase, 0f, sr + 0.18f, sg + 0.18f, sb + 0.14f, 0.055f, 0.42f)
                    drawSpriteCard(sprites.broadleafCanopy, pos + Vec3(0f, 1.25f * scale, 0f), 2.05f * scale, 2.05f * scale, yawBase + 75f, 0f, sr + 0.14f, sg + 0.14f, sb + 0.10f, 0.055f, 0.42f)
                }
            }
            "broadleaf", "holm_oak" -> {
                drawCyl(pos, pos + Vec3(0f, 1.65f * scale, 0f), 0.105f * scale, 0.36f, 0.27f, 0.19f, 0.94f)
                if (sprites.broadleafCanopy != 0) {
                    val w = if (kind == "holm_oak") 2.55f * scale else 2.35f * scale
                    val h = if (kind == "holm_oak") 2.05f * scale else 2.30f * scale
                    val tr = (0.35f + sr * 0.95f).coerceIn(0f, 1.2f)
                    val tg = (0.35f + sg * 0.95f).coerceIn(0f, 1.2f)
                    val tb = (0.32f + sb * 0.85f).coerceIn(0f, 1.2f)
                    drawSpriteCard(sprites.broadleafCanopy, pos + Vec3(0f, 1.05f * scale, 0f), w, h, yawBase, 0f, tr, tg, tb, 0.048f, 0.42f)
                    drawSpriteCard(sprites.broadleafCanopy, pos + Vec3(0f, 1.05f * scale, 0f), w * 0.92f, h * 0.95f, yawBase + 82f, 0f, tr * 0.92f, tg * 0.95f, tb * 0.92f, 0.048f, 0.42f)
                }
            }
            else -> {
                drawCyl(pos, pos + Vec3(0f, 1.45f * scale, 0f), 0.095f * scale, 0.34f, 0.24f, 0.17f, 0.94f)
                if (sprites.pineBough != 0) {
                    val tr = (0.42f + sr * 0.88f).coerceIn(0f, 1.25f)
                    val tg = (0.42f + sg * 0.88f).coerceIn(0f, 1.25f)
                    val tb = (0.42f + sb * 0.84f).coerceIn(0f, 1.25f)
                    drawSpriteCard(sprites.pineBough, pos + Vec3(0f, 0.55f * scale, 0f), 2.15f * scale, 3.05f * scale, yawBase, 0f, tr, tg, tb, 0.032f, 0.42f)
                    drawSpriteCard(sprites.pineBough, pos + Vec3(0f, 0.55f * scale, 0f), 2.05f * scale, 2.95f * scale, yawBase + 86f, 0f, tr * 0.94f, tg * 0.96f, tb * 0.96f, 0.032f, 0.42f)
                } else {
                    drawCone(pos + Vec3(0f, 0.95f * scale, 0f), 0.88f * scale, 1.25f * scale, sr, sg, sb, 0.94f)
                }
            }
        }
    }

    private fun renderWeatherParticles(
        profile: SeasonalEnvironmentProfile,
        quality: GraphicsQuality,
        elapsedMs: Long,
        cx: Float,
        worldWidth: Float,
        worldHeight: Float,
        drawBox: (Vec3, Float, Float, Float, Float, Float, Float, Float) -> Unit,
        drawSphere: (Vec3, Float, Float, Float, Float, Float) -> Unit
    ) {
        val t = elapsedMs * 0.001f
        val mult = quality.particleMultiplier
        val maxSpan = worldWidth + 10f
        val topH = worldHeight + 3.5f

        if (profile.snowIntensity > 0.05f) {
            val count = (34 * profile.snowIntensity * mult).toInt().coerceIn(0, 60)
            for (i in 0 until count) {
                val seed = i * 1.73f
                val px = (cx - maxSpan * 0.5f) + (((seed * 7.3f + sin(t * 0.9f + seed) * 0.8f) % maxSpan + maxSpan) % maxSpan)
                val py = topH - (((t * (0.95f + (i % 4) * 0.22f) + seed * 3.1f) % (topH + 1f)))
                val pz = 0.8f + (i % 5) * 0.65f
                drawSphere(Vec3(px, py, pz), 0.036f, 0.94f, 0.97f, 1.0f, 0.70f)
            }
        }
        if (profile.rainIntensity > 0.05f) {
            val count = (38 * profile.rainIntensity * mult).toInt().coerceIn(0, 64)
            for (i in 0 until count) {
                val seed = i * 2.11f
                val px = (cx - maxSpan * 0.5f) + (((seed * 9.1f) % maxSpan + maxSpan) % maxSpan)
                val py = topH - (((t * 7.5f + seed * 4.3f) % (topH + 1f)))
                val pz = 0.9f + (i % 4) * 0.75f
                drawBox(Vec3(px, py, pz), 0.012f, 0.34f, 0.012f, 0.78f, 0.88f, 0.96f, 0.20f)
            }
        }
        if (profile.leafIntensity > 0.05f) {
            val count = (18 * profile.leafIntensity * mult).toInt().coerceIn(0, 32)
            for (i in 0 until count) {
                val seed = i * 2.71f
                val px = (cx - maxSpan * 0.5f) + (((seed * 8.4f + t * 0.65f + sin(t * 1.8f + seed) * 0.6f) % maxSpan + maxSpan) % maxSpan)
                val py = topH - (((t * 0.75f + seed * 2.9f) % (topH + 1f)))
                val pz = 1.0f + (i % 4) * 0.55f
                val isGold = i % 2 == 0
                drawBox(Vec3(px, py, pz), 0.07f, 0.02f, 0.045f, if (isGold) 0.90f else 0.78f, if (isGold) 0.62f else 0.30f, 0.14f, 0.85f)
            }
        }
        if (profile.dustIntensity > 0.05f) {
            val count = (16 * profile.dustIntensity * mult).toInt().coerceIn(0, 26)
            for (i in 0 until count) {
                val seed = i * 3.17f
                val px = (cx - maxSpan * 0.5f) + (((seed * 10.5f + t * 1.2f) % maxSpan + maxSpan) % maxSpan)
                val py = 0.5f + (i % 6) * (worldHeight * 0.15f) + sin(t * 0.8f + seed) * 0.4f
                val pz = 1.1f + (i % 3) * 0.8f
                drawSphere(Vec3(px, py, pz), 0.032f, 0.88f, 0.74f, 0.54f, 0.95f)
            }
        }
    }
}
