package com.example.engine3d

import com.example.model.CharacterVisualProfile
import com.example.model.PantsStyle
import com.example.model.TopStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared vertex/triangle accumulator for continuous 20-bone skinned characters.
 * Vertex stride = 22 floats:
 *   pos(3), normal(3), uv(2), colorMat(4), boneIds(2), weights(2), blinkDelta(3), exprDelta(3)
 */
internal class SkinnedMeshAccumulator(initialVertCap: Int = 4096) {
    val verts = ArrayList<Float>(initialVertCap * SkinnedBones.STRIDE_FLOATS)
    val inds = ArrayList<Int>(initialVertCap * 4)

    fun vertexCount(): Int = verts.size / SkinnedBones.STRIDE_FLOATS

    fun addVertex(
        p: Vec3,
        n: Vec3,
        u: Float,
        v: Float,
        r: Float,
        g: Float,
        b: Float,
        matId: Float,
        b0: Int,
        b1: Int,
        w0: Float,
        w1: Float,
        blinkDelta: Vec3 = Vec3(0f, 0f, 0f),
        exprDelta: Vec3 = Vec3(0f, 0f, 0f)
    ): Int {
        val idx = vertexCount()
        val wSum = (w0 + w1).coerceAtLeast(1e-5f)
        verts.add(p.x); verts.add(p.y); verts.add(p.z)
        verts.add(n.x); verts.add(n.y); verts.add(n.z)
        verts.add(u); verts.add(v)
        verts.add(r.coerceIn(0f, 1f)); verts.add(g.coerceIn(0f, 1f)); verts.add(b.coerceIn(0f, 1f)); verts.add(matId)
        verts.add(b0.toFloat()); verts.add(b1.toFloat())
        verts.add(w0 / wSum); verts.add(w1 / wSum)
        verts.add(blinkDelta.x); verts.add(blinkDelta.y); verts.add(blinkDelta.z)
        verts.add(exprDelta.x); verts.add(exprDelta.y); verts.add(exprDelta.z)
        return idx
    }

    fun addTri(a: Int, b: Int, c: Int) {
        inds.add(a); inds.add(b); inds.add(c)
    }

    fun addQuad(a: Int, b: Int, c: Int, d: Int) {
        inds.add(a); inds.add(b); inds.add(c)
        inds.add(a); inds.add(c); inds.add(d)
    }

    fun addSphere(
        center: Vec3,
        rx: Float, ry: Float, rz: Float,
        r: Float, g: Float, b: Float,
        matId: Float,
        b0: Int, b1: Int = b0, w0: Float = 1f, w1: Float = 0f,
        stacks: Int = 8, slices: Int = 14,
        rotYDeg: Float = 0f,
        uvFrontMode: Boolean = false
    ) {
        val base = vertexCount()
        val radY = Math.toRadians(rotYDeg.toDouble()).toFloat()
        val cy = cos(radY); val sy = sin(radY)
        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sp = sin(phi).toFloat(); val cp = cos(phi).toFloat()
            for (j in 0..slices) {
                val th = 2.0 * PI * j / slices
                val lx = (cos(th) * sp).toFloat()
                val ly = cp
                val lz = (sin(th) * sp).toFloat()
                val nx = lx * cy + lz * sy
                val nz = -lx * sy + lz * cy
                val pos = Vec3(center.x + nx * rx, center.y + ly * ry, center.z + nz * rz)
                val norm = Vec3(nx / rx.coerceAtLeast(1e-4f), ly / ry.coerceAtLeast(1e-4f), nz / rz.coerceAtLeast(1e-4f)).normalized()
                val u = if (uvFrontMode) (0.5f + lx * 0.5f).coerceIn(0f, 1f) else j.toFloat() / slices
                val v = if (uvFrontMode) (0.5f + ly * 0.5f).coerceIn(0f, 1f) else i.toFloat() / stacks
                addVertex(pos, norm, u, v, r, g, b, matId, b0, b1, w0, w1)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = base + i * stride + j
                val bI = base + (i + 1) * stride + j
                val c = base + (i + 1) * stride + j + 1
                val d = base + i * stride + j + 1
                addTri(a, d, bI)
                addTri(bI, d, c)
            }
        }
    }

    /** Adds a smooth sculpted curved tube/ribbon along a 3D spine with elliptic cross-sections. */
    fun addSculptedTube(
        points: List<Vec3>,
        radiiX: List<Float>,
        radiiZ: List<Float>,
        r: Float, g: Float, b: Float,
        matId: Float,
        boneIds: List<Pair<Int, Int>>,
        boneWeights: List<Pair<Float, Float>>,
        sides: Int = 12,
        capStart: Boolean = true,
        capEnd: Boolean = true,
        colorTapering: ((k: Int, angle: Float) -> Triple<Float, Float, Float>)? = null
    ) {
        if (points.size < 2) return
        val base = vertexCount()
        for (k in points.indices) {
            val p = points[k]
            val rx = radiiX[k]; val rz = radiiZ[k]
            val tang = when (k) {
                0 -> (points[1] - p).normalized()
                points.lastIndex -> (p - points[k - 1]).normalized()
                else -> (points[k + 1] - points[k - 1]).normalized()
            }
            val ref = if (abs(tang.z) < 0.85f) Vec3(0f, 0f, 1f) else Vec3(1f, 0f, 0f)
            val uAxis = tang.cross(ref).normalized()
            val vAxis = uAxis.cross(tang).normalized()
            val (b0, b1) = boneIds[k]
            val (w0, w1) = boneWeights[k]
            val vTex = k.toFloat() / (points.size - 1).coerceAtLeast(1)

            for (i in 0 until sides) {
                val ang = (2.0 * PI * i / sides).toFloat()
                val ca = cos(ang); val sa = sin(ang)
                val off = uAxis * (ca * rx) + vAxis * (sa * rz)
                val norm = (uAxis * (ca / rx.coerceAtLeast(1e-4f)) + vAxis * (sa / rz.coerceAtLeast(1e-4f))).normalized()
                val col = colorTapering?.invoke(k, ang) ?: Triple(r, g, b)
                addVertex(p + off, norm, i.toFloat() / sides, vTex, col.first, col.second, col.third, matId, b0, b1, w0, w1)
            }
        }
        for (k in 0 until points.size - 1) {
            val o0 = base + k * sides
            val o1 = base + (k + 1) * sides
            for (i in 0 until sides) {
                val j = (i + 1) % sides
                addTri(o0 + j, o0 + i, o1 + i)
                addTri(o0 + j, o1 + i, o1 + j)
            }
        }
        if (capStart) {
            val (b0, b1) = boneIds.first(); val (w0, w1) = boneWeights.first()
            val tang = (points[0] - points[1]).normalized()
            val col = colorTapering?.invoke(0, 0f) ?: Triple(r, g, b)
            val cIdx = addVertex(points.first(), tang, 0.5f, 0f, col.first, col.second, col.third, matId, b0, b1, w0, w1)
            for (i in 0 until sides) addTri(cIdx, base + i, base + (i + 1) % sides)
        }
        if (capEnd) {
            val kLast = points.lastIndex
            val (b0, b1) = boneIds[kLast]; val (w0, w1) = boneWeights[kLast]
            val tang = (points[kLast] - points[kLast - 1]).normalized()
            val col = colorTapering?.invoke(kLast, 0f) ?: Triple(r, g, b)
            val cIdx = addVertex(points.last(), tang, 0.5f, 1f, col.first, col.second, col.third, matId, b0, b1, w0, w1)
            val topBase = base + kLast * sides
            for (i in 0 until sides) addTri(cIdx, topBase + (i + 1) % sides, topBase + i)
        }
    }

    /** Area-weighted smooth normal pass across triangles with compatible material IDs. */
    fun recomputeSmoothNormals(startVertex: Int = 0, endVertex: Int = vertexCount()) {
        val vCount = endVertex.coerceAtMost(vertexCount())
        if (vCount <= startVertex) return
        val stride = SkinnedBones.STRIDE_FLOATS
        val accum = FloatArray((vCount - startVertex) * 3)
        for (i in 0 until inds.size step 3) {
            val ia = inds[i]; val ib = inds[i + 1]; val ic = inds[i + 2]
            if (ia < startVertex && ib < startVertex && ic < startVertex) continue
            if (ia >= vCount && ib >= vCount && ic >= vCount) continue
            val ax = verts[ia * stride]; val ay = verts[ia * stride + 1]; val az = verts[ia * stride + 2]
            val bx = verts[ib * stride]; val by = verts[ib * stride + 1]; val bz = verts[ib * stride + 2]
            val cx = verts[ic * stride]; val cy = verts[ic * stride + 1]; val cz = verts[ic * stride + 2]
            val abx = bx - ax; val aby = by - ay; val abz = bz - az
            val acx = cx - ax; val acy = cy - ay; val acz = cz - az
            val nx = aby * acz - abz * acy
            val ny = abz * acx - abx * acz
            val nz = abx * acy - aby * acx
            for (idx in intArrayOf(ia, ib, ic)) {
                if (idx in startVertex until vCount) {
                    val o = (idx - startVertex) * 3
                    accum[o] += nx; accum[o + 1] += ny; accum[o + 2] += nz
                }
            }
        }
        for (v in startVertex until vCount) {
            val o = (v - startVertex) * 3
            val nx = accum[o]; val ny = accum[o + 1]; val nz = accum[o + 2]
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) {
                verts[v * stride + 3] = nx / len
                verts[v * stride + 4] = ny / len
                verts[v * stride + 5] = nz / len
            }
        }
    }

    fun build(): SkinnedMeshData = SkinnedMeshData(verts.toFloatArray(), inds.toIntArray())
}

/**
 * Builds the continuous, seam-free anatomical body, clothing silhouettes, hands, climbing shoes,
 * and streamlined climbing harness/gear in bind pose. Zero ball joints or separate limb tubes!
 */
internal object SculptedBodyBuilder {

    private data class BodyRingSpec(
        val y: Float,
        val zOff: Float,
        val rx: Float,
        val rzFront: Float,
        val rzBack: Float,
        val chestLobe: Float,
        val spineGroove: Float,
        val gluteLobe: Float,
        val matId: Float,
        val r: Float, val g: Float, val b: Float,
        val b0: Int, val b1: Int,
        val w0: Float, val w1: Float,
        val uvV: Float
    )

    fun appendBodyClothingAndGear(
        acc: SkinnedMeshAccumulator,
        visual: CharacterVisualProfile,
        rig: RigJoints
    ) {
        val app = visual.appearance
        val hs = rig.heightScale
        val isFem = app.isFemale
        val coreM = (0.78f + visual.coreScale * 0.25f) * (if (app.hasRounderBuild) 1.07f else 1.0f)
        val uArmM = 0.78f + visual.upperArmScale * 0.24f
        val fArmM = 0.78f + visual.forearmScale * 0.24f
        val thighM = (0.78f + visual.thighScale * 0.24f) * (if (app.hasStrongerLegs) 1.06f else 1.0f)
        val calfM = (0.78f + visual.calfScale * 0.24f) * (if (app.hasStrongerLegs) 1.05f else 1.0f)

        val skR = app.skinR; val skG = app.skinG; val skB = app.skinB
        val shR = app.shirtR; val shG = app.shirtG; val shB = app.shirtB
        val paR = app.pantsR; val paG = app.pantsG; val paB = app.pantsB

        val shScale = if (isFem) 0.90f else if (app.hasBroadShoulders) 1.08f else 1.02f
        val waistScale = if (isFem) 0.86f else 0.98f
        val hipScale = if (isFem) 1.07f else 0.96f
        val bustLobe = if (isFem) 0.022f else 0.008f
        val topIsTank = app.topStyle == TopStyle.RIBBED_TANK
        val topLooseness = when (app.topStyle) {
            TopStyle.LOOSE -> 1.06f
            TopStyle.FITTED -> 0.98f
            else -> 1.01f
        }

        // 1. Continuous Torso + Pelvis + Neck Collarbone Transition
        val bodyStartV = acc.vertexCount()
        val ringSides = 28
        val rings = listOf(
            // Pelvic floor / saddle smoothly capped
            BodyRingSpec(0.840f * hs, -0.004f * hs, 0.098f * coreM * hipScale, 0.072f * coreM, 0.088f * coreM, 0f, 0.02f, 0.014f, 1f, paR * 0.92f, paG * 0.92f, paB * 0.92f, SkinnedBones.PELVIS, SkinnedBones.PELVIS, 1f, 0f, 0.05f),
            BodyRingSpec(0.895f * hs, -0.006f * hs, 0.140f * coreM * hipScale, 0.088f * coreM, 0.106f * coreM, 0f, 0.04f, 0.020f, 1f, paR * 0.96f, paG * 0.96f, paB * 0.96f, SkinnedBones.PELVIS, SkinnedBones.PELVIS, 1f, 0f, 0.14f),
            // Hip / waistband (subtle folded shirt tuck seam right above!)
            BodyRingSpec(0.955f * hs, -0.002f * hs, 0.138f * coreM * hipScale, 0.086f * coreM, 0.094f * coreM, 0f, 0.05f, 0.010f, 1f, paR, paG, paB, SkinnedBones.PELVIS, SkinnedBones.SPINE, 0.85f, 0.15f, 0.22f),
            // Shirt hem lip (+4mm flare)
            BodyRingSpec(0.968f * hs, 0.000f * hs, 0.134f * coreM * waistScale * topLooseness, 0.088f * coreM * topLooseness, 0.088f * coreM * topLooseness, 0f, 0.04f, 0f, 1f, shR * 0.92f, shG * 0.92f, shB * 0.92f, SkinnedBones.PELVIS, SkinnedBones.SPINE, 0.70f, 0.30f, 0.25f),
            // Sculpted athletic waist
            BodyRingSpec(1.065f * hs, 0.005f * hs, 0.122f * coreM * waistScale * topLooseness, 0.084f * coreM * topLooseness, 0.082f * coreM * topLooseness, 0f, 0.06f, 0f, 1f, shR, shG, shB, SkinnedBones.SPINE, SkinnedBones.PELVIS, 0.75f, 0.25f, 0.38f),
            // Lower ribcage
            BodyRingSpec(1.195f * hs, 0.006f * hs, 0.138f * coreM * topLooseness, 0.094f * coreM * topLooseness, 0.090f * coreM * topLooseness, bustLobe * 0.35f, 0.07f, 0f, 1f, shR, shG, shB, SkinnedBones.SPINE, SkinnedBones.CHEST, 0.55f, 0.45f, 0.55f),
            // Mid chest / pectorals / bust
            BodyRingSpec(1.315f * hs, 0.004f * hs, 0.158f * coreM * shScale * topLooseness, 0.104f * coreM * topLooseness, 0.096f * coreM * topLooseness, bustLobe, 0.08f, 0f, 1f, shR, shG, shB, SkinnedBones.CHEST, SkinnedBones.SPINE, 0.85f, 0.15f, 0.72f),
            // Upper chest / armpit level
            BodyRingSpec(1.405f * hs, -0.002f * hs, 0.172f * coreM * shScale, 0.096f * coreM, 0.094f * coreM, bustLobe * 0.4f, 0.06f, 0f, 1f, shR * 0.98f, shG * 0.98f, shB * 0.98f, SkinnedBones.CHEST, SkinnedBones.CHEST, 1f, 0f, 0.85f),
            // Collarbone / trapezius slope (skin if tank, fabric collar if tee)
            BodyRingSpec(1.468f * hs, -0.005f * hs, 0.118f * shScale, 0.072f, 0.072f, 0f, 0.03f, 0f, if (topIsTank) 0f else 1f, if (topIsTank) skR else shR * 0.94f, if (topIsTank) skG else shG * 0.94f, if (topIsTank) skB else shB * 0.94f, SkinnedBones.CHEST, SkinnedBones.NECK, 0.60f, 0.40f, 0.93f),
            // Neck base collar ring
            BodyRingSpec(1.498f * hs, -0.006f * hs, 0.056f * (if (isFem) 0.92f else 1.02f), 0.054f, 0.054f, 0f, 0.01f, 0f, 0f, skR * 0.95f, skG * 0.93f, skB * 0.92f, SkinnedBones.NECK, SkinnedBones.CHEST, 0.75f, 0.25f, 0.97f),
            // Upper neck tucked cleanly into sculpted head mandible
            BodyRingSpec(1.568f * hs, 0.000f * hs, 0.048f * (if (isFem) 0.90f else 1.00f), 0.050f, 0.046f, 0f, 0f, 0f, 0f, skR * 0.94f, skG * 0.92f, skB * 0.91f, SkinnedBones.NECK, SkinnedBones.HEAD, 0.45f, 0.55f, 1.0f)
        )

        val ringVertStart = ArrayList<Int>(rings.size)
        for (spec in rings) {
            ringVertStart.add(acc.vertexCount())
            for (i in 0 until ringSides) {
                val ang = (2.0 * PI * i / ringSides).toFloat()
                val ca = cos(ang) // +1 left, -1 right
                val sa = sin(ang) // +1 front (+Z), -1 back (-Z)
                var rz = if (sa >= 0f) spec.rzFront else spec.rzBack
                if (sa > 0.1f && spec.chestLobe > 0f) {
                    val dualPec = expNeg((abs(ca) - 0.46f) * 3.2f)
                    rz += spec.chestLobe * sa * dualPec
                }
                if (sa < -0.2f && spec.gluteLobe > 0f) {
                    val dualGlute = expNeg((abs(ca) - 0.44f) * 2.9f)
                    rz += spec.gluteLobe * (-sa) * dualGlute
                }
                if (sa < -0.6f && spec.spineGroove > 0f) {
                    rz -= spec.spineGroove * 0.06f * (1f - abs(ca))
                }
                val x = ca * spec.rx
                val z = spec.zOff + sa * rz
                var cR = spec.r; var cG = spec.g; var cB = spec.b
                var mat = spec.matId
                // If RIBBED_TANK, draw straps on top-front/back collarbone ring
                if (topIsTank && spec.uvV in 0.88f..0.95f && abs(ca) in 0.34f..0.66f) {
                    mat = 1f; cR = shR; cG = shG; cB = shB
                }
                // Subtle clavicle/under-chin AO
                if (spec.uvV > 0.95f && sa > 0.3f) {
                    cR *= 0.93f; cG *= 0.91f; cB *= 0.91f
                }
                val n = Vec3(ca / spec.rx.coerceAtLeast(1e-3f), 0.1f, sa / rz.coerceAtLeast(1e-3f)).normalized()
                acc.addVertex(Vec3(x, spec.y, z), n, i.toFloat() / ringSides, spec.uvV, cR, cG, cB, mat, spec.b0, spec.b1, spec.w0, spec.w1)
            }
        }
        for (r in 0 until rings.size - 1) {
            val r0 = ringVertStart[r]; val r1 = ringVertStart[r + 1]
            for (i in 0 until ringSides) {
                val j = (i + 1) % ringSides
                acc.addTri(r0 + j, r0 + i, r1 + i)
                acc.addTri(r0 + j, r1 + i, r1 + j)
            }
        }
        // Bottom pelvis saddle cap
        val pelBotC = acc.addVertex(Vec3(0f, 0.832f * hs, -0.004f * hs), Vec3(0f, -1f, 0f), 0.5f, 0f, paR * 0.85f, paG * 0.85f, paB * 0.85f, 1f, SkinnedBones.PELVIS, SkinnedBones.PELVIS, 1f, 0f)
        for (i in 0 until ringSides) acc.addTri(pelBotC, ringVertStart[0] + i, ringVertStart[0] + (i + 1) % ringSides)

        // 2. Continuous Arms (Deltoid -> Bicep -> Elbow -> Forearm -> Wrist -> Sculpted 5-Finger Hand)
        appendContinuousArm(acc, rig, isLeft = true, topIsTank = topIsTank, uArmM = uArmM, fArmM = fArmM, topLooseness = topLooseness, skR = skR, skG = skG, skB = skB, shR = shR, shG = shG, shB = shB)
        appendContinuousArm(acc, rig, isLeft = false, topIsTank = topIsTank, uArmM = uArmM, fArmM = fArmM, topLooseness = topLooseness, skR = skR, skG = skG, skB = skB, shR = shR, shG = shG, shB = shB)

        // 3. Continuous Legs (Hip Socket -> Thigh -> Knee -> Calf -> Ankle -> Sculpted Climbing Shoe)
        appendContinuousLegAndShoe(acc, rig, app, isLeft = true, thighM = thighM, calfM = calfM, skR = skR, skG = skG, skB = skB, paR = paR, paG = paG, paB = paB)
        appendContinuousLegAndShoe(acc, rig, app, isLeft = false, thighM = thighM, calfM = calfM, skR = skR, skG = skG, skB = skB, paR = paR, paG = paG, paB = paB)

        acc.recomputeSmoothNormals(bodyStartV, acc.vertexCount())

        // 4. Streamlined Climbing Harness, Compact Chalk Bag & Two Clean Hip Carabiners
        if (visual.lifeStage.wearsHarness) {
            appendStreamlinedHarness(acc, rig, app, coreM * hipScale, thighM)
        }
    }

    private fun appendContinuousArm(
        acc: SkinnedMeshAccumulator,
        rig: RigJoints,
        isLeft: Boolean,
        topIsTank: Boolean,
        uArmM: Float,
        fArmM: Float,
        topLooseness: Float,
        skR: Float, skG: Float, skB: Float,
        shR: Float, shG: Float, shB: Float
    ) {
        val sh = if (isLeft) rig.lShoulder else rig.rShoulder
        val el = if (isLeft) rig.lElbow else rig.rElbow
        val wr = if (isLeft) rig.lWrist else rig.rWrist
        val clavB = if (isLeft) SkinnedBones.L_CLAVICLE else SkinnedBones.R_CLAVICLE
        val uArmB = if (isLeft) SkinnedBones.L_UPPER_ARM else SkinnedBones.R_UPPER_ARM
        val fArmB = if (isLeft) SkinnedBones.L_FOREARM else SkinnedBones.R_FOREARM
        val handB = if (isLeft) SkinnedBones.L_HAND else SkinnedBones.R_HAND
        val sideSign = if (isLeft) 1f else -1f

        val uDir = (el - sh).normalized()
        val fDir = (wr - el).normalized()
        val rootPos = sh - Vec3(sideSign * 0.055f * rig.heightScale, 0.015f * rig.heightScale, 0f)

        // Stations from medial shoulder root inside chest down to wrist
        val pts = listOf(
            rootPos,
            sh,
            sh + uDir * (rig.upperArmLen * 0.34f), // Sleeve hem / mid-bicep
            sh + uDir * (rig.upperArmLen * 0.37f), // Crisp 3mm sleeve step into bare skin
            sh + uDir * (rig.upperArmLen * 0.68f),
            el - uDir * 0.025f + fDir * 0.025f,     // Smooth elbow curve
            el + fDir * (rig.forearmLen * 0.28f),   // Forearm flexor bulge
            el + fDir * (rig.forearmLen * 0.72f),   // Tapered lower forearm
            wr
        )
        val hs = rig.heightScale
        val sMult = if (topIsTank) 1.0f else (1.10f * topLooseness)
        val rX = listOf(
            0.068f * uArmM * hs,
            0.058f * uArmM * hs * sMult,
            0.055f * uArmM * hs * sMult,
            0.049f * uArmM * hs,
            0.047f * uArmM * hs,
            0.042f * (uArmM + fArmM) * 0.5f * hs,
            0.044f * fArmM * hs,
            0.033f * fArmM * hs,
            0.028f * hs
        )
        val rZ = listOf(
            0.066f * uArmM * hs,
            0.056f * uArmM * hs * sMult,
            0.054f * uArmM * hs * sMult,
            0.049f * uArmM * hs,
            0.048f * uArmM * hs,
            0.042f * (uArmM + fArmM) * 0.5f * hs,
            0.042f * fArmM * hs,
            0.032f * fArmM * hs,
            0.024f * hs
        )
        val bones = listOf(
            SkinnedBones.CHEST to clavB,
            clavB to uArmB,
            uArmB to uArmB,
            uArmB to uArmB,
            uArmB to fArmB,
            uArmB to fArmB,
            fArmB to uArmB,
            fArmB to handB,
            handB to fArmB
        )
        val weights = listOf(
            0.65f to 0.35f,
            0.48f to 0.52f,
            1.0f to 0.0f,
            1.0f to 0.0f,
            0.88f to 0.12f,
            0.50f to 0.50f,
            0.90f to 0.10f,
            0.92f to 0.08f,
            0.58f to 0.42f
        )

        acc.addSculptedTube(
            points = pts,
            radiiX = rX,
            radiiZ = rZ,
            r = skR, g = skG, b = skB,
            matId = 0f,
            boneIds = bones,
            boneWeights = weights,
            sides = 14,
            capStart = true,
            capEnd = false,
            colorTapering = { k, _ ->
                if (!topIsTank && k <= 2) {
                    val shade = if (k == 2) 0.92f else 1.0f
                    Triple(shR * shade, shG * shade, shB * shade)
                } else if (k == 3 && !topIsTank) {
                    Triple(skR * 0.92f, skG * 0.90f, skB * 0.89f) // Soft cuff shadow on skin
                } else {
                    Triple(skR, skG, skB)
                }
            }
        )
        // Patch matId=1f for sleeve rings if not tank top
        if (!topIsTank) {
            val tubeStart = acc.vertexCount() - (pts.size * 14 + 1)
            val stride = SkinnedBones.STRIDE_FLOATS
            for (k in 0..2) {
                for (i in 0 until 14) {
                    val vIdx = tubeStart + k * 14 + i
                    if (vIdx in 0 until acc.vertexCount()) {
                        acc.verts[vIdx * stride + 11] = 1f
                    }
                }
            }
        }

        // Sculpted athletic palm & 5 fingers with subtle chalk dusting on fingertips!
        appendHandAtWrist(acc, wr, fDir, isLeft, hs, handB, skR, skG, skB, isClipping = false)
    }

    fun appendHandAtWrist(
        acc: SkinnedMeshAccumulator,
        wrist: Vec3,
        forearmDir: Vec3,
        isLeft: Boolean,
        hs: Float,
        handBone: Int,
        skR: Float, skG: Float, skB: Float,
        isClipping: Boolean
    ) {
        val fDir = forearmDir.normalized()
        // In bind pose, palm faces +Z (front/rock direction when rotated); thumb points toward body midline (-sideSign)!
        val sideSign = if (isLeft) 1f else -1f
        val palmNormal = Vec3(0f, 0f, 1f)
        var across = fDir.cross(palmNormal)
        if (across.length() < 1e-4f) across = Vec3(1f, 0f, 0f)
        across = across.normalized()
        // Ensure `thumbDir` points medially/upward toward body/face
        val medialDir = Vec3(-sideSign, 0.35f, 0.25f).normalized()
        val thumbAxis = if (across.dot(medialDir) >= 0f) across else (across * -1f)

        val palmPts = listOf(
            wrist,
            wrist + fDir * (0.032f * hs),
            wrist + fDir * (0.068f * hs),
            wrist + fDir * (0.088f * hs)
        )
        val chalkR = (skR * 0.85f + 0.96f * 0.15f)
        val chalkG = (skG * 0.85f + 0.95f * 0.15f)
        val chalkB = (skB * 0.85f + 0.94f * 0.15f)
        acc.addSculptedTube(
            points = palmPts,
            radiiX = listOf(0.025f * hs, 0.035f * hs, 0.038f * hs, 0.034f * hs),
            radiiZ = listOf(0.018f * hs, 0.017f * hs, 0.015f * hs, 0.013f * hs),
            r = skR, g = skG, b = skB,
            matId = 0f,
            boneIds = List(4) { handBone to handBone },
            boneWeights = List(4) { 1f to 0f },
            sides = 12,
            capStart = true,
            capEnd = true,
            colorTapering = { k, _ -> if (k >= 2) Triple(chalkR, chalkG, chalkB) else Triple(skR, skG, skB) }
        )

        val knuckleBase = wrist + fDir * (0.082f * hs)
        val curlSign = if (isClipping) 1.35f else 0.72f
        val fingerSpecs = listOf(
            Triple(0.025f, 0.048f, 0.0085f),
            Triple(0.008f, 0.054f, 0.0088f),
            Triple(-0.009f, 0.050f, 0.0084f),
            Triple(-0.024f, 0.040f, 0.0074f)
        )
        for ((lat, len, rad) in fingerSpecs) {
            val base = knuckleBase + thumbAxis * (lat * hs)
            val p1 = base + fDir * (len * 0.50f * hs) + palmNormal * (0.010f * curlSign * hs)
            val p2 = base + fDir * (len * 0.92f * hs) + palmNormal * (0.024f * curlSign * hs)
            val tip = base + fDir * (len * 1.12f * hs) + palmNormal * (0.034f * curlSign * hs)
            acc.addSculptedTube(
                points = listOf(base, p1, p2, tip),
                radiiX = listOf(rad * hs, rad * 0.88f * hs, rad * 0.74f * hs, rad * 0.52f * hs),
                radiiZ = listOf(rad * hs, rad * 0.88f * hs, rad * 0.74f * hs, rad * 0.52f * hs),
                r = chalkR, g = chalkG, b = chalkB,
                matId = 0f,
                boneIds = List(4) { handBone to handBone },
                boneWeights = List(4) { 1f to 0f },
                sides = 8
            )
        }
        // Opposable thumb
        val tBase = wrist + fDir * (0.024f * hs) + thumbAxis * (0.024f * hs) + palmNormal * (0.006f * hs)
        val t1 = tBase + fDir * (0.024f * hs) + thumbAxis * (0.022f * hs) + palmNormal * (0.014f * hs)
        val t2 = t1 + fDir * (0.024f * hs) + thumbAxis * (0.006f * hs) + palmNormal * (0.014f * hs)
        acc.addSculptedTube(
            points = listOf(tBase, t1, t2),
            radiiX = listOf(0.012f * hs, 0.010f * hs, 0.0072f * hs),
            radiiZ = listOf(0.011f * hs, 0.0095f * hs, 0.0070f * hs),
            r = chalkR, g = chalkG, b = chalkB,
            matId = 0f,
            boneIds = List(3) { handBone to handBone },
            boneWeights = List(3) { 1f to 0f },
            sides = 8
        )
    }

    private fun appendContinuousLegAndShoe(
        acc: SkinnedMeshAccumulator,
        rig: RigJoints,
        app: com.example.model.CharacterAppearance,
        isLeft: Boolean,
        thighM: Float,
        calfM: Float,
        skR: Float, skG: Float, skB: Float,
        paR: Float, paG: Float, paB: Float
    ) {
        val hs = rig.heightScale
        val hip = if (isLeft) rig.lHip else rig.rHip
        val knee = if (isLeft) rig.lKnee else rig.rKnee
        val ankle = if (isLeft) rig.lAnkle else rig.rAnkle
        val thighB = if (isLeft) SkinnedBones.L_THIGH else SkinnedBones.R_THIGH
        val shinB = if (isLeft) SkinnedBones.L_SHIN else SkinnedBones.R_SHIN
        val footB = if (isLeft) SkinnedBones.L_FOOT else SkinnedBones.R_FOOT
        val sideSign = if (isLeft) 1f else -1f

        val isShorts = app.pantsStyle == PantsStyle.SHORTS
        val isLeggings = app.pantsStyle == PantsStyle.LEGGINGS
        val isKneePatch = app.pantsStyle == PantsStyle.KNEE_PATCH
        val pantFit = when {
            isShorts -> 1.0f
            isLeggings -> 0.98f
            app.pantsStyle == PantsStyle.LOOSE -> 1.12f
            else -> 1.04f
        }

        val tDir = (knee - hip).normalized()
        val sDir = (ankle - knee).normalized()
        val hipRoot = hip + Vec3(-sideSign * 0.036f * hs, 0.045f * hs, 0f)

        val pts = listOf(
            hipRoot,
            hip,
            hip + tDir * (rig.thighLen * 0.48f), // Mid-thigh / shorts hem
            hip + tDir * (rig.thighLen * 0.51f), // Step to bare skin if SHORTS
            hip + tDir * (rig.thighLen * 0.80f),
            knee,
            knee + sDir * (rig.shinLen * 0.30f), // Gastrocnemius calf curve
            knee + sDir * (rig.shinLen * 0.78f),
            ankle
        )
        val shortsMult = if (isShorts) 1.09f else pantFit
        val lowerMult = if (isShorts) 1.0f else pantFit
        val rX = listOf(
            0.094f * thighM * hs * shortsMult,
            0.088f * thighM * hs * shortsMult,
            0.078f * thighM * hs * shortsMult,
            0.070f * thighM * hs * lowerMult,
            0.062f * thighM * hs * lowerMult,
            0.056f * (thighM + calfM) * 0.5f * hs * lowerMult,
            0.060f * calfM * hs * lowerMult,
            0.043f * calfM * hs * lowerMult,
            0.039f * hs
        )
        val rZ = listOf(
            0.092f * thighM * hs * shortsMult,
            0.088f * thighM * hs * shortsMult,
            0.077f * thighM * hs * shortsMult,
            0.070f * thighM * hs * lowerMult,
            0.062f * thighM * hs * lowerMult,
            0.058f * (thighM + calfM) * 0.5f * hs * lowerMult,
            0.062f * calfM * hs * lowerMult,
            0.044f * calfM * hs * lowerMult,
            0.042f * hs
        )
        val bones = listOf(
            SkinnedBones.PELVIS to thighB,
            thighB to SkinnedBones.PELVIS,
            thighB to thighB,
            thighB to thighB,
            thighB to shinB,
            thighB to shinB,
            shinB to thighB,
            shinB to footB,
            footB to shinB
        )
        val weights = listOf(
            0.78f to 0.22f,
            0.66f to 0.34f,
            1.0f to 0.0f,
            1.0f to 0.0f,
            0.88f to 0.12f,
            0.50f to 0.50f,
            0.90f to 0.10f,
            0.90f to 0.10f,
            0.60f to 0.40f
        )

        val legStart = acc.vertexCount()
        acc.addSculptedTube(
            points = pts,
            radiiX = rX,
            radiiZ = rZ,
            r = paR, g = paG, b = paB,
            matId = 1f,
            boneIds = bones,
            boneWeights = weights,
            sides = 14,
            capStart = true,
            capEnd = false,
            colorTapering = { k, ang ->
                when {
                    isShorts && k >= 3 -> {
                        val shade = if (k == 3) 0.92f else 1.0f
                        Triple(skR * shade, skG * shade, skB * shade)
                    }
                    isKneePatch && k in 4..6 && sin(ang) > -0.15f -> {
                        Triple(0.14f, 0.15f, 0.18f) // Reinforced charcoal knee & shin climbing panel!
                    }
                    else -> Triple(paR, paG, paB)
                }
            }
        )
        if (isShorts) {
            val stride = SkinnedBones.STRIDE_FLOATS
            for (k in 3 until pts.size) {
                for (i in 0 until 14) {
                    val vIdx = legStart + k * 14 + i
                    if (vIdx in 0 until acc.vertexCount()) acc.verts[vIdx * stride + 11] = 0f
                }
            }
        }

        // Sculpted modern climbing shoe (curved toe box, dark rubber rand & arched outsole, two Velcro straps)
        val heel = ankle + Vec3(0f, -0.048f * hs, -0.036f * hs)
        val midArch = ankle + Vec3(0f, -0.056f * hs, 0.038f * hs)
        val ball = ankle + Vec3(0f, -0.064f * hs, 0.102f * hs)
        val toe = ankle + Vec3(-sideSign * 0.008f * hs, -0.068f * hs, 0.146f * hs)
        val shR = app.shoeR; val shG = app.shoeG; val shB = app.shoeB
        acc.addSculptedTube(
            points = listOf(heel, midArch, ball, toe),
            radiiX = listOf(0.038f * hs, 0.042f * hs, 0.044f * hs, 0.022f * hs),
            radiiZ = listOf(0.040f * hs, 0.034f * hs, 0.026f * hs, 0.015f * hs),
            r = shR, g = shG, b = shB,
            matId = 4f,
            boneIds = List(4) { footB to footB },
            boneWeights = List(4) { 1f to 0f },
            sides = 14,
            colorTapering = { k, ang ->
                // Dark rubber rand & sticky sole along bottom & toe tip
                val isBottom = sin(ang) < -0.15f
                if (isBottom || k == 3) Triple(0.09f, 0.10f, 0.12f) else Triple(shR, shG, shB)
            }
        )
        // Two sleek Velcro instep straps (matching reference climbing shoes)
        val accR = if (app.shoeHasWhiteEmblem) 0.88f else shR * 0.72f
        val accG = if (app.shoeHasWhiteEmblem) 0.90f else shG * 0.72f
        val accB = if (app.shoeHasWhiteEmblem) 0.92f else shB * 0.72f
        for (zOff in floatArrayOf(0.046f, 0.078f)) {
            val sPts = listOf(
                ankle + Vec3(-0.040f * hs, -0.036f * hs, zOff * hs),
                ankle + Vec3(0f, -0.018f * hs, (zOff + 0.010f) * hs),
                ankle + Vec3(0.040f * hs, -0.036f * hs, zOff * hs)
            )
            acc.addSculptedTube(
                points = sPts,
                radiiX = listOf(0.006f * hs, 0.007f * hs, 0.006f * hs),
                radiiZ = listOf(0.011f * hs, 0.012f * hs, 0.011f * hs),
                r = accR, g = accG, b = accB,
                matId = 4f,
                boneIds = List(3) { footB to footB },
                boneWeights = List(3) { 1f to 0f },
                sides = 8
            )
        }
        if (app.shoeHeelLoopNeonOrange) {
            val l0 = ankle + Vec3(0f, -0.016f * hs, -0.068f * hs)
            val l1 = ankle + Vec3(0f, 0.010f * hs, -0.076f * hs)
            acc.addSculptedTube(listOf(l0, l1), listOf(0.008f * hs, 0.006f * hs), listOf(0.008f * hs, 0.006f * hs), 0.98f, 0.38f, 0.08f, 4f, listOf(footB to footB, footB to footB), listOf(1f to 0f, 1f to 0f), sides = 6)
        }
    }

    private fun appendStreamlinedHarness(
        acc: SkinnedMeshAccumulator,
        rig: RigJoints,
        app: com.example.model.CharacterAppearance,
        pelvisM: Float,
        thighM: Float
    ) {
        val hs = rig.heightScale
        val hR = app.harnessR; val hG = app.harnessG; val hB = app.harnessB
        val aR = app.harnessAccentR; val aG = app.harnessAccentG; val aB = app.harnessAccentB

        // Snug contoured waist belt wrapping pelvis
        val beltPts = ArrayList<Vec3>(17)
        val beltRx = 0.146f * pelvisM
        val beltRz = 0.104f * pelvisM
        val beltY = 0.958f * hs
        for (i in 0..16) {
            val ang = (2.0 * PI * i / 16).toFloat()
            beltPts.add(Vec3(cos(ang) * beltRx, beltY, sin(ang) * beltRz))
        }
        acc.addSculptedTube(
            points = beltPts,
            radiiX = List(17) { 0.022f * hs },
            radiiZ = List(17) { 0.010f * hs },
            r = hR, g = hG, b = hB,
            matId = 1f,
            boneIds = List(17) { SkinnedBones.PELVIS to SkinnedBones.SPINE },
            boneWeights = List(17) { 0.85f to 0.15f },
            sides = 8, capStart = false, capEnd = false
        )

        // Two padded thigh leg loops weighted cleanly to L/R_THIGH
        for (side in floatArrayOf(-1f, 1f)) {
            val hip = if (side > 0f) rig.lHip else rig.rHip
            val bone = if (side > 0f) SkinnedBones.L_THIGH else SkinnedBones.R_THIGH
            val loopPts = ArrayList<Vec3>(15)
            val lRad = 0.088f * thighM * hs
            val ly = hip.y - 0.115f * hs
            for (i in 0..14) {
                val a = (2.0 * PI * i / 14).toFloat()
                loopPts.add(Vec3(hip.x + cos(a) * lRad, ly, hip.z + sin(a) * lRad))
            }
            acc.addSculptedTube(
                points = loopPts,
                radiiX = List(15) { 0.018f * hs },
                radiiZ = List(15) { 0.009f * hs },
                r = hR, g = hG, b = hB,
                matId = 1f,
                boneIds = List(15) { bone to SkinnedBones.PELVIS },
                boneWeights = List(15) { 0.88f to 0.12f },
                sides = 8, capStart = false, capEnd = false
            )
        }

        // Front belay tie-in loop (+Z in bind pose)
        val belayPts = listOf(
            Vec3(0f, 0.905f * hs, beltRz + 0.010f * hs),
            Vec3(0f, 0.945f * hs, beltRz + 0.022f * hs),
            Vec3(0f, 0.980f * hs, beltRz + 0.008f * hs)
        )
        acc.addSculptedTube(
            points = belayPts,
            radiiX = List(3) { 0.011f * hs },
            radiiZ = List(3) { 0.009f * hs },
            r = aR, g = aG, b = aB,
            matId = 1f,
            boneIds = List(3) { SkinnedBones.PELVIS to SkinnedBones.PELVIS },
            boneWeights = List(3) { 1f to 0f },
            sides = 8
        )

        // Two compact sculpted D-ring carabiners (one per hip) + compact rear chalk bag
        for (side in floatArrayOf(-1f, 1f)) {
            val gx = side * (beltRx + 0.014f * hs)
            val bPts = listOf(
                Vec3(gx, beltY - 0.01f * hs, -0.015f * hs),
                Vec3(gx + side * 0.014f * hs, beltY - 0.055f * hs, -0.020f * hs),
                Vec3(gx + side * 0.006f * hs, beltY - 0.092f * hs, 0.004f * hs),
                Vec3(gx, beltY - 0.052f * hs, 0.020f * hs),
                Vec3(gx, beltY - 0.01f * hs, -0.015f * hs)
            )
            acc.addSculptedTube(
                points = bPts,
                radiiX = List(5) { 0.0065f * hs },
                radiiZ = List(5) { 0.0065f * hs },
                r = if (side > 0f) 0.78f else 0.24f,
                g = if (side > 0f) 0.80f else 0.64f,
                b = if (side > 0f) 0.84f else 0.74f,
                matId = 4f,
                boneIds = List(5) { SkinnedBones.PELVIS to SkinnedBones.PELVIS },
                boneWeights = List(5) { 1f to 0f },
                sides = 6, capStart = false, capEnd = false
            )
        }

        // Compact rear chalk bag with chalk rim (-Z in bind pose)
        val bagCenter = Vec3(0.024f * hs, 0.915f * hs, -(beltRz + 0.042f * hs))
        acc.addSculptedTube(
            points = listOf(bagCenter + Vec3(0f, -0.048f * hs, 0f), bagCenter + Vec3(0f, 0.042f * hs, 0f)),
            radiiX = listOf(0.040f * hs, 0.044f * hs),
            radiiZ = listOf(0.036f * hs, 0.042f * hs),
            r = hR * 0.75f, g = hG * 0.76f, b = hB * 0.82f,
            matId = 1f,
            boneIds = listOf(SkinnedBones.PELVIS to SkinnedBones.PELVIS, SkinnedBones.PELVIS to SkinnedBones.PELVIS),
            boneWeights = listOf(1f to 0f, 1f to 0f),
            sides = 10
        )
        acc.addSphere(bagCenter + Vec3(0f, 0.040f * hs, 0f), 0.032f * hs, 0.012f * hs, 0.032f * hs, 0.95f, 0.94f, 0.92f, 1f, SkinnedBones.PELVIS, stacks = 4, slices = 8)
    }

    private fun expNeg(x: Float): Float {
        val ax = abs(x)
        return (1f / (1f + ax + 0.48f * ax * ax)).coerceIn(0f, 1f)
    }
}
