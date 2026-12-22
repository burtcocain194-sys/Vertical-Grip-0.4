package com.example.engine3d

import com.example.model.CharacterAppearance
import com.example.model.CharacterVisualProfile
import com.example.model.GlassesStyle
import com.example.model.HairStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class SkinnedCharacterData(
    val bodyMesh: SkinnedMeshData,
    val rig: RigJoints
)

/**
 * Unified procedural Pixar-style character mesh generator:
 * - Continuous 20-bone skinned body, clothing cuts, climbing shoes & streamlined gear
 * - Sculpted head manifold with recessed eye sockets, animated blinking eyelids, eyeballs,
 *   nose, Cupid's-bow lips, smile/effort expression deltas, ears, brows & goatee
 * - Layered sculpted hairstyles (no helmets, no floating sphere blobs) & curved glasses
 */
object CharacterMeshBuilders {

    fun buildSkinnedCharacter(visual: CharacterVisualProfile): SkinnedCharacterData {
        val rig = RigJoints.forVisual(visual)
        val acc = SkinnedMeshAccumulator(initialVertCap = 5200)

        // 1. Continuous anatomical body, clothing, hands, climbing shoes & streamlined harness
        SculptedBodyBuilder.appendBodyClothingAndGear(acc, visual, rig)

        // 2. Sculpted Pixar-style head, recessed eye sockets, eyelids, lips, eyeballs, brows, ears
        appendSculptedHeadAndFace(acc, visual, rig)

        // 3. Layered sculpted hairstyle (NO helmets!)
        appendSculptedHair(acc, visual.appearance, rig)

        // 4. Curved 3D eyeglasses / sunglasses (if selected)
        appendEyeglasses(acc, visual.appearance, rig)

        return SkinnedCharacterData(acc.build(), rig)
    }

    /** Close-up skinned climbing hand used when clipping quickdraws in FPV. */
    fun buildClipHandSkinnedMesh(isLeft: Boolean, app: CharacterAppearance): SkinnedMeshData {
        val acc = SkinnedMeshAccumulator(initialVertCap = 640)
        val start = acc.vertexCount()
        SculptedBodyBuilder.appendHandAtWrist(
            acc = acc,
            wrist = Vec3(0f, -0.04f, 0f),
            forearmDir = Vec3(0f, 1f, 0.08f).normalized(),
            isLeft = isLeft,
            hs = 1.08f,
            handBone = SkinnedBones.PELVIS,
            skR = app.skinR, skG = app.skinG, skB = app.skinB,
            isClipping = true
        )
        acc.recomputeSmoothNormals(start, acc.vertexCount())
        return acc.build()
    }

    private fun appendSculptedHeadAndFace(
        acc: SkinnedMeshAccumulator,
        visual: CharacterVisualProfile,
        rig: RigJoints
    ) {
        val app = visual.appearance
        val hs = rig.heightScale
        val isFem = app.isFemale
        val m = (0.96f + (visual.lifeStage.headScale - 1f) * 0.65f) * (hs * 0.85f + 0.15f)
        val hc = rig.headCenter
        val skR = app.skinR; val skG = app.skinG; val skB = app.skinB
        val hR = app.hairR; val hG = app.hairG; val hB = app.hairB

        val headStart = acc.vertexCount()
        val uSlices = 52
        val vStacks = 36

        val eyeX = 0.0335f * m
        val eyeY = 0.014f * m
        val eyeZ = 0.082f * m
        val eyeRadius = 0.0168f * m

        // Sculpted head + facial manifold (v = 0 at neck collar -> v = 1 at crown dome)
        for (iv in 0..vStacks) {
            val v = iv.toFloat() / vStacks
            val theta = (v * 0.94f + 0.06f) * PI.toFloat() // 0.06*PI bottom neck .. PI crown
            // Smooth base cranial oval
            val baseY = when {
                v < 0.14f -> {
                    val t = v / 0.14f
                    (-0.140f + t * 0.038f) * m
                }
                else -> {
                    val t = (v - 0.14f) / 0.86f
                    val ang = (t - 0.5f) * PI.toFloat()
                    (sin(ang) * 0.118f + 0.018f) * m
                }
            }
            val profRad = when {
                v < 0.14f -> {
                    val t = v / 0.14f
                    0.048f + t * 0.008f
                }
                v < 0.30f -> {
                    val t = (v - 0.14f) / 0.16f
                    0.056f + sin(t * PI.toFloat() * 0.5f) * 0.034f
                }
                else -> {
                    val t = (v - 0.30f) / 0.70f
                    cos(t * PI.toFloat() * 0.495f) * 0.094f
                }
            } * m

            val b0 = if (v < 0.16f) SkinnedBones.NECK else SkinnedBones.HEAD
            val b1 = if (v < 0.16f) SkinnedBones.HEAD else SkinnedBones.NECK
            val w0 = if (v < 0.16f) (1f - v / 0.22f).coerceIn(0.45f, 0.92f) else 1f
            val w1 = 1f - w0

            for (iu in 0..uSlices) {
                // u = 0 is back (-Z), u = 0.5 is front face (+Z)
                val uFrac = iu.toFloat() / uSlices
                val azimuth = (uFrac - 0.5f) * 2f * PI.toFloat() // 0 = dead center front (+Z)
                val sx = sin(azimuth)
                val cz = cos(azimuth)

                // Cranial width & front-back depth shaping (Pixar jaw/cheekbones/cranium)
                var rx = profRad * (if (isFem) 0.96f else 1.01f)
                var rz = profRad * (if (cz > 0f) 1.06f else 1.12f)
                var y = hc.y + baseY

                // Chin taper & jaw contour on lower front third
                if (cz > 0.1f && v in 0.13f..0.36f) {
                    val jawT = 1f - abs(v - 0.23f) / 0.13f
                    val chinWidth = if (isFem) 0.76f else 0.88f
                    rx *= (1f - jawT * (1f - chinWidth) * cz * 0.55f)
                    rz += jawT * 0.015f * m * exp(-azimuth * azimuth * 2.8f)
                }
                // Warm cheekbone fullness
                if (cz > 0.2f && v in 0.34f..0.54f) {
                    val cheek = exp(-((v - 0.43f) / 0.08f).let { it * it }) * exp(-((abs(azimuth) - 0.52f) / 0.32f).let { it * it })
                    rz += 0.008f * m * cheek
                    rx += 0.005f * m * cheek
                }

                var x = sx * rx
                var z = hc.z + cz * rz
                var cR = skR; var cG = skG; var cB = skB
                var blinkDelta = Vec3(0f, 0f, 0f)
                var exprDelta = Vec3(0f, 0f, 0f)

                val lx = x - hc.x
                val ly = y - hc.y

                // Sculpted facial features ONLY on front face
                if (cz > 0.35f) {
                    // A. Orbital Eye Sockets + Upper/Lower Eyelid Folds (left & right symmetric)
                    for (side in floatArrayOf(-1f, 1f)) {
                        val dx = lx - side * eyeX
                        val dy = ly - eyeY
                        val exNorm = dx / (0.020f * m)
                        val eyNorm = dy / (0.0125f * m)
                        val dEye = sqrt(exNorm * exNorm + eyNorm * eyNorm)

                        if (dEye < 1.55f) {
                            // Smooth socket recess behind eyeball + raised upper & lower eyelid folds
                            val recess = (1f - smoothstep(0.65f, 1.25f, dEye)) * 0.020f * m
                            z -= recess

                            // Eyelid rim bulge around aperture
                            val lidRim = exp(-((dEye - 1.02f) / 0.24f).let { it * it })
                            z += lidRim * 0.0045f * m

                            // Subtle lash line tint along upper eyelid arch
                            if (dy > 0.001f * m && dEye in 0.72f..1.20f) {
                                val lash = (1f - abs(dEye - 0.96f) / 0.24f).coerceIn(0f, 1f) * 0.65f
                                cR = cR * (1f - lash) + 0.14f * lash
                                cG = cG * (1f - lash) + 0.10f * lash
                                cB = cB * (1f - lash) + 0.09f * lash
                            }
                            // Soft eye socket ambient shadow
                            val ao = (1f - smoothstep(0.6f, 1.35f, dEye)) * 0.12f
                            cR *= (1f - ao); cG *= (1f - ao * 1.15f); cB *= (1f - ao * 1.1f)

                            // Blink animation delta: upper lid closes down smoothly to lower lid
                            if (dy > 0f && dEye < 1.35f) {
                                val bFactor = (1f - smoothstep(0.85f, 1.35f, dEye))
                                blinkDelta = Vec3(0f, -0.0145f * m * bFactor, 0.002f * m * bFactor)
                            } else if (dy <= 0f && dEye < 1.20f) {
                                val bFactor = (1f - smoothstep(0.75f, 1.20f, dEye))
                                blinkDelta = Vec3(0f, 0.0032f * m * bFactor, 0.001f * m * bFactor)
                            }
                        }
                    }

                    // B. Sculpted Nasal Bridge, Rounded Tip & Subtle Nostrils
                    val nxN = lx / (0.016f * m)
                    val nyBridge = (ly - 0.004f * m) / (0.026f * m)
                    val noseBridge = exp(-(nxN * nxN * 1.6f + nyBridge * nyBridge * 0.9f))
                    val nyTip = (ly - (-0.017f * m)) / (0.013f * m)
                    val noseTip = exp(-(nxN * nxN * 1.2f + nyTip * nyTip))
                    val alarL = exp(-(((lx + 0.010f * m) / (0.007f * m)).let { it * it } + ((ly + 0.019f * m) / (0.006f * m)).let { it * it }))
                    val alarR = exp(-(((lx - 0.010f * m) / (0.007f * m)).let { it * it } + ((ly + 0.019f * m) / (0.006f * m)).let { it * it }))
                    z += (noseBridge * 0.014f + noseTip * 0.021f + (alarL + alarR) * 0.006f) * m
                    // Warm subtle under-nose shadow
                    val underNose = exp(-(((lx) / (0.013f * m)).let { it * it } + ((ly + 0.025f * m) / (0.005f * m)).let { it * it }))
                    cR *= (1f - underNose * 0.14f); cG *= (1f - underNose * 0.18f); cB *= (1f - underNose * 0.17f)

                    // C. Sculpted Lips, Cupid's Bow & Smile Expression Delta
                    val lipX = lx / (0.024f * m)
                    val lipY = (ly + 0.044f * m) / (0.009f * m)
                    if (abs(lipX) < 1.35f && abs(lipY) < 1.55f) {
                        val bow = abs(lx) / (0.012f * m)
                        val cupid = if (bow < 1f) cos(bow * PI.toFloat()) * 0.0018f * m else 0f
                        val upperLip = exp(-(lipX * lipX * 0.9f + ((ly + 0.0405f * m - cupid) / (0.0042f * m)).let { it * it }))
                        val lowerLip = exp(-(lipX * lipX * 1.1f + ((ly + 0.0485f * m) / (0.0052f * m)).let { it * it }))
                        val lipPart = exp(-(lipX * lipX * 0.85f + ((ly + 0.0445f * m) / (0.0020f * m)).let { it * it }))
                        z += (upperLip * 0.0055f + lowerLip * 0.0062f - lipPart * 0.0045f) * m

                        val lipTint = ((upperLip + lowerLip) * 0.72f).coerceIn(0f, 0.72f)
                        val tintR = if (isFem) 0.78f else 0.72f
                        val tintG = if (isFem) 0.36f else 0.40f
                        val tintB = if (isFem) 0.38f else 0.39f
                        cR = cR * (1f - lipTint * 0.55f) + (skR * 0.55f + tintR * 0.45f) * (lipTint * 0.55f)
                        cG = cG * (1f - lipTint * 0.55f) + (skG * 0.55f + tintG * 0.45f) * (lipTint * 0.55f)
                        cB = cB * (1f - lipTint * 0.55f) + (skB * 0.55f + tintB * 0.45f) * (lipTint * 0.55f)
                        // Lip parting crease shadow
                        cR *= (1f - lipPart * 0.30f); cG *= (1f - lipPart * 0.38f); cB *= (1f - lipPart * 0.36f)
                    }

                    // Smile / Effort expression delta on mouth corners & cheeks
                    val cornerDist = exp(-(((abs(lx) - 0.021f * m) / (0.011f * m)).let { it * it } + ((ly + 0.044f * m) / (0.010f * m)).let { it * it }))
                    val cheekLift = exp(-(((abs(lx) - 0.036f * m) / (0.016f * m)).let { it * it } + ((ly + 0.016f * m) / (0.014f * m)).let { it * it }))
                    val cornerOut = if (lx >= 0f) 1f else -1f
                    exprDelta = Vec3(
                        cornerOut * cornerDist * 0.0038f * m,
                        (cornerDist * 0.0062f + cheekLift * 0.0032f) * m,
                        (cheekLift * 0.0022f - cornerDist * 0.0018f) * m
                    )

                    // Subtle healthy Pixar cheek warmth & optional freckles
                    val blush = exp(-(((abs(lx) - 0.042f * m) / (0.016f * m)).let { it * it } + ((ly + 0.012f * m) / (0.011f * m)).let { it * it }))
                    cR = (cR + blush * 0.055f).coerceIn(0f, 1f)
                    cG = (cG - blush * 0.012f).coerceIn(0f, 1f)
                    cB = (cB - blush * 0.018f).coerceIn(0f, 1f)
                    if (app.hasFreckles) {
                        val freckleZone = exp(-(((abs(lx) - 0.038f * m) / (0.018f * m)).let { it * it } + ((ly + 0.010f * m) / (0.008f * m)).let { it * it }))
                        val speck = (sin(lx * 480f) * cos(ly * 520f) * 0.5f + 0.5f) * freckleZone
                        cR *= (1f - speck * 0.16f); cG *= (1f - speck * 0.24f); cB *= (1f - speck * 0.28f)
                    }
                }

                // Subtle under-chin neck ambient occlusion
                if (cz > 0.2f && v < 0.17f) {
                    val chinAo = (1f - v / 0.17f) * 0.16f
                    cR *= (1f - chinAo); cG *= (1f - chinAo * 1.15f); cB *= (1f - chinAo * 1.1f)
                }

                val n = Vec3(x - hc.x, y - hc.y, z - hc.z).normalized()
                acc.addVertex(Vec3(x, y, z), n, uFrac, v, cR, cG, cB, 0f, b0, b1, w0, w1, blinkDelta, exprDelta)
            }
        }

        val stride = uSlices + 1
        for (iv in 0 until vStacks) {
            for (iu in 0 until uSlices) {
                val a = headStart + iv * stride + iu
                val b = headStart + (iv + 1) * stride + iu
                val c = headStart + (iv + 1) * stride + iu + 1
                val d = headStart + iv * stride + iu + 1
                acc.addTri(a, d, b)
                acc.addTri(b, d, c)
            }
        }
        acc.recomputeSmoothNormals(headStart, acc.vertexCount())

        // Sculpted Ears blended onto cranium sides
        for (side in floatArrayOf(-1f, 1f)) {
            acc.addSphere(
                center = Vec3(hc.x + side * 0.088f * m, hc.y + 0.002f * m, hc.z - 0.008f * m),
                rx = 0.012f * m, ry = 0.025f * m, rz = 0.017f * m,
                r = skR * 0.96f, g = skG * 0.88f, b = skB * 0.85f,
                matId = 0f, b0 = SkinnedBones.HEAD, stacks = 6, slices = 10
            )
        }

        // Recessed Eyeballs (matId = 3f -> procedural sclera + iris + pupil + studio catchlights + gaze!)
        for (side in floatArrayOf(-1f, 1f)) {
            acc.addSphere(
                center = Vec3(hc.x + side * eyeX, hc.y + eyeY, hc.z + eyeZ),
                rx = eyeRadius, ry = eyeRadius, rz = eyeRadius * 0.95f,
                r = 0.98f, g = 0.98f, b = 0.98f,
                matId = 3f, b0 = SkinnedBones.HEAD, stacks = 10, slices = 14, uvFrontMode = true
            )
        }

        // Sculpted Eyebrow Arches hugging orbital ridge (with exprDelta brow lift/furrow)
        val browY = if (app.hasPronouncedBrow) 0.039f * m else 0.035f * m
        val browThick = if (app.hasPronouncedBrow) 0.0056f * m else 0.0040f * m
        for (side in floatArrayOf(-1f, 1f)) {
            val bPts = listOf(
                Vec3(hc.x + side * 0.014f * m, hc.y + browY - 0.002f * m, hc.z + 0.092f * m),
                Vec3(hc.x + side * 0.027f * m, hc.y + browY + 0.003f * m, hc.z + 0.093f * m),
                Vec3(hc.x + side * 0.041f * m, hc.y + browY + 0.002f * m, hc.z + 0.088f * m),
                Vec3(hc.x + side * 0.052f * m, hc.y + browY - 0.004f * m, hc.z + 0.079f * m)
            )
            val bStart = acc.vertexCount()
            acc.addSculptedTube(
                points = bPts,
                radiiX = listOf(browThick * 1.1f, browThick * 1.2f, browThick * 0.95f, browThick * 0.45f),
                radiiZ = listOf(0.0035f * m, 0.0040f * m, 0.0035f * m, 0.0020f * m),
                r = hR * 0.72f, g = hG * 0.70f, b = hB * 0.68f,
                matId = 2f,
                boneIds = List(4) { SkinnedBones.HEAD to SkinnedBones.HEAD },
                boneWeights = List(4) { 1f to 0f },
                sides = 8
            )
            // Add brow expression delta (raises inner/mid brow on smile, furrows on effort)
            val vStride = SkinnedBones.STRIDE_FLOATS
            for (vi in bStart until acc.vertexCount()) {
                acc.verts[vi * vStride + 20] = 0.0036f * m // exprDelta.y
            }
        }

        // Goatee + sculpted mustache (e.g., Gary)
        if (app.hasGoatee) {
            acc.addSphere(Vec3(hc.x, hc.y - 0.072f * m, hc.z + 0.068f * m), 0.026f * m, 0.026f * m, 0.024f * m, hR * 0.90f, hG * 0.88f, hB * 0.86f, 2f, SkinnedBones.HEAD, stacks = 6, slices = 10)
            acc.addSculptedTube(
                points = listOf(
                    Vec3(hc.x - 0.028f * m, hc.y - 0.042f * m, hc.z + 0.080f * m),
                    Vec3(hc.x, hc.y - 0.036f * m, hc.z + 0.090f * m),
                    Vec3(hc.x + 0.028f * m, hc.y - 0.042f * m, hc.z + 0.080f * m)
                ),
                radiiX = listOf(0.0045f * m, 0.0065f * m, 0.0045f * m),
                radiiZ = listOf(0.004f * m, 0.006f * m, 0.004f * m),
                r = hR * 0.88f, g = hG * 0.86f, b = hB * 0.84f,
                matId = 2f, boneIds = List(3) { SkinnedBones.HEAD to SkinnedBones.HEAD }, boneWeights = List(3) { 1f to 0f }, sides = 6
            )
        }
    }

    private fun appendSculptedHair(
        acc: SkinnedMeshAccumulator,
        app: CharacterAppearance,
        rig: RigJoints
    ) {
        val m = rig.heightScale * 0.85f + 0.15f
        val hc = rig.headCenter
        val hR = app.hairR; val hG = app.hairG; val hB = app.hairB
        val hairStart = acc.vertexCount()

        // Smooth inner scalp cap hugging skull cleanly (prevents any skin peeking through parted strands)
        fun addHairCap(yBot: Float, frontReach: Float, thickness: Float) {
            val cPts = listOf(
                Vec3(hc.x, hc.y + yBot * m, hc.z - 0.016f * m),
                Vec3(hc.x, hc.y + 0.016f * m, hc.z - 0.014f * m),
                Vec3(hc.x, hc.y + 0.062f * m, hc.z - 0.008f * m),
                Vec3(hc.x, hc.y + 0.098f * m, hc.z - 0.006f * m),
                Vec3(hc.x, hc.y + 0.124f * m, hc.z - 0.006f * m)
            )
            acc.addSculptedTube(
                points = cPts,
                radiiX = listOf(0.086f, 0.095f, 0.098f, 0.086f, 0.042f).map { (it + thickness) * m },
                radiiZ = listOf(0.092f, 0.100f, 0.104f, 0.092f, 0.046f).map { (it + thickness) * m },
                r = hR * 0.90f, g = hG * 0.90f, b = hB * 0.90f,
                matId = 2f,
                boneIds = List(5) { SkinnedBones.HEAD to SkinnedBones.HEAD },
                boneWeights = List(5) { 1f to 0f },
                sides = 18,
                colorTapering = { k, ang ->
                    // Recess cap on front face below forehead hairline
                    if (k <= 1 && sin(ang) > frontReach) Triple(hR * 0.85f, hG * 0.85f, hB * 0.85f) else Triple(hR, hG, hB)
                }
            )
            // Taper front cap vertices slightly behind forehead so scalp stays strictly behind hairline!
            val stride = SkinnedBones.STRIDE_FLOATS
            val capStart = acc.vertexCount() - (5 * 18 + 2)
            for (k in 0..2) {
                val limitZ = if (k == 0) -0.005f else if (k == 1) 0.015f else 0.055f
                for (i in 0 until 18) {
                    val vIdx = capStart + k * 18 + i
                    if (vIdx in 0 until acc.vertexCount()) {
                        val vz = acc.verts[vIdx * stride + 2] - hc.z
                        if (vz > limitZ * m) {
                            acc.verts[vIdx * stride + 2] = hc.z + limitZ * m
                        }
                    }
                }
            }
        }

        when (app.hairStyle) {
            HairStyle.SHORT_CROP -> {
                addHairCap(yBot = -0.025f, frontReach = 0.0f, thickness = 0.003f)
                // Swept-up textured Pixar quiff matching left climber in IMG_ec0e3219
                for (i in -4..4) {
                    val x = i * 0.019f * m
                    val crownLift = (1f - abs(i) / 5f) * 0.026f * m
                    val skew = if (i % 2 == 0) 0.004f * m else -0.003f * m
                    val pts = listOf(
                        Vec3(hc.x + x * 0.85f, hc.y + 0.072f * m, hc.z - 0.088f * m),
                        Vec3(hc.x + x * 0.98f + skew, hc.y + 0.128f * m + crownLift * 0.6f, hc.z - 0.020f * m),
                        Vec3(hc.x + x * 0.94f + skew * 1.3f, hc.y + 0.130f * m + crownLift, hc.z + 0.054f * m),
                        Vec3(hc.x + x * 0.82f + skew, hc.y + 0.106f * m + crownLift * 0.5f, hc.z + 0.098f * m)
                    )
                    acc.addSculptedTube(
                        points = pts,
                        radiiX = listOf(0.018f, 0.024f, 0.022f, 0.009f).map { it * m },
                        radiiZ = listOf(0.012f, 0.016f, 0.015f, 0.006f).map { it * m },
                        r = hR, g = hG, b = hB, matId = 2f,
                        boneIds = List(4) { SkinnedBones.HEAD to SkinnedBones.HEAD },
                        boneWeights = List(4) { 1f to 0f }, sides = 8
                    )
                }
            }

            HairStyle.LONG_WAVE -> {
                addHairCap(yBot = -0.018f, frontReach = 0.0f, thickness = 0.005f)
                // Sleek parted top locks + soft temple wisps + hair tie + swaying braided ponytail (right climber!)
                for (side in floatArrayOf(-1f, 1f)) {
                    for (j in 0..2) {
                        val lat = (0.015f + j * 0.024f) * side * m
                        acc.addSculptedTube(
                            points = listOf(
                                Vec3(hc.x + lat * 0.4f, hc.y + 0.122f * m, hc.z + 0.036f * m),
                                Vec3(hc.x + lat * 1.05f, hc.y + 0.096f * m, hc.z + 0.052f * m),
                                Vec3(hc.x + lat * 1.15f, hc.y + 0.038f * m, hc.z - 0.018f * m),
                                Vec3(hc.x + side * 0.018f * m, hc.y + 0.032f * m, hc.z - 0.106f * m)
                            ),
                            radiiX = listOf(0.020f, 0.023f, 0.022f, 0.014f).map { it * m },
                            radiiZ = listOf(0.012f, 0.014f, 0.014f, 0.010f).map { it * m },
                            r = hR, g = hG, b = hB, matId = 2f,
                            boneIds = List(4) { SkinnedBones.HEAD to SkinnedBones.HEAD },
                            boneWeights = List(4) { 1f to 0f }, sides = 8
                        )
                    }
                }
                // Scrunchie hair band at back crown
                val tiePos = Vec3(hc.x, hc.y + 0.028f * m, hc.z - 0.114f * m)
                acc.addSphere(tiePos, 0.022f * m, 0.018f * m, 0.018f * m, 0.16f, 0.16f, 0.18f, 1f, SkinnedBones.HEAD, stacks = 5, slices = 10)

                // Sculpted 5-lobe braided ponytail weighted to HAIR_TAIL bone!
                val tailLinks = 5
                var prev = tiePos
                for (k in 0 until tailLinks) {
                    val t = k.toFloat() / (tailLinks - 1)
                    val cur = Vec3(
                        hc.x + (if (k % 2 == 0) 0.006f else -0.006f) * m,
                        tiePos.y - (0.048f * (k + 1)) * m,
                        tiePos.z - (0.018f + t * 0.020f) * m
                    )
                    val taper = (1f - t * 0.52f) * m
                    val bW = (0.20f + t * 0.80f).coerceIn(0f, 1f)
                    acc.addSculptedTube(
                        points = listOf(prev, cur),
                        radiiX = listOf(0.024f * taper, 0.020f * taper),
                        radiiZ = listOf(0.018f * taper, 0.015f * taper),
                        r = hR, g = hG, b = hB, matId = 2f,
                        boneIds = listOf(SkinnedBones.HAIR_TAIL to SkinnedBones.HEAD, SkinnedBones.HAIR_TAIL to SkinnedBones.HEAD),
                        boneWeights = listOf(bW to (1f - bW), bW to (1f - bW)),
                        sides = 10
                    )
                    prev = cur
                }
                // Bottom hair elastic & tapered brush tip
                acc.addSphere(prev, 0.013f * m, 0.010f * m, 0.013f * m, 0.16f, 0.16f, 0.18f, 1f, SkinnedBones.HAIR_TAIL, SkinnedBones.HEAD, 0.9f, 0.1f, stacks = 4, slices = 8)
                acc.addSculptedTube(
                    points = listOf(prev, prev + Vec3(0f, -0.055f * m, -0.008f * m)),
                    radiiX = listOf(0.013f * m, 0.003f * m),
                    radiiZ = listOf(0.011f * m, 0.003f * m),
                    r = hR * 0.94f, g = hG * 0.94f, b = hB * 0.94f, matId = 2f,
                    boneIds = listOf(SkinnedBones.HAIR_TAIL to SkinnedBones.HAIR_TAIL, SkinnedBones.HAIR_TAIL to SkinnedBones.HAIR_TAIL),
                    boneWeights = listOf(1f to 0f, 1f to 0f), sides = 8
                )
            }

            HairStyle.CURLS -> {
                addHairCap(yBot = -0.022f, frontReach = 0.0f, thickness = 0.006f)
                for (i in -5..5) {
                    val ang = (i / 5f) * 1.18f
                    val sx = sin(ang) * 0.094f * m
                    val sz = -cos(ang) * 0.092f * m - 0.006f * m
                    val sway = if (i % 2 == 0) 0.010f * m else -0.009f * m
                    val pts = listOf(
                        Vec3(hc.x + sx * 0.72f, hc.y + 0.114f * m, hc.z + sz * 0.72f),
                        Vec3(hc.x + sx * 1.06f, hc.y + 0.042f * m, hc.z + sz * 1.06f),
                        Vec3(hc.x + sx * 1.12f + sway, hc.y - 0.048f * m, hc.z + sz * 1.14f),
                        Vec3(hc.x + sx * 1.05f - sway * 0.7f, hc.y - 0.145f * m, hc.z + sz * 1.08f),
                        Vec3(hc.x + sx * 0.92f, hc.y - 0.215f * m, hc.z + sz * 0.98f)
                    )
                    acc.addSculptedTube(
                        points = pts,
                        radiiX = listOf(0.022f, 0.028f, 0.029f, 0.024f, 0.011f).map { it * m },
                        radiiZ = listOf(0.016f, 0.021f, 0.022f, 0.017f, 0.009f).map { it * m },
                        r = hR, g = hG, b = hB, matId = 2f,
                        boneIds = listOf(
                            SkinnedBones.HEAD to SkinnedBones.HEAD,
                            SkinnedBones.HEAD to SkinnedBones.HEAD,
                            SkinnedBones.HEAD to SkinnedBones.NECK,
                            SkinnedBones.HAIR_TAIL to SkinnedBones.CHEST,
                            SkinnedBones.HAIR_TAIL to SkinnedBones.CHEST
                        ),
                        boneWeights = listOf(1f to 0f, 1f to 0f, 0.75f to 0.25f, 0.60f to 0.40f, 0.55f to 0.45f),
                        sides = 8
                    )
                }
            }

            HairStyle.MAN_BUN -> {
                addHairCap(yBot = -0.022f, frontReach = 0.0f, thickness = 0.003f)
                for (i in -3..3) {
                    val x = i * 0.021f * m
                    acc.addSculptedTube(
                        points = listOf(
                            Vec3(hc.x + x * 0.85f, hc.y + 0.088f * m, hc.z + 0.082f * m),
                            Vec3(hc.x + x, hc.y + 0.130f * m, hc.z + 0.006f * m),
                            Vec3(hc.x + x * 0.60f, hc.y + 0.106f * m, hc.z - 0.086f * m),
                            Vec3(hc.x + x * 0.22f, hc.y + 0.088f * m, hc.z - 0.118f * m)
                        ),
                        radiiX = listOf(0.018f, 0.022f, 0.019f, 0.012f).map { it * m },
                        radiiZ = listOf(0.012f, 0.014f, 0.013f, 0.010f).map { it * m },
                        r = hR, g = hG, b = hB, matId = 2f,
                        boneIds = List(4) { SkinnedBones.HEAD to SkinnedBones.HEAD },
                        boneWeights = List(4) { 1f to 0f }, sides = 8
                    )
                }
                acc.addSphere(Vec3(hc.x, hc.y + 0.088f * m, hc.z - 0.138f * m), 0.042f * m, 0.038f * m, 0.044f * m, hR, hG, hB, 2f, SkinnedBones.HEAD, stacks = 7, slices = 12)
                acc.addSphere(Vec3(hc.x, hc.y + 0.088f * m, hc.z - 0.116f * m), 0.024f * m, 0.024f * m, 0.012f * m, 0.16f, 0.16f, 0.18f, 1f, SkinnedBones.HEAD, stacks = 5, slices = 8)
            }
        }
        acc.recomputeSmoothNormals(hairStart, acc.vertexCount())
    }

    private fun appendEyeglasses(
        acc: SkinnedMeshAccumulator,
        app: CharacterAppearance,
        rig: RigJoints
    ) {
        if (app.glassesStyle == GlassesStyle.NONE) return
        val m = rig.heightScale * 0.85f + 0.15f
        val hc = rig.headCenter
        val gz = hc.z + 0.104f * m
        val gy = hc.y + 0.015f * m

        val (fR, fG, fB) = when (app.glassesStyle) {
            GlassesStyle.SUNGLASSES -> Triple(0.08f, 0.09f, 0.11f)
            GlassesStyle.THIN_LARGE -> Triple(0.24f, 0.21f, 0.18f)
            else -> Triple(0.18f, 0.20f, 0.24f)
        }
        val rx = when (app.glassesStyle) {
            GlassesStyle.THIN_LARGE -> 0.024f * m
            GlassesStyle.SUNGLASSES -> 0.025f * m
            else -> 0.021f * m
        }
        val ry = when (app.glassesStyle) {
            GlassesStyle.THIN_LARGE -> 0.019f * m
            GlassesStyle.SUNGLASSES -> 0.017f * m
            else -> 0.014f * m
        }
        val thick = if (app.glassesStyle == GlassesStyle.SUNGLASSES) 0.0032f * m else 0.0020f * m

        // Bridge + Temple arms
        acc.addSculptedTube(
            points = listOf(Vec3(hc.x - 0.014f * m, gy + 0.004f * m, gz), Vec3(hc.x, gy + 0.006f * m, gz + 0.003f * m), Vec3(hc.x + 0.014f * m, gy + 0.004f * m, gz)),
            radiiX = List(3) { thick }, radiiZ = List(3) { thick },
            r = fR, g = fG, b = fB, matId = 4f,
            boneIds = List(3) { SkinnedBones.HEAD to SkinnedBones.HEAD }, boneWeights = List(3) { 1f to 0f }, sides = 6
        )

        for (side in floatArrayOf(-1f, 1f)) {
            val cx = hc.x + side * 0.035f * m
            val rimPts = ArrayList<Vec3>(17)
            for (i in 0..16) {
                val a = (2.0 * PI * i / 16).toFloat()
                val ca = cos(a); val sa = sin(a)
                val sq = if (app.glassesStyle == GlassesStyle.THIN_RECT) 0.72f else 0.86f
                val xOff = (if (ca >= 0f) 1f else -1f) * Math.pow(abs(ca).toDouble(), sq.toDouble()).toFloat() * rx
                val yOff = (if (sa >= 0f) 1f else -1f) * Math.pow(abs(sa).toDouble(), sq.toDouble()).toFloat() * ry
                rimPts.add(Vec3(cx + xOff, gy + yOff, gz - abs(xOff) * 0.08f))
            }
            acc.addSculptedTube(
                points = rimPts, radiiX = List(17) { thick }, radiiZ = List(17) { thick },
                r = fR, g = fG, b = fB, matId = 4f,
                boneIds = List(17) { SkinnedBones.HEAD to SkinnedBones.HEAD }, boneWeights = List(17) { 1f to 0f }, sides = 6, capStart = false, capEnd = false
            )
            // Temple arm curving back cleanly to ear top
            acc.addSculptedTube(
                points = listOf(
                    Vec3(cx + side * rx, gy + ry * 0.35f, gz - 0.004f * m),
                    Vec3(hc.x + side * 0.084f * m, gy + 0.005f * m, hc.z + 0.035f * m),
                    Vec3(hc.x + side * 0.088f * m, gy - 0.004f * m, hc.z - 0.014f * m)
                ),
                radiiX = List(3) { thick * 0.9f }, radiiZ = List(3) { thick * 0.9f },
                r = fR, g = fG, b = fB, matId = 4f,
                boneIds = List(3) { SkinnedBones.HEAD to SkinnedBones.HEAD }, boneWeights = List(3) { 1f to 0f }, sides = 6
            )
            if (app.glassesStyle == GlassesStyle.SUNGLASSES) {
                acc.addSphere(Vec3(cx, gy, gz - 0.001f * m), rx * 0.92f, ry * 0.88f, 0.0025f * m, 0.06f, 0.08f, 0.11f, 5f, SkinnedBones.HEAD, stacks = 5, slices = 10)
            }
        }
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
