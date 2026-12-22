package com.example.engine3d

import com.example.model.ClimbingRoute
import com.example.model.CragClimateResolver
import com.example.model.HoldType
import com.example.model.RockFormationType
import com.example.model.Vec2
import com.example.model.WallAngle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 1e-6f) Vec3(x / l, y / l, z / l) else Vec3(0f, 0f, 1f)
    }
}

enum class BrushMode(val label: String) {
    GRIP_PLUS("Grip +"),
    GRIP_MINUS("Glätten"),
    CHALK_ONLY("Magnesia")
}

data class SurfaceSample(
    val z: Float,
    val normal: Vec3,
    val curvature: Float,
    val grip: Float,
    val chalk: Float,
    val slopeDegrees: Int,
    val featureName: String
)

data class DirectionalGripResult(
    val grip: Float,
    val angleToPlaneDeg: Int,
    val sizeFactor: Float,
    val normalResist: Float,
    val canGrab: Boolean,
    val featureName: String
)

/**
 * Single source of truth for the sculpted 3D climbing rock face:
 * - Climate-specific geological formation sculpting (fractures, ledges, cracks, fissures, gullies, chimneys)
 * - Optional 1:1 UV-synced luminance photo heightmap displacement
 * - Natural tapering cliff borders (curved ridge tops & talus side shoulders, no straight rectangular cuts)
 * - Fast O(1) bilinear height & normal lookups + baked directional cast shadows
 */
class RockSurfaceField(
    val route: ClimbingRoute,
    val mapWidth: Int = when {
        route.widthMeters >= 20f -> 192
        route.widthMeters >= 12f -> 144
        else -> 128
    },
    val mapHeight: Int = 256,
    val shadowSteps: Int = 12,
    private val photoHeights: FloatArray? = null,
    private val photoWidth: Int = 0,
    private val photoHeight: Int = 0,
    private val photoTileScale: Float = 0.25f
) {
    val worldWidth: Float = route.widthMeters
    val worldHeight: Float = route.heightMeters
    val cragId: String = CragClimateResolver.cragIdFromRouteId(route.id)
    val formation: RockFormationType = CragClimateResolver.formationForCrag(cragId)

    private val seed: Float = (cragId.hashCode() * 0.0091f + route.id.hashCode() * 0.0037f)

    private val naturalGrip = FloatArray(mapWidth * mapHeight)
    private val curvatureMap = FloatArray(mapWidth * mapHeight)
    private val brushDelta = FloatArray(mapWidth * mapHeight)
    private val chalkMap = FloatArray(mapWidth * mapHeight)
    private val shadowMap = FloatArray(mapWidth * mapHeight) { 1f }

    @Volatile
    var textureDirty: Boolean = true
        private set

    val rgbaBytes: ByteArray = ByteArray(mapWidth * mapHeight * 4)

    private val profileSamples = 256
    private val profileZ = FloatArray(profileSamples)

    private data class SculptedFeature(
        val x: Float,
        val y: Float,
        val rx: Float,
        val ry: Float,
        val depth: Float,
        val sharpness: Float,
        val angular: Boolean
    )

    private val sculptedFeatures: List<SculptedFeature>

    private val cachedZ = FloatArray(mapWidth * mapHeight)
    private val cachedNx = FloatArray(mapWidth * mapHeight)
    private val cachedNy = FloatArray(mapWidth * mapHeight)
    private val cachedNz = FloatArray(mapWidth * mapHeight)

    init {
        val isBeginnerRock = route.difficultyLevel <= 2
        var accZ = 0f
        val dy = worldHeight / (profileSamples - 1)
        for (i in 0 until profileSamples) {
            val y = i * dy
            val zone = route.zoneAt(y)
            val slopeDzDy = when (zone.angle) {
                WallAngle.SLAB -> if (isBeginnerRock) -0.17f else -0.13f
                WallAngle.VERTICAL -> if (isBeginnerRock) -0.01f else 0.03f
                WallAngle.STEEP -> if (isBeginnerRock) 0.14f else 0.25f
                WallAngle.OVERHANG -> if (isBeginnerRock) 0.24f else 0.44f
                WallAngle.ROOF -> 0.68f
            }
            if (i > 0) accZ += slopeDzDy * dy
            // Natural rounded alpine crest near the top edge
            if (y > worldHeight - 1.1f) {
                val t = ((y - (worldHeight - 1.1f)) / 1.1f).coerceIn(0f, 1f)
                accZ -= t * t * 0.28f * dy
            }
            profileZ[i] = accZ.coerceIn(-1.7f, 3.9f)
        }

        val depthMult = if (isBeginnerRock) 1.28f else 1.0f
        val sizeMult = if (isBeginnerRock) 1.10f else 1.0f
        val allRockFeatures = if (route.companionHolds.isNotEmpty()) {
            route.holds + route.companionHolds
        } else {
            route.holds
        }
        sculptedFeatures = allRockFeatures.map { h ->
            val depth = when (h.type) {
                HoldType.JUG -> 0.25f
                HoldType.LEDGE -> 0.30f
                HoldType.PINCH -> 0.22f
                HoldType.CRIMP -> 0.16f
                HoldType.SLOPER -> 0.22f
                HoldType.FOOTHOLD -> 0.15f
                HoldType.OVERHANG_HOLD -> 0.19f
            } * depthMult
            val sharpness = when (h.type) {
                HoldType.SLOPER -> 1.4f
                HoldType.CRIMP, HoldType.FOOTHOLD -> 3.6f
                HoldType.LEDGE -> 3.1f
                HoldType.PINCH -> 2.8f
                else -> 2.4f
            }
            SculptedFeature(
                x = h.x,
                y = h.y,
                rx = (h.width * 0.90f * sizeMult).coerceIn(0.26f, 0.78f),
                ry = (h.height * 0.88f * sizeMult).coerceIn(0.14f, 0.42f),
                depth = depth,
                sharpness = sharpness,
                angular = h.type == HoldType.LEDGE || h.type == HoldType.CRIMP || h.type == HoldType.PINCH
            )
        }

        bakeHeightAndNormalCache()
        bakeSunCastShadows()
        analyzeGeologicalSurface()
        rebuildRgbaBuffer()
    }

    /**
     * Natural cliff silhouette height:
     * - Inside climbing zone [0..worldWidth]: varied asymmetric summits, pinnacles, notches & ridges
     *   (never a flat horizontal cut, always >= worldHeight + 0.55f for safe anchors).
     * - Outside [0..worldWidth]: smoothly tapers down asymmetrically into flanking slopes, beaches,
     *   waterfalls, or lakeshells so there are zero straight vertical side cutoffs.
     */
    fun topRidgeHeightAt(x: Float): Float {
        val u = x / worldWidth
        val uClamped = u.coerceIn(0f, 1f)
        val crags = fbm2D(x * 0.42f + seed, 1.7f - seed * 0.4f, 3) - 0.5f

        val skylineOffset = when (formation) {
            RockFormationType.SANDSTONE_SLAB -> {
                val hump = exp(-((uClamped - 0.34f) / 0.44f).let { it * it })
                0.78f + hump * 1.45f + sin(uClamped * 4.8f + seed) * 0.36f
            }
            RockFormationType.TOWER_CHIMNEY -> {
                val leftTower = exp(-((uClamped - 0.24f) / 0.16f).let { it * it }) * 2.25f
                val rightTower = exp(-((uClamped - 0.80f) / 0.18f).let { it * it }) * 1.85f
                0.68f + leftTower + rightTower
            }
            RockFormationType.COASTAL_KARST -> {
                // High Mediterranean headland left curving down toward the sea on the right
                0.70f + (1f - uClamped) * 1.55f + sin(uClamped * 6.5f) * 0.28f
            }
            RockFormationType.LATERITE_GROTTO -> {
                // Domed jungle brow with a carved waterfall notch near u=0.88
                val brow = exp(-((uClamped - 0.42f) / 0.48f).let { it * it }) * 1.65f
                val notch = exp(-((uClamped - 0.90f) / 0.12f).let { it * it }) * 0.42f
                0.82f + brow - notch
            }
            RockFormationType.PONT_D_ARC_ARCH -> {
                // Sweeping Ardèche limestone ridge rising steadily toward Pont d'Arc on the right
                0.68f + uClamped * 1.75f + exp(-((uClamped - 0.78f) / 0.25f).let { it * it }) * 0.65f
            }
            RockFormationType.CANYON_GULLY -> {
                // V-cut central canyon chute between steep crimson rim walls
                0.66f + abs(uClamped - 0.48f) * 3.1f
            }
            RockFormationType.BASALT_CRACK -> {
                // Stepped volcanic crag plateau higher on the right, sloping toward boreal lake left
                val step = floor(uClamped * 5.0f) * 0.22f
                0.68f + uClamped * 1.15f + step
            }
            RockFormationType.MOAB_SPLITTER -> {
                // Twin sandstone castle fins flanking splitter cracks
                val finA = exp(-((uClamped - 0.28f) / 0.18f).let { it * it }) * 1.95f
                val finB = exp(-((uClamped - 0.72f) / 0.20f).let { it * it }) * 1.55f
                0.74f + finA + finB
            }
            RockFormationType.DOLOMITES_SPIRES -> {
                // Razor-sharp sawtooth Dolomite peaks!
                val p1 = exp(-((uClamped - 0.18f) / 0.13f).let { it * it }) * 2.55f
                val p2 = exp(-((uClamped - 0.56f) / 0.14f).let { it * it }) * 2.95f
                val p3 = exp(-((uClamped - 0.86f) / 0.12f).let { it * it }) * 2.10f
                0.72f + p1 + p2 + p3
            }
            RockFormationType.GRANITE_FLAKES -> {
                val dome = exp(-((uClamped - 0.58f) / 0.42f).let { it * it }) * 1.90f
                0.74f + dome + abs(cos(uClamped * 5.1f)) * 0.44f
            }
            RockFormationType.ALPINE_PILLAR -> {
                val pillar = exp(-((uClamped - 0.44f) / 0.30f).let { it * it }) * 2.35f
                0.72f + pillar
            }
            RockFormationType.ALPINE_ROOF -> {
                val hornL = exp(-((uClamped - 0.30f) / 0.17f).let { it * it }) * 2.45f
                val hornR = exp(-((uClamped - 0.74f) / 0.22f).let { it * it }) * 1.95f
                0.76f + hornL + hornR
            }
        }

        val ridgeCenter = (worldHeight + skylineOffset + crags * 1.05f).coerceAtLeast(worldHeight + 0.58f)

        // Asymmetric natural slope drop-off beyond [0..worldWidth] so left/right borders taper cleanly
        val (leftFloorH, rightFloorH, leftSpan, rightSpan) = when (formation) {
            RockFormationType.COASTAL_KARST -> floatArrayOf(1.9f, 0.25f, 8.8f, 6.2f)
            RockFormationType.LATERITE_GROTTO -> floatArrayOf(0.45f, 1.35f, 6.8f, 7.6f)
            RockFormationType.PONT_D_ARC_ARCH -> floatArrayOf(0.55f, 2.85f, 7.6f, 9.2f)
            RockFormationType.BASALT_CRACK -> floatArrayOf(0.35f, 1.65f, 6.8f, 9.0f)
            RockFormationType.DOLOMITES_SPIRES -> floatArrayOf(2.40f, 1.45f, 8.6f, 8.2f)
            RockFormationType.ALPINE_PILLAR -> floatArrayOf(0.40f, 1.95f, 7.2f, 8.4f)
            else -> floatArrayOf(1.25f, 0.95f, 8.2f, 8.6f)
        }

        return when {
            x < 0f -> {
                val t = ((-x) / leftSpan).coerceIn(0f, 1f)
                val smoothT = t * t * (3f - 2f * t)
                val roughSlope = crags * (1.25f - 0.65f * smoothT)
                (ridgeCenter * (1f - smoothT) + leftFloorH * smoothT + roughSlope).coerceAtLeast(0.25f)
            }
            x > worldWidth -> {
                val t = ((x - worldWidth) / rightSpan).coerceIn(0f, 1f)
                val smoothT = t * t * (3f - 2f * t)
                val roughSlope = crags * (1.25f - 0.65f * smoothT)
                (ridgeCenter * (1f - smoothT) + rightFloorH * smoothT + roughSlope).coerceAtLeast(0.25f)
            }
            else -> ridgeCenter
        }
    }

    /**
     * Smooth bounded wrap-back along top ridges & outer flank slopes so the rock curves back into landscape.
     */
    fun borderWrapOffset(x: Float, y: Float): Float {
        var wrap = 0f
        if (x < 0.25f) {
            val t = ((0.25f - x) / 6.2f).coerceIn(0f, 1.35f)
            wrap += t * t * 2.35f
        } else if (x > worldWidth - 0.25f) {
            val t = ((x - (worldWidth - 0.25f)) / 6.2f).coerceIn(0f, 1.35f)
            wrap += t * t * 2.35f
        }
        val ridgeY = topRidgeHeightAt(x)
        val crestStart = (ridgeY - 1.35f).coerceAtLeast(0.35f)
        if (y > crestStart) {
            val dy = ((y - crestStart) / max(0.75f, ridgeY - crestStart)).coerceIn(0f, 1.35f)
            wrap += dy * dy * 1.65f
        }
        return wrap
    }

    private fun bakeHeightAndNormalCache() {
        for (iy in 0 until mapHeight) {
            val y = (iy.toFloat() / (mapHeight - 1)) * worldHeight
            val rowOffset = iy * mapWidth
            for (ix in 0 until mapWidth) {
                val x = (ix.toFloat() / (mapWidth - 1)) * worldWidth
                cachedZ[rowOffset + ix] = rawBaseRockZ(x, y)
            }
        }
        val invDx = (mapWidth - 1) / worldWidth
        val invDy = (mapHeight - 1) / worldHeight
        for (f in sculptedFeatures) {
            val spanX = f.rx * 2.0f
            val spanY = f.ry * 2.0f
            val xMin = ((f.x - spanX) * invDx).toInt().coerceIn(0, mapWidth - 1)
            val xMax = ((f.x + spanX) * invDx).toInt().coerceIn(0, mapWidth - 1)
            val yMin = ((f.y - spanY) * invDy).toInt().coerceIn(0, mapHeight - 1)
            val yMax = ((f.y + spanY) * invDy).toInt().coerceIn(0, mapHeight - 1)
            for (iy in yMin..yMax) {
                val y = (iy.toFloat() / (mapHeight - 1)) * worldHeight
                val dy = (y - f.y) / f.ry
                val rowOffset = iy * mapWidth
                for (ix in xMin..xMax) {
                    val x = (ix.toFloat() / (mapWidth - 1)) * worldWidth
                    val dx = (x - f.x) / f.rx
                    val dist2 = if (f.angular) {
                        val ax = abs(dx)
                        val ay = abs(dy)
                        max(ax * ax, ay * ay) * 0.55f + (ax * ax + ay * ay) * 0.45f
                    } else {
                        dx * dx + dy * dy
                    }
                    if (dist2 < 3.6f) {
                        val step = if (dy > 0f) {
                            exp(-(dist2 * f.sharpness * 0.90f))
                        } else {
                            exp(-(dist2 * f.sharpness * 0.44f))
                        }
                        cachedZ[rowOffset + ix] += f.depth * step
                    }
                }
            }
        }
        val dxWorld = worldWidth / (mapWidth - 1)
        val dyWorld = worldHeight / (mapHeight - 1)
        for (iy in 0 until mapHeight) {
            val ym = (iy - 1).coerceAtLeast(0)
            val yp = (iy + 1).coerceAtMost(mapHeight - 1)
            for (ix in 0 until mapWidth) {
                val xm = (ix - 1).coerceAtLeast(0)
                val xp = (ix + 1).coerceAtMost(mapWidth - 1)
                val dzdx = (cachedZ[iy * mapWidth + xp] - cachedZ[iy * mapWidth + xm]) / ((xp - xm) * dxWorld)
                val dzdy = (cachedZ[yp * mapWidth + ix] - cachedZ[ym * mapWidth + ix]) / ((yp - ym) * dyWorld)
                val len = sqrt(dzdx * dzdx + dzdy * dzdy + 1f)
                val idx = iy * mapWidth + ix
                cachedNx[idx] = -dzdx / len
                cachedNy[idx] = -dzdy / len
                cachedNz[idx] = 1f / len
            }
        }
    }

    private fun bakeSunCastShadows() {
        val sun = Vec3(0.54f, 0.78f, 0.44f).normalized()
        val steps = shadowSteps.coerceIn(4, 18)
        val maxDist = 1.75f
        val stepLen = maxDist / steps
        for (iy in 0 until mapHeight) {
            val y0 = (iy.toFloat() / (mapHeight - 1)) * worldHeight
            for (ix in 0 until mapWidth) {
                val x0 = (ix.toFloat() / (mapWidth - 1)) * worldWidth
                val idx = iy * mapWidth + ix
                val z0 = cachedZ[idx]
                var maxOcclusion = 0f
                for (s in 1..steps) {
                    val dist = s * stepLen
                    val sx = x0 + sun.x * dist
                    val sy = y0 + sun.y * dist
                    if (sx < 0f || sx > worldWidth || sy < 0f || sy > worldHeight) break
                    val expectedZ = z0 + sun.z * dist
                    val rockZ = sampleCachedZBilinear(sx, sy)
                    val excess = rockZ - expectedZ
                    if (excess > 0.012f) {
                        val weight = 1f - (s.toFloat() / (steps + 1)) * 0.50f
                        val occ = (excess * 4.4f * weight).coerceIn(0f, 1f)
                        if (occ > maxOcclusion) maxOcclusion = occ
                    }
                }
                shadowMap[idx] = (1f - maxOcclusion * 0.78f).coerceIn(0.22f, 1.0f)
            }
        }
    }

    private fun sampleCachedZBilinear(x: Float, y: Float): Float {
        val fx = (x / worldWidth) * (mapWidth - 1)
        val fy = (y / worldHeight) * (mapHeight - 1)
        val ix = fx.toInt().coerceIn(0, mapWidth - 2)
        val iy = fy.toInt().coerceIn(0, mapHeight - 2)
        val tx = fx - ix
        val ty = fy - iy
        val r0 = iy * mapWidth
        val r1 = (iy + 1) * mapWidth
        val z0 = cachedZ[r0 + ix] + (cachedZ[r0 + ix + 1] - cachedZ[r0 + ix]) * tx
        val z1 = cachedZ[r1 + ix] + (cachedZ[r1 + ix + 1] - cachedZ[r1 + ix]) * tx
        return z0 + (z1 - z0) * ty
    }

    fun surfaceZ(x: Float, y: Float): Float {
        if (x < 0f || x > worldWidth || y < 0f || y > worldHeight) {
            return rawSurfaceZ(x, y) - borderWrapOffset(x, y)
        }
        val fx = (x / worldWidth) * (mapWidth - 1)
        val fy = (y / worldHeight) * (mapHeight - 1)
        val ix = fx.toInt().coerceIn(0, mapWidth - 2)
        val iy = fy.toInt().coerceIn(0, mapHeight - 2)
        val tx = fx - ix
        val ty = fy - iy
        val r0 = iy * mapWidth
        val r1 = (iy + 1) * mapWidth
        val z00 = cachedZ[r0 + ix]
        val z10 = cachedZ[r0 + ix + 1]
        val z01 = cachedZ[r1 + ix]
        val z11 = cachedZ[r1 + ix + 1]
        val z0 = z00 + (z10 - z00) * tx
        val z1 = z01 + (z11 - z01) * tx
        return z0 + (z1 - z0) * ty
    }

    private fun angularBlockField(x: Float, y: Float, freqX: Float, freqY: Float): Float {
        val raw = fbm2D(x * freqX + seed, y * freqY - seed, 3)
        // Sharper stepped rock fracture planes & flat angular facets (avoids blobby hills)
        val bands = 5.5f
        val scaled = raw * bands
        val stepped = floor(scaled) / bands
        val frac = scaled - floor(scaled)
        // Steep transition between facets so ledges catch crisp light edges
        val sharp = ((frac - 0.30f) / 0.40f).coerceIn(0f, 1f)
        val faceted = stepped + (sharp * sharp * (3f - 2f * sharp)) * (1f / bands)
        return faceted - 0.5f
    }

    private fun samplePhotoRelief(x: Float, y: Float): Float {
        val heights = photoHeights ?: return 0f
        if (photoWidth <= 1 || photoHeight <= 1) return 0f
        var u = (x * photoTileScale) % 1f
        var v = (y * photoTileScale) % 1f
        if (u < 0f) u += 1f
        if (v < 0f) v += 1f
        val px = (u * (photoWidth - 1)).toInt().coerceIn(0, photoWidth - 1)
        val py = ((1f - v) * (photoHeight - 1)).toInt().coerceIn(0, photoHeight - 1)
        return (heights[py * photoWidth + px] - 0.5f) * 0.14f
    }

    private fun rawBaseRockZ(x: Float, y: Float): Float {
        val clampedY = y.coerceIn(0f, worldHeight)
        val clampedX = x.coerceIn(-12f, worldWidth + 12f)
        val cx = worldWidth * 0.5f
        val nx = ((x - cx) / (worldWidth * 0.5f).coerceAtLeast(1f)).coerceIn(-2.0f, 2.0f)

        var z = sampleProfileZ(clampedY)

        // Subtle curved cliff buttress toward outer flanks
        val isWideCrag = worldWidth >= 12f
        z -= (nx * nx) * (if (isWideCrag) 0.32f else 0.54f)

        // Bold angular fracture planes (breaks up smooth blobby look!)
        z += angularBlockField(clampedX, clampedY, 0.42f, 0.48f) * 1.32f
        z += angularBlockField(clampedX * 1.7f, clampedY * 1.35f, 0.65f, 0.72f) * 0.32f
        z += (fbm2D(clampedX * 0.92f + seed * 1.3f, clampedY * 0.68f - seed, 3) - 0.5f) * 0.28f

        // Unique 3D macro-formation per climate zone
        when (formation) {
            RockFormationType.SANDSTONE_SLAB -> {
                // Horizontal Buntsandstein bedding ledges & sharp overhanging pockets
                val strata = floor(clampedY * 1.65f + sin(clampedX * 0.55f + seed) * 0.25f)
                val sFrac = (clampedY * 1.65f + sin(clampedX * 0.55f + seed) * 0.25f) - strata
                z += (if (sFrac > 0.72f) 0.26f else -0.06f) * (1f - (if (sFrac > 0.90f) (sFrac - 0.90f) * 6f else 0f).coerceIn(0f, 1f))
            }
            RockFormationType.TOWER_CHIMNEY -> {
                // Deep vertical Elbsandstein chimney / twin pillars with crisp side walls
                val chimney = exp(-((nx - 0.18f) * 3.8f).let { it * it })
                val pillar = exp(-((nx + 0.38f) * 2.6f).let { it * it })
                z -= chimney * 0.72f
                z += pillar * 0.60f
                val horizontalSeams = floor(clampedY * 1.4f)
                z += ((horizontalSeams % 2f) - 0.5f) * 0.16f
            }
            RockFormationType.COASTAL_KARST -> {
                // Sharp limestone overhangs, vertical tufa streaks & deep pockets
                val pockets = abs(valueNoise2D(clampedX * 1.65f + seed, clampedY * 1.75f) - 0.5f)
                z -= (1f - (pockets * 5.2f).coerceIn(0f, 1f)) * 0.24f
                z += angularBlockField(clampedX, clampedY * 0.5f, 1.35f, 0.45f) * 0.32f
            }
            RockFormationType.LATERITE_GROTTO -> {
                // Deep cavernous grotto bulge over lower splash zone with sharp stepped overhangs
                val grotto = exp(-((clampedY - worldHeight * 0.44f) * 0.55f).let { it * it })
                z -= grotto * 0.48f * (1f - abs(nx) * 0.6f).coerceIn(0f, 1f)
                val honey = abs(valueNoise2D(clampedX * 2.4f, clampedY * 2.4f) - 0.5f)
                z -= (1f - (honey * 5.4f).coerceIn(0f, 1f)) * 0.20f
            }
            RockFormationType.PONT_D_ARC_ARCH -> {
                // Stratified pale grey Ardèche limestone buttress with sharp horizontal ledge seam & crisp vertical fissures
                val strataBand = floor(clampedY * 1.25f)
                val strataFrac = clampedY * 1.25f - strataBand
                z += if (strataFrac < 0.14f) -0.18f else ((strataBand % 3f) - 1f) * 0.10f
                val fissure1 = abs(clampedX - (cx - 2.1f + sin(clampedY * 0.28f) * 0.22f))
                if (fissure1 < 0.30f) z -= (1f - fissure1 / 0.30f) * 0.34f
                z += angularBlockField(clampedX, clampedY, 0.62f, 0.42f) * 0.42f
            }
            RockFormationType.CANYON_GULLY -> {
                // Diagonal Red Canyon gully cutting across the cliff face
                val gullyDist = abs((clampedX - cx) - (clampedY - worldHeight * 0.5f) * 0.34f)
                z -= exp(-(gullyDist * 0.95f).let { it * it }) * 0.78f
                val band = floor(clampedY * 1.9f)
                z += ((band % 2f) - 0.5f) * 0.20f
            }
            RockFormationType.BASALT_CRACK -> {
                // Angular hexagonal-ish vertical basalt columns & deep vertical cracks
                val colId = floor(clampedX * 1.35f + sin(clampedY * 0.18f) * 0.16f)
                val colOffset = (hash2(colId.toInt(), 11) - 0.5f) * 0.48f
                val seamDist = abs(((clampedX * 1.35f + sin(clampedY * 0.18f) * 0.16f) - colId) - 0.5f)
                z += colOffset
                if (seamDist > 0.40f) z -= ((seamDist - 0.40f) / 0.10f) * 0.28f
            }
            RockFormationType.MOAB_SPLITTER -> {
                // Vertical twin splitter cracks slicing red desert sandstone
                val c1 = abs(clampedX - (cx - 1.3f + sin(clampedY * 0.42f) * 0.30f))
                val c2 = abs(clampedX - (cx + 1.5f + cos(clampedY * 0.36f) * 0.32f))
                if (c1 < 0.36f) z -= (1f - c1 / 0.36f) * 0.40f
                if (c2 < 0.36f) z -= (1f - c2 / 0.36f) * 0.38f
                z += angularBlockField(clampedX, clampedY, 0.58f, 0.28f) * 0.48f
            }
            RockFormationType.DOLOMITES_SPIRES -> {
                // Crisp vertical dolomitic dihedral towers & sharp horizontal bedding bands
                val spireRib = abs(sin((clampedX - cx) * 0.85f))
                z += (1f - spireRib) * 0.52f
                val bed = floor(clampedY * 1.85f)
                z += ((bed % 3f) - 1f) * 0.13f
                z += angularBlockField(clampedX, clampedY, 0.78f, 0.62f) * 0.44f
            }
            RockFormationType.GRANITE_FLAKES -> {
                // Crisp overlapping diagonal granite flakes & corner dihedrals
                val flake = (clampedX * 0.78f + clampedY * 0.54f)
                val fStep = flake - floor(flake)
                z += fStep * 0.24f - 0.12f
                val dihedral = abs(clampedX - cx)
                z += (dihedral * 0.13f).coerceAtMost(0.62f)
            }
            RockFormationType.ALPINE_PILLAR -> {
                // Towering Squamish/Bugaboos granite pillar with dramatic arêtes on flanks
                val ar = 1f - abs(nx * 1.15f).coerceIn(0f, 1f)
                z += ar * ar * 0.68f
                z += angularBlockField(clampedX, clampedY, 0.72f, 0.56f) * 0.52f
            }
            RockFormationType.ALPINE_ROOF -> {
                // Dramatic stepped alpine roof band cutting high across the wall
                val roofBand = exp(-((clampedY - worldHeight * 0.64f) * 0.85f).let { it * it })
                z += roofBand * 0.66f
                z += angularBlockField(clampedX, clampedY, 0.88f, 0.68f) * 0.54f
            }
        }

        // Sharp geological crack seams (common across all real rock)
        val crackNoise = abs(fbm2D(clampedX * 1.18f - seed * 0.5f, clampedY * 0.52f + seed, 3) - 0.5f)
        val ridge = (1f - (crackNoise * 3.4f).coerceIn(0f, 1f))
        z += (ridge * ridge) * 0.16f - if (crackNoise < 0.048f) 0.14f else 0f

        // 1:1 UV-synced luminance photo heightmap displacement!
        z += samplePhotoRelief(clampedX, clampedY)

        // Micro-crystalline rock relief
        z += (valueNoise2D(clampedX * 3.8f + seed, clampedY * 4.1f) - 0.5f) * 0.055f

        if (clampedY < 0.45f) {
            val groundT = 1f - (clampedY / 0.45f)
            z += groundT * groundT * 0.42f
        }

        return z
    }

    private fun rawSurfaceZ(x: Float, y: Float): Float {
        val clampedY = y.coerceIn(0f, worldHeight)
        val clampedX = x.coerceIn(-3f, worldWidth + 3f)
        var z = rawBaseRockZ(x, y)

        for (f in sculptedFeatures) {
            val dx = (clampedX - f.x) / f.rx
            val dy = (clampedY - f.y) / f.ry
            if (abs(dx) > 2.0f || abs(dy) > 2.0f) continue
            val dist2 = if (f.angular) {
                val ax = abs(dx); val ay = abs(dy)
                max(ax * ax, ay * ay) * 0.55f + (ax * ax + ay * ay) * 0.45f
            } else dx * dx + dy * dy
            if (dist2 < 3.6f) {
                val step = if (dy > 0f) {
                    exp(-(dist2 * f.sharpness * 0.90f))
                } else {
                    exp(-(dist2 * f.sharpness * 0.44f))
                }
                z += f.depth * step
            }
        }
        return z
    }

    private fun sampleProfileZ(y: Float): Float {
        val f = (y / worldHeight).coerceIn(0f, 1f) * (profileSamples - 1)
        val i0 = floor(f).toInt().coerceIn(0, profileSamples - 2)
        val t = f - i0
        return profileZ[i0] * (1f - t) + profileZ[i0 + 1] * t
    }

    fun surfaceNormal(x: Float, y: Float): Vec3 {
        if (x < 0f || x > worldWidth || y < 0f || y > worldHeight) {
            val eps = 0.09f
            val dzdx = (surfaceZ(x + eps, y) - surfaceZ(x - eps, y)) / (2f * eps)
            val dzdy = (surfaceZ(x, y + eps) - surfaceZ(x, y - eps)) / (2f * eps)
            return Vec3(-dzdx, -dzdy, 1f).normalized()
        }
        val fx = (x / worldWidth) * (mapWidth - 1)
        val fy = (y / worldHeight) * (mapHeight - 1)
        val ix = fx.toInt().coerceIn(0, mapWidth - 2)
        val iy = fy.toInt().coerceIn(0, mapHeight - 2)
        val tx = fx - ix
        val ty = fy - iy
        val i00 = iy * mapWidth + ix
        val i10 = i00 + 1
        val i01 = i00 + mapWidth
        val i11 = i01 + 1

        val nx0 = cachedNx[i00] + (cachedNx[i10] - cachedNx[i00]) * tx
        val nx1 = cachedNx[i01] + (cachedNx[i11] - cachedNx[i01]) * tx
        val ny0 = cachedNy[i00] + (cachedNy[i10] - cachedNy[i00]) * tx
        val ny1 = cachedNy[i01] + (cachedNy[i11] - cachedNy[i01]) * tx
        val nz0 = cachedNz[i00] + (cachedNz[i10] - cachedNz[i00]) * tx
        val nz1 = cachedNz[i01] + (cachedNz[i11] - cachedNz[i01]) * tx
        return Vec3(
            nx0 + (nx1 - nx0) * ty,
            ny0 + (ny1 - ny0) * ty,
            nz0 + (nz1 - nz0) * ty
        ).normalized()
    }

    private fun surfaceCurvature(x: Float, y: Float): Float {
        val eps = 0.14f
        val zc = surfaceZ(x, y)
        val avg = (
            surfaceZ(x + eps, y) + surfaceZ(x - eps, y) +
                surfaceZ(x, y + eps) + surfaceZ(x, y - eps)
            ) * 0.25f
        return ((zc - avg) * 7.8f).coerceIn(-1f, 1f)
    }

    private fun analyzeGeologicalSurface() {
        for (iy in 0 until mapHeight) {
            val y = (iy.toFloat() / (mapHeight - 1)) * worldHeight
            for (ix in 0 until mapWidth) {
                val x = (ix.toFloat() / (mapWidth - 1)) * worldWidth
                val idx = iy * mapWidth + ix
                val n = surfaceNormal(x, y)
                val curv = surfaceCurvature(x, y)
                curvatureMap[idx] = curv

                val plateFactor = ((n.y - 0.02f) / 0.62f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                val edgeFactor = ((curv - 0.08f) / 0.48f).coerceIn(0f, 1f)
                val sideFactor = (abs(n.x) - 0.16f).coerceIn(0f, 0.72f) * 0.68f
                val smoothPenalty = if (abs(curv) < 0.14f && n.y < 0.12f && abs(n.x) < 0.24f) 0.16f else 0f
                val overhangPenalty = ((-n.y - 0.02f) * 0.85f).coerceIn(0f, 0.42f)
                val mineralGrain = valueNoise2D(x * 4.2f, y * 4.2f) * 0.05f

                val rawGrip = (0.10f + plateFactor * 0.78f + edgeFactor * 0.34f + sideFactor + mineralGrain - smoothPenalty - overhangPenalty)
                    .coerceIn(0.05f, 0.98f)
                naturalGrip[idx] = rawGrip

                val chalkHint = if (rawGrip > 0.60f && (curv > 0.12f || n.y > 0.28f)) {
                    ((rawGrip - 0.56f) * 1.45f).coerceIn(0f, 0.72f)
                } else 0f
                chalkMap[idx] = chalkHint
            }
        }
    }

    fun applyBrush(worldX: Float, worldY: Float, radiusMeters: Float, strength: Float, mode: BrushMode) {
        val r = radiusMeters.coerceIn(0.18f, 1.35f)
        val xMin = ((worldX - r) / worldWidth * (mapWidth - 1)).toInt().coerceIn(0, mapWidth - 1)
        val xMax = ((worldX + r) / worldWidth * (mapWidth - 1)).toInt().coerceIn(0, mapWidth - 1)
        val yMin = ((worldY - r) / worldHeight * (mapHeight - 1)).toInt().coerceIn(0, mapHeight - 1)
        val yMax = ((worldY + r) / worldHeight * (mapHeight - 1)).toInt().coerceIn(0, mapHeight - 1)
        var changed = false
        for (iy in yMin..yMax) {
            val ty = (iy.toFloat() / (mapHeight - 1)) * worldHeight
            val dy = ty - worldY
            for (ix in xMin..xMax) {
                val tx = (ix.toFloat() / (mapWidth - 1)) * worldWidth
                val dx = tx - worldX
                val dist = hypot(dx, dy)
                if (dist > r) continue
                val falloff = 1f - dist / r
                val smooth = falloff * falloff * (3f - 2f * falloff)
                val idx = iy * mapWidth + ix
                val featureAffinity = (0.72f + (curvatureMap[idx] + 0.2f).coerceIn(0f, 1f) * 0.65f)
                when (mode) {
                    BrushMode.GRIP_PLUS -> {
                        brushDelta[idx] = (brushDelta[idx] + smooth * strength * 0.24f * featureAffinity).coerceIn(-0.45f, 0.58f)
                        chalkMap[idx] = (chalkMap[idx] + smooth * strength * 0.36f * featureAffinity).coerceIn(0f, 1f)
                    }
                    BrushMode.GRIP_MINUS -> {
                        brushDelta[idx] = (brushDelta[idx] - smooth * strength * 0.24f).coerceIn(-0.45f, 0.58f)
                        chalkMap[idx] = (chalkMap[idx] - smooth * strength * 0.38f).coerceIn(0f, 1f)
                    }
                    BrushMode.CHALK_ONLY -> {
                        chalkMap[idx] = (chalkMap[idx] + smooth * strength * 0.40f).coerceIn(0f, 1f)
                        brushDelta[idx] = (brushDelta[idx] + smooth * strength * 0.08f).coerceIn(-0.45f, 0.58f)
                    }
                }
                changed = true
            }
        }
        if (changed) rebuildRgbaBuffer()
    }

    fun resetBrushToAuto() {
        brushDelta.fill(0f)
        analyzeGeologicalSurface()
        rebuildRgbaBuffer()
    }

    fun exportBrushState(): FloatArray = brushDelta.copyOf()
    fun exportChalkState(): FloatArray = chalkMap.copyOf()

    fun importBrushState(savedDelta: FloatArray, savedChalk: FloatArray?) {
        if (savedDelta.size == brushDelta.size) {
            System.arraycopy(savedDelta, 0, brushDelta, 0, brushDelta.size)
        }
        if (savedChalk != null && savedChalk.size == chalkMap.size) {
            System.arraycopy(savedChalk, 0, chalkMap, 0, chalkMap.size)
        }
        rebuildRgbaBuffer()
    }

    fun markTextureUploaded() {
        textureDirty = false
    }

    private fun rebuildRgbaBuffer() {
        var o = 0
        for (i in naturalGrip.indices) {
            val grip = (naturalGrip[i] + brushDelta[i]).coerceIn(0.12f, 1.0f)
            val chalk = chalkMap[i].coerceIn(0f, 1f)
            val edge = (curvatureMap[i] * 0.5f + 0.5f).coerceIn(0f, 1f)
            val castShadow = shadowMap[i].coerceIn(0f, 1f)
            rgbaBytes[o++] = (grip * 255f).toInt().toByte()
            rgbaBytes[o++] = (chalk * 255f).toInt().toByte()
            rgbaBytes[o++] = (edge * 255f).toInt().toByte()
            rgbaBytes[o++] = (castShadow * 255f).toInt().toByte()
        }
        textureDirty = true
    }

    fun sampleSurface(worldX: Float, worldY: Float): SurfaceSample {
        val x = worldX.coerceIn(0f, worldWidth)
        val y = worldY.coerceIn(0f, worldHeight)
        val fx = (x / worldWidth) * (mapWidth - 1)
        val fy = (y / worldHeight) * (mapHeight - 1)
        val ix = fx.toInt().coerceIn(0, mapWidth - 2)
        val iy = fy.toInt().coerceIn(0, mapHeight - 2)
        val tx = fx - ix
        val ty = fy - iy
        val i00 = iy * mapWidth + ix
        val i10 = i00 + 1
        val i01 = i00 + mapWidth
        val i11 = i01 + 1

        fun bilerp(arr: FloatArray): Float {
            val a = arr[i00] + (arr[i10] - arr[i00]) * tx
            val b = arr[i01] + (arr[i11] - arr[i01]) * tx
            return a + (b - a) * ty
        }

        val z = surfaceZ(x, y)
        val n = surfaceNormal(x, y)
        val curv = bilerp(curvatureMap)
        val grip = (bilerp(naturalGrip) + bilerp(brushDelta)).coerceIn(0.12f, 1.0f)
        val chalk = bilerp(chalkMap).coerceIn(0f, 1f)
        val slopeDeg = (90f - Math.toDegrees(kotlin.math.asin(n.y.coerceIn(-1f, 1f).toDouble())).toFloat()).toInt()
        val name = when {
            grip >= 0.80f && n.y > 0.14f -> "Vorsprung"
            grip >= 0.72f && curv > 0.16f -> "Felskante"
            slopeDeg >= 108 -> "Überhang"
            grip >= 0.56f && curv < -0.10f -> "Riss / Fuge"
            grip >= 0.54f -> "Leiste"
            grip >= 0.38f -> "Reibung"
            else -> "Glattfels"
        }
        return SurfaceSample(z, n, curv, grip, chalk, slopeDeg, name)
    }

    fun sampleDirectionalGrip(
        worldX: Float,
        worldY: Float,
        forceOnRockDir: Vec3,
        isHand: Boolean
    ): DirectionalGripResult {
        val x = worldX.coerceIn(0f, worldWidth)
        val y = worldY.coerceIn(0f, worldHeight)
        val fDir = forceOnRockDir.normalized()
        val resistTarget = Vec3(-fDir.x, -fDir.y, -fDir.z)

        val fx = (x / worldWidth) * (mapWidth - 1)
        val fy = (y / worldHeight) * (mapHeight - 1)
        val ix = fx.toInt().coerceIn(0, mapWidth - 1)
        val iy = fy.toInt().coerceIn(0, mapHeight - 1)
        val idx = iy * mapWidth + ix

        val centerN = surfaceNormal(x, y)
        val centerResist = centerN.dot(resistTarget)
        val curv = curvatureMap[idx]
        val chalk = chalkMap[idx].coerceIn(0f, 1f)
        val brushBonus = brushDelta[idx]

        val patchR = if (isHand) 0.085f else 0.060f
        var neighborSum = 0f
        var bestResist = centerResist
        val samples = arrayOf(
            surfaceNormal((x + patchR).coerceIn(0f, worldWidth), y),
            surfaceNormal((x - patchR).coerceIn(0f, worldWidth), y),
            surfaceNormal(x, (y + patchR).coerceIn(0f, worldHeight)),
            surfaceNormal(x, (y - patchR).coerceIn(0f, worldHeight))
        )
        for (sn in samples) {
            val sr = sn.dot(resistTarget).coerceIn(0f, 1f)
            neighborSum += sr
            if (sr > bestResist) bestResist = sr
        }
        val avgNeighborResist = neighborSum * 0.25f
        val effectiveResist = (centerResist.coerceIn(0f, 1f) * 0.65f + avgNeighborResist * 0.35f).coerceIn(0f, 1f)

        val sizeFactor = if (bestResist > 0.08f) {
            (0.32f + (avgNeighborResist / bestResist.coerceAtLeast(0.18f)).coerceIn(0f, 1f) * 0.68f).coerceIn(0.32f, 1.0f)
        } else 0.35f

        val angleToPlaneDeg = Math.toDegrees(kotlin.math.asin(centerResist.coerceIn(-1f, 1f).toDouble())).toInt()
        val lipBonus = if (isHand && curv > 0.14f) ((curv - 0.14f) * 0.52f).coerceIn(0f, 0.28f) else 0f
        val mechanicalGrip = (Math.pow(effectiveResist.toDouble(), 0.78).toFloat() * sizeFactor) + lipBonus
        val smearBase = if (isHand) 0.04f else 0.15f
        val chalkBoost = if (mechanicalGrip > 0.08f || !isHand) chalk * 0.12f else chalk * 0.04f
        val finalGrip = (mechanicalGrip + smearBase + chalkBoost + brushBonus * 0.65f).coerceIn(0f, 1.0f)
        val minThreshold = if (isHand) 0.28f else 0.22f
        val canGrab = finalGrip >= minThreshold

        val isLateralForce = abs(fDir.x) > 0.42f
        val label = when {
            !canGrab && angleToPlaneDeg in -12..14 -> "Senkrecht (kein Halt)"
            !canGrab && sizeFactor < 0.52f -> "Zu klein"
            !canGrab -> "Zu wenig Grip"
            angleToPlaneDeg >= 55 && sizeFactor >= 0.68f -> "Fläche ${angleToPlaneDeg}°"
            isLateralForce && abs(centerN.x) >= 0.34f -> "Seitengriff ${angleToPlaneDeg}°"
            curv > 0.16f -> "Kante ${angleToPlaneDeg}°"
            else -> "Reibung ${angleToPlaneDeg}°"
        }
        return DirectionalGripResult(finalGrip, angleToPlaneDeg, sizeFactor, effectiveResist, canGrab, label)
    }

    fun settleOnNearestFeature(target: Vec2, radius: Float = 0.08f): Vec2 {
        var bestPos = target
        var bestScore = sampleSurface(target.x, target.y).grip
        val angles = 8
        for (a in 0 until angles) {
            val theta = (a.toFloat() / angles) * (2f * PI.toFloat())
            val cx = (target.x + cos(theta) * radius).coerceIn(0.45f, worldWidth - 0.45f)
            val cy = (target.y + sin(theta) * radius).coerceIn(0.25f, worldHeight - 0.25f)
            val s = sampleSurface(cx, cy)
            val score = s.grip - radius * 0.6f
            if (score > bestScore) {
                bestScore = score
                bestPos = Vec2(cx, cy)
            }
        }
        return bestPos
    }

    fun raycast(origin: Vec3, dir: Vec3, maxDist: Float = 28f): Vec3? {
        val d = dir.normalized()
        var prevT = 0f
        var prevDiff = origin.z - surfaceZ(origin.x, origin.y)
        val step = 0.16f
        var t = step
        while (t <= maxDist) {
            val p = origin + d * t
            if (p.y >= -0.2f && p.y <= worldHeight + 0.3f && p.x >= -0.8f && p.x <= worldWidth + 0.8f) {
                val diff = p.z - surfaceZ(p.x, p.y)
                if (prevDiff > 0f && diff <= 0f) {
                    var lo = prevT
                    var hi = t
                    repeat(7) {
                        val mid = (lo + hi) * 0.5f
                        val mp = origin + d * mid
                        if (mp.z - surfaceZ(mp.x, mp.y) > 0f) lo = mid else hi = mid
                    }
                    val hit = origin + d * ((lo + hi) * 0.5f)
                    return Vec3(
                        hit.x.coerceIn(0f, worldWidth),
                        hit.y.coerceIn(0f, worldHeight),
                        surfaceZ(hit.x, hit.y)
                    )
                }
                prevDiff = diff
            }
            prevT = t
            t += step
        }
        return null
    }

    private fun hash2(ix: Int, iy: Int): Float {
        var n = ix * 374761393 + iy * 668265263
        n = (n xor (n shr 13)) * 1274126177
        n = n xor (n shr 16)
        return ((n and 0x7fffffff).toFloat() / 2147483647f)
    }

    private fun valueNoise2D(x: Float, y: Float): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val u = fx * fx * (3f - 2f * fx)
        val v = fy * fy * (3f - 2f * fy)
        val a = hash2(ix, iy)
        val b = hash2(ix + 1, iy)
        val c = hash2(ix, iy + 1)
        val d = hash2(ix + 1, iy + 1)
        return (a * (1f - u) + b * u) * (1f - v) + (c * (1f - u) + d * u) * v
    }

    private fun fbm2D(x: Float, y: Float, octaves: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += valueNoise2D(x * freq, y * freq) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2.04f
        }
        return if (norm > 0f) sum / norm else 0.5f
    }
}
