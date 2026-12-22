package com.example.engine3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class MeshData(
    val vertices: FloatArray, // interleaved: x, y, z, nx, ny, nz, u, v (8 floats)
    val indices: ShortArray = ShortArray(0),
    val indexCount: Int = indices.size,
    val intIndices: IntArray? = null
)

object MeshBuilders {
    const val STRIDE_FLOATS = 8
    const val STRIDE_BYTES = STRIDE_FLOATS * 4

    /**
     * Generates a dense photorealistic 3D cliff mesh directly from [RockSurfaceField].
     * Natural tapering silhouette: organic undulating top ridges & curving side talus wings
     * so the rock face merges smoothly into terrain and sky with ZERO straight rectangular borders.
     * Supports 32-bit indices automatically when vertex count exceeds 32,000.
     */
    fun buildCliffMesh(
        field: RockSurfaceField,
        cols: Int = if (field.worldWidth >= 20f) 168 else 112,
        rows: Int = 96
    ): MeshData {
        val sidePad = (field.worldWidth * 0.65f).coerceIn(8.2f, 13.8f)
        val xMin = -sidePad
        val xMax = field.worldWidth + sidePad
        val yMin = -0.55f

        val vertCount = (cols + 1) * (rows + 1)
        val vertices = FloatArray(vertCount * STRIDE_FLOATS)
        val useInt = vertCount > 32000
        val shortInds = if (useInt) ShortArray(0) else ShortArray(cols * rows * 6)
        val intInds = if (useInt) IntArray(cols * rows * 6) else null

        var vi = 0
        for (r in 0..rows) {
            val vFrac = r.toFloat() / rows
            for (c in 0..cols) {
                val uFrac = c.toFloat() / cols
                val baseX = xMin + uFrac * (xMax - xMin)
                // Wide natural flank sweep & inward taper toward upper crag ridge
                val heightTaper = (1f - vFrac * vFrac * 0.10f)
                val centerX = field.worldWidth * 0.5f
                val waveX = sin(vFrac * 6.8f + baseX * 0.34f) * 0.42f * (abs(baseX - centerX) / (field.worldWidth * 0.55f + sidePad)).coerceIn(0f, 1f)
                val x = centerX + (baseX - centerX) * heightTaper + waveX

                // Natural undulating ridge silhouette along the top (no horizontal straight cut!)
                val localTopY = field.topRidgeHeightAt(x)
                val y = yMin + vFrac * (localTopY - yMin)

                // Softly roll top crest backward into skyline depth so there is never a knife-flat lip
                val crestPullback = if (vFrac > 0.86f) {
                    val ct = (vFrac - 0.86f) / 0.14f
                    ct * ct * 0.95f
                } else 0f
                val z = field.surfaceZ(x, y) - crestPullback
                val n = field.surfaceNormal(x, y)

                val u = (x / field.worldWidth).coerceIn(0f, 1f)
                val v = (y / field.worldHeight).coerceIn(0f, 1f)

                vertices[vi++] = x
                vertices[vi++] = y
                vertices[vi++] = z
                vertices[vi++] = n.x
                vertices[vi++] = n.y
                vertices[vi++] = n.z
                vertices[vi++] = u
                vertices[vi++] = v
            }
        }

        // Recompute crisp boundary normals along curved tapered ridges/flanks
        val stride = cols + 1
        var ii = 0
        if (useInt && intInds != null) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val i0 = r * stride + c
                    val i1 = i0 + 1
                    val i2 = (r + 1) * stride + c
                    val i3 = i2 + 1
                    intInds[ii++] = i0; intInds[ii++] = i1; intInds[ii++] = i2
                    intInds[ii++] = i1; intInds[ii++] = i3; intInds[ii++] = i2
                }
            }
            return MeshData(vertices = vertices, indices = shortInds, indexCount = intInds.size, intIndices = intInds)
        } else {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val i0 = (r * stride + c).toShort()
                    val i1 = (r * stride + c + 1).toShort()
                    val i2 = ((r + 1) * stride + c).toShort()
                    val i3 = ((r + 1) * stride + c + 1).toShort()
                    shortInds[ii++] = i0; shortInds[ii++] = i1; shortInds[ii++] = i2
                    shortInds[ii++] = i1; shortInds[ii++] = i3; shortInds[ii++] = i2
                }
            }
            return MeshData(vertices = vertices, indices = shortInds, indexCount = shortInds.size)
        }
    }

    fun buildSphere(stacks: Int = 16, slices: Int = 22): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            val v = i.toFloat() / stacks
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                val x = (cos(theta) * sinP).toFloat()
                val y = cosP
                val z = (sin(theta) * sinP).toFloat()
                val u = j.toFloat() / slices
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(u); verts.add(v)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun buildCylinder(slices: Int = 16): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..1) {
            val y = i.toFloat()
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                val x = cos(theta).toFloat()
                val z = sin(theta).toFloat()
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(x); verts.add(0f); verts.add(z)
                verts.add(j.toFloat() / slices); verts.add(y)
            }
        }
        val stride = slices + 1
        for (j in 0 until slices) {
            val a = j.toShort()
            val b = (j + 1).toShort()
            val c = (stride + j).toShort()
            val d = (stride + j + 1).toShort()
            inds.add(a); inds.add(c); inds.add(b)
            inds.add(b); inds.add(c); inds.add(d)
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun buildTaperedLimb(bottomRadius: Float, topRadius: Float, slices: Int = 16): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val slopeY = bottomRadius - topRadius
        val normLen = sqrt(1f + slopeY * slopeY)
        val ny = slopeY / normLen
        val nr = 1f / normLen
        val radii = floatArrayOf(bottomRadius, topRadius)
        for (i in 0..1) {
            val y = i.toFloat()
            val rad = radii[i]
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                val cx = cos(theta).toFloat()
                val cz = sin(theta).toFloat()
                verts.add(cx * rad); verts.add(y); verts.add(cz * rad)
                verts.add(cx * nr); verts.add(ny); verts.add(cz * nr)
                verts.add(j.toFloat() / slices); verts.add(y)
            }
        }
        val stride = slices + 1
        for (j in 0 until slices) {
            val a = j.toShort()
            val b = (j + 1).toShort()
            val c = (stride + j).toShort()
            val d = (stride + j + 1).toShort()
            inds.add(a); inds.add(c); inds.add(b)
            inds.add(b); inds.add(c); inds.add(d)
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun buildBox(): MeshData {
        val p = 0.5f
        val faces = arrayOf(
            Pair(Vec3(0f, 0f, 1f), arrayOf(Vec3(-p, -p, p), Vec3(p, -p, p), Vec3(p, p, p), Vec3(-p, p, p))),
            Pair(Vec3(0f, 0f, -1f), arrayOf(Vec3(p, -p, -p), Vec3(-p, -p, -p), Vec3(-p, p, -p), Vec3(p, p, -p))),
            Pair(Vec3(0f, 1f, 0f), arrayOf(Vec3(-p, p, p), Vec3(p, p, p), Vec3(p, p, -p), Vec3(-p, p, -p))),
            Pair(Vec3(0f, -1f, 0f), arrayOf(Vec3(-p, -p, -p), Vec3(p, -p, -p), Vec3(p, -p, p), Vec3(-p, -p, p))),
            Pair(Vec3(1f, 0f, 0f), arrayOf(Vec3(p, -p, p), Vec3(p, -p, -p), Vec3(p, p, -p), Vec3(p, p, p))),
            Pair(Vec3(-1f, 0f, 0f), arrayOf(Vec3(-p, -p, -p), Vec3(-p, -p, p), Vec3(-p, p, p), Vec3(-p, p, -p)))
        )
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        var base = 0
        for ((n, corners) in faces) {
            val uvs = arrayOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)
            corners.forEachIndexed { idx, c ->
                verts.add(c.x); verts.add(c.y); verts.add(c.z)
                verts.add(n.x); verts.add(n.y); verts.add(n.z)
                verts.add(uvs[idx].first); verts.add(uvs[idx].second)
            }
            inds.add(base.toShort()); inds.add((base + 1).toShort()); inds.add((base + 2).toShort())
            inds.add(base.toShort()); inds.add((base + 2).toShort()); inds.add((base + 3).toShort())
            base += 4
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun buildCone(slices: Int = 14): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val apex = Vec3(0f, 1f, 0f)
        for (j in 0..slices) {
            val a = (2.0 * PI * j / slices).toFloat()
            val ca = cos(a); val sa = sin(a)
            val n = Vec3(ca, 0.45f, sa).normalized()
            verts.add(ca); verts.add(0f); verts.add(sa)
            verts.add(n.x); verts.add(n.y); verts.add(n.z)
            verts.add(j.toFloat() / slices); verts.add(0f)
        }
        val apexStart = (verts.size / STRIDE_FLOATS).toShort()
        for (j in 0..slices) {
            val a = (2.0 * PI * (j + 0.5f) / slices).toFloat()
            val n = Vec3(cos(a), 0.55f, sin(a)).normalized()
            verts.add(apex.x); verts.add(apex.y); verts.add(apex.z)
            verts.add(n.x); verts.add(n.y); verts.add(n.z)
            verts.add(j.toFloat() / slices); verts.add(1f)
        }
        for (j in 0 until slices) {
            inds.add(j.toShort()); inds.add((j + 1).toShort()); inds.add((apexStart + j).toShort())
        }
        val centerIdx = (verts.size / STRIDE_FLOATS).toShort()
        verts.add(0f); verts.add(0f); verts.add(0f)
        verts.add(0f); verts.add(-1f); verts.add(0f)
        verts.add(0.5f); verts.add(0.5f)
        for (j in 0 until slices) {
            inds.add(centerIdx); inds.add((j + 1).toShort()); inds.add(j.toShort())
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun buildMountainBackdrop(): MeshData {
        val segs = 72
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val ridgeHs = FloatArray(segs + 1)
        val ridgeZs = FloatArray(segs + 1)
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val ridgeH = 6.2f + abs(sin(t * 11.2f)) * 5.6f + cos(t * 23.0f) * 2.2f + sin(t * 41.0f) * 0.9f
            ridgeHs[i] = ridgeH
            ridgeZs[i] = -20.5f - abs(t - 0.5f) * 5.0f + sin(t * 17.0f) * 1.8f
        }
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val x = -34f + t * 84f
            val h = ridgeHs[i]
            val z = ridgeZs[i]
            val hPrev = ridgeHs[(i - 1).coerceAtLeast(0)]
            val hNext = ridgeHs[(i + 1).coerceAtMost(segs)]
            val slopeX = (hPrev - hNext) * 0.25f
            val nTop = Vec3(slopeX, 0.58f, 0.80f).normalized()
            val nBot = Vec3(slopeX * 0.6f, 0.24f, 0.96f).normalized()
            verts.add(x); verts.add(-9f); verts.add(z + 3.0f)
            verts.add(nBot.x); verts.add(nBot.y); verts.add(nBot.z)
            verts.add(t * 3.0f); verts.add(0f)
            verts.add(x); verts.add(h); verts.add(z)
            verts.add(nTop.x); verts.add(nTop.y); verts.add(nTop.z)
            verts.add(t * 3.0f); verts.add(1.4f)
        }
        for (i in 0 until segs) {
            val a = (i * 2).toShort()
            val b = (i * 2 + 1).toShort()
            val c = (i * 2 + 2).toShort()
            val d = (i * 2 + 3).toShort()
            inds.add(a); inds.add(c); inds.add(b)
            inds.add(b); inds.add(c); inds.add(d)
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    fun buildSmoothRopeTube(
        controlPoints: List<Vec3>,
        radius: Float = 0.0125f,
        radialSlices: Int = 8,
        subdivisionsPerSpan: Int = 6,
        uvRepeatPerMeter: Float = 6.5f
    ): MeshData {
        if (controlPoints.size < 2) return MeshData(FloatArray(0), ShortArray(0), 0)
        val n = controlPoints.size
        val maxSamples = (n - 1) * subdivisionsPerSpan + 1
        val sx = FloatArray(maxSamples)
        val sy = FloatArray(maxSamples)
        val sz = FloatArray(maxSamples)
        var ringCount = 0
        for (i in 0 until n - 1) {
            val p0 = controlPoints[(i - 1).coerceAtLeast(0)]
            val p1 = controlPoints[i]
            val p2 = controlPoints[i + 1]
            val p3 = controlPoints[(i + 2).coerceAtMost(n - 1)]
            val steps = if (i == n - 2) subdivisionsPerSpan else subdivisionsPerSpan - 1
            for (s in 0..steps) {
                val t = s.toFloat() / subdivisionsPerSpan
                val t2 = t * t
                val t3 = t2 * t
                sx[ringCount] = 0.5f * ((2f * p1.x) + (-p0.x + p2.x) * t + (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 + (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3)
                sy[ringCount] = 0.5f * ((2f * p1.y) + (-p0.y + p2.y) * t + (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 + (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3)
                sz[ringCount] = 0.5f * ((2f * p1.z) + (-p0.z + p2.z) * t + (2f * p0.z - 5f * p1.z + 4f * p2.z - p3.z) * t2 + (-p0.z + 3f * p1.z - 3f * p2.z + p3.z) * t3)
                ringCount++
            }
        }

        val strideVerts = radialSlices + 1
        val vertCount = ringCount * strideVerts
        val verts = FloatArray(vertCount * STRIDE_FLOATS)
        val inds = ShortArray((ringCount - 1) * radialSlices * 6)

        val cosTbl = FloatArray(strideVerts)
        val sinTbl = FloatArray(strideVerts)
        val uTbl = FloatArray(strideVerts)
        for (j in 0..radialSlices) {
            val theta = (2.0 * PI * j / radialSlices).toFloat()
            cosTbl[j] = cos(theta); sinTbl[j] = sin(theta); uTbl[j] = j.toFloat() / radialSlices
        }

        var tx = sx[1] - sx[0]; var ty = sy[1] - sy[0]; var tz = sz[1] - sz[0]
        var tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
        tx /= tLen; ty /= tLen; tz /= tLen

        val rx = if (abs(tz) < 0.85f) 0f else 1f
        val rz = if (abs(tz) < 0.85f) 1f else 0f
        var nx0 = -rz * ty; var ny0 = rz * tx - rx * tz; var nz0 = rx * ty
        val nLen = sqrt(nx0 * nx0 + ny0 * ny0 + nz0 * nz0).coerceAtLeast(1e-5f)
        nx0 /= nLen; ny0 /= nLen; nz0 /= nLen
        var bx0 = ty * nz0 - tz * ny0; var by0 = tz * nx0 - tx * nz0; var bz0 = tx * ny0 - ty * nx0
        var arcLen = 0f

        var vi = 0
        for (i in 0 until ringCount) {
            val px = sx[i]; val py = sy[i]; val pz = sz[i]
            if (i > 0) {
                val dx = px - sx[i - 1]; val dy = py - sy[i - 1]; val dz = pz - sz[i - 1]
                arcLen += sqrt(dx * dx + dy * dy + dz * dz)
                val ia = (i - 1).coerceAtLeast(0)
                val ib = (i + 1).coerceAtMost(ringCount - 1)
                tx = sx[ib] - sx[ia]; ty = sy[ib] - sy[ia]; tz = sz[ib] - sz[ia]
                tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
                tx /= tLen; ty /= tLen; tz /= tLen
                val dot = nx0 * tx + ny0 * ty + nz0 * tz
                val pnx = nx0 - tx * dot; val pny = ny0 - ty * dot; val pnz = nz0 - tz * dot
                val pLen = sqrt(pnx * pnx + pny * pny + pnz * pnz)
                if (pLen > 1e-4f) {
                    nx0 = pnx / pLen; ny0 = pny / pLen; nz0 = pnz / pLen
                    bx0 = ty * nz0 - tz * ny0; by0 = tz * nx0 - tx * nz0; bz0 = tx * ny0 - ty * nx0
                }
            }
            val vCoord = arcLen * uvRepeatPerMeter
            for (j in 0..radialSlices) {
                val ct = cosTbl[j]; val st = sinTbl[j]
                val nx = nx0 * ct + bx0 * st
                val ny = ny0 * ct + by0 * st
                val nz = nz0 * ct + bz0 * st
                verts[vi++] = px + nx * radius
                verts[vi++] = py + ny * radius
                verts[vi++] = pz + nz * radius
                verts[vi++] = nx; verts[vi++] = ny; verts[vi++] = nz
                verts[vi++] = uTbl[j]; verts[vi++] = vCoord
            }
        }

        var ii = 0
        for (i in 0 until ringCount - 1) {
            val rowA = i * strideVerts
            val rowB = (i + 1) * strideVerts
            for (j in 0 until radialSlices) {
                val a = (rowA + j).toShort()
                val b = (rowA + j + 1).toShort()
                val c = (rowB + j).toShort()
                val d = (rowB + j + 1).toShort()
                inds[ii++] = a; inds[ii++] = b; inds[ii++] = c
                inds[ii++] = b; inds[ii++] = d; inds[ii++] = c
            }
        }
        return MeshData(verts, inds, ii)
    }

    /**
     * Builds a smooth tapered ribbon strip following a curved 3D path (used for route preview arcs in CragView).
     */
    fun buildRouteRibbon(points: List<Vec3>, halfWidth: Float = 0.045f): MeshData {
        if (points.size < 2) return MeshData(FloatArray(0), ShortArray(0), 0)
        val n = points.size
        val verts = FloatArray(n * 2 * STRIDE_FLOATS)
        val inds = ShortArray((n - 1) * 6)
        var vi = 0
        for (i in 0 until n) {
            val p = points[i]
            val pPrev = points[(i - 1).coerceAtLeast(0)]
            val pNext = points[(i + 1).coerceAtMost(n - 1)]
            val t = (pNext - pPrev).normalized()
            val side = Vec3(-t.y, t.x, 0f).normalized()
            val l = p - side * halfWidth
            val r = p + side * halfWidth
            val v = i.toFloat() / max(1, n - 1)
            verts[vi++] = l.x; verts[vi++] = l.y; verts[vi++] = l.z
            verts[vi++] = 0f; verts[vi++] = 0f; verts[vi++] = 1f
            verts[vi++] = 0f; verts[vi++] = v
            verts[vi++] = r.x; verts[vi++] = r.y; verts[vi++] = r.z
            verts[vi++] = 0f; verts[vi++] = 0f; verts[vi++] = 1f
            verts[vi++] = 1f; verts[vi++] = v
        }
        var ii = 0
        for (i in 0 until n - 1) {
            val a = (i * 2).toShort()
            val b = (i * 2 + 1).toShort()
            val c = ((i + 1) * 2).toShort()
            val d = ((i + 1) * 2 + 1).toShort()
            inds[ii++] = a; inds[ii++] = b; inds[ii++] = c
            inds[ii++] = b; inds[ii++] = d; inds[ii++] = c
        }
        return MeshData(verts, inds, ii)
    }

    /** Subdivided horizontal quad (x,z in [-0.5..0.5], y=0) for animated Fresnel shader water waves. */
    fun buildWaterPlane(cols: Int = 44, rows: Int = 36): MeshData {
        val vertCount = (cols + 1) * (rows + 1)
        val verts = FloatArray(vertCount * STRIDE_FLOATS)
        val inds = ShortArray(cols * rows * 6)
        var vi = 0
        for (r in 0..rows) {
            val v = r.toFloat() / rows
            val z = v - 0.5f
            for (c in 0..cols) {
                val u = c.toFloat() / cols
                val x = u - 0.5f
                verts[vi++] = x; verts[vi++] = 0f; verts[vi++] = z
                verts[vi++] = 0f; verts[vi++] = 1f; verts[vi++] = 0f
                verts[vi++] = u; verts[vi++] = v
            }
        }
        val stride = cols + 1
        var ii = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val i0 = (r * stride + c).toShort()
                val i1 = (i0 + 1).toShort()
                val i2 = ((r + 1) * stride + c).toShort()
                val i3 = (i2 + 1).toShort()
                inds[ii++] = i0; inds[ii++] = i2; inds[ii++] = i1
                inds[ii++] = i1; inds[ii++] = i2; inds[ii++] = i3
            }
        }
        return MeshData(verts, inds, ii)
    }

    /** Upright alpha-cutout card (x in [-0.5..0.5], y in [0..1]) with v=0 at top matching Android Bitmap UV. */
    fun buildSpriteQuad(): MeshData {
        val verts = floatArrayOf(
            -0.5f, 0f, 0f,  0f, 0f, 1f,  0f, 1f,
             0.5f, 0f, 0f,  0f, 0f, 1f,  1f, 1f,
             0.5f, 1f, 0f,  0f, 0f, 1f,  1f, 0f,
            -0.5f, 1f, 0f,  0f, 0f, 1f,  0f, 0f
        )
        val inds = shortArrayOf(0, 1, 2, 0, 2, 3)
        return MeshData(verts, inds, inds.size)
    }

    /** Curved 3D ribbon arch for realistic drooping coconut palm fronds (no straight-rod propellers!). */
    fun buildArchedPalmFrond(segs: Int = 8, length: Float = 1.65f, width: Float = 0.72f): MeshData {
        val verts = FloatArray((segs + 1) * 2 * STRIDE_FLOATS)
        val inds = ShortArray(segs * 6)
        var vi = 0
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val z = t * length
            // Graceful upward launch then natural heavy droop toward the tip
            val y = sin(t * PI.toFloat() * 0.78f) * 0.34f - t * t * 0.76f
            val hw = width * 0.5f * sin((0.18f + t * 0.80f) * PI.toFloat()).coerceAtLeast(0.18f)
            val v = 1f - t // base at bottom of sprite, tip at top
            verts[vi++] = -hw; verts[vi++] = y; verts[vi++] = z
            verts[vi++] = -0.15f; verts[vi++] = 0.96f; verts[vi++] = 0.1f
            verts[vi++] = 0f; verts[vi++] = v

            verts[vi++] = hw; verts[vi++] = y; verts[vi++] = z
            verts[vi++] = 0.15f; verts[vi++] = 0.96f; verts[vi++] = 0.1f
            verts[vi++] = 1f; verts[vi++] = v
        }
        var ii = 0
        for (i in 0 until segs) {
            val a = (i * 2).toShort()
            val b = (i * 2 + 1).toShort()
            val c = ((i + 1) * 2).toShort()
            val d = ((i + 1) * 2 + 1).toShort()
            inds[ii++] = a; inds[ii++] = b; inds[ii++] = c
            inds[ii++] = b; inds[ii++] = d; inds[ii++] = c
        }
        return MeshData(verts, inds, ii)
    }

    /**
     * Sculpted monumental Pont d'Arc limestone rock arch bridging over the river gorge.
     * Local span: x in [-1.0..1.0], y in [0..1.0], depth z in [-0.36..0.36].
     * Wide sunlit arch opening underneath reveals distant green hills & sky.
     */
    fun buildPontDArcArch(arcSegs: Int = 28, ringSegs: Int = 10): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val rings = ArrayList<List<Vec3>>()
        for (i in 0..arcSegs) {
            val t = i.toFloat() / arcSegs // 0 = left pillar base, 0.5 = crown, 1 = right pillar base
            val angle = PI.toFloat() * (1f - t) // PI -> 0
            // Slight natural asymmetry inspired by the real Pont d'Arc
            val cx = cos(angle) * 0.72f + (if (t > 0.5f) 0.04f else -0.02f)
            val cy = sin(angle) * 0.62f + 0.04f
            // Flared massive abutments at water level, thinner dramatic keystone over crown
            val radY = 0.145f + (abs(t - 0.5f) * 2f).let { it * it } * 0.16f +
                sin(t * 17f) * 0.018f
            val radZ = 0.28f + (abs(t - 0.5f) * 2f) * 0.14f
            val outX = cos(angle)
            val outY = sin(angle)
            val ring = ArrayList<Vec3>(ringSegs + 1)
            for (j in 0..ringSegs) {
                val phi = 2f * PI.toFloat() * j / ringSegs
                val crag = 1f + 0.09f * sin(t * 23f + phi * 3f) + 0.06f * cos(t * 11f - phi * 2f)
                val radial = cos(phi) * radY * crag
                // Flatten top crest into realistic stratified limestone plateau
                var vx = cx + outX * radial
                var vy = cy + outY * radial
                if (vy > 0.78f) vy = 0.78f + (vy - 0.78f) * 0.22f
                if (i == 0 || i == arcSegs) vy = -0.05f
                val vz = sin(phi) * radZ * crag
                ring.add(Vec3(vx, vy, vz))
            }
            rings.add(ring)
        }
        val stride = ringSegs + 1
        for (i in 0..arcSegs) {
            val u = i.toFloat() / arcSegs
            for (j in 0..ringSegs) {
                val p = rings[i][j]
                val pPrev = rings[(i - 1).coerceAtLeast(0)][j]
                val pNext = rings[(i + 1).coerceAtMost(arcSegs)][j]
                val jPrev = (j - 1 + ringSegs) % ringSegs
                val jNext = (j + 1) % ringSegs
                val tArc = (pNext - pPrev)
                val tRing = (rings[i][jNext] - rings[i][jPrev])
                val n = tRing.cross(tArc).normalized()
                verts.add(p.x); verts.add(p.y); verts.add(p.z)
                verts.add(n.x); verts.add(n.y); verts.add(n.z)
                verts.add(u * 3f); verts.add(j.toFloat() / ringSegs)
            }
        }
        for (i in 0 until arcSegs) {
            for (j in 0 until ringSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = (i * stride + j + 1).toShort()
                val d = ((i + 1) * stride + j + 1).toShort()
                inds.add(a); inds.add(c); inds.add(b)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray(), inds.size)
    }

    /**
     * Eroded natural stratified rock spire / sandstone needle / mountain pinnacle mesh
     * with faceted angular ribs and tiered strata ledges (replaces all rectangular rock blocks).
     * Local span: radius ~1.0 at base tapering organically to an eroded peak at y = 1.0.
     */
    fun buildErodedSpire(variant: Int = 0, stacks: Int = 18, slices: Int = 16): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val rings = ArrayList<List<Vec3>>(stacks + 1)
        val seedOff = variant * 1.93f

        for (i in 0..stacks) {
            val t = i.toFloat() / stacks
            val y = t
            val baseRad = when (variant % 3) {
                // Variant 0: Stepped sandstone needle / mesa pinnacle
                0 -> (1f - t * 0.52f) * (1f + 0.14f * sin(t * 17f) - (if (t > 0.85f) (t - 0.85f) * 2.2f else 0f))
                // Variant 1: Sharp Dolomite/Granite jagged horn leaning asymmetrically
                1 -> (1f - t * 0.78f).coerceAtLeast(0.06f) * (1f + 0.12f * cos(t * 14f))
                // Variant 2: Broad rugged coastal/gorge rock abutment
                else -> (1f - t * t * 0.62f) * (1f + 0.10f * sin(t * 12f))
            }.coerceAtLeast(0.04f)
            val leanX = if (variant % 2 == 1) sin(t * 1.8f) * 0.18f else sin(t * 2.5f + seedOff) * 0.08f
            val leanZ = cos(t * 2.1f + seedOff) * 0.06f

            val ring = ArrayList<Vec3>(slices + 1)
            for (j in 0..slices) {
                val theta = (2.0 * PI * j / slices).toFloat()
                // Crisp faceted rock flutes & stratified ledges
                val ridge = 1f + 0.22f * abs(cos(theta * 3f + t * 2.4f + seedOff)) - 0.12f * sin(theta * 5f - t * 4f)
                val strataStep = 1f + 0.08f * sin(t * 22f + theta * 2f)
                val rx = cos(theta) * baseRad * ridge * strataStep
                val rz = sin(theta) * baseRad * ridge * strataStep * (0.78f + 0.14f * cos(theta * 2f))
                ring.add(Vec3(rx + leanX, y, rz + leanZ))
            }
            rings.add(ring)
        }

        val stride = slices + 1
        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            for (j in 0..slices) {
                val p = rings[i][j]
                val pPrevY = rings[(i - 1).coerceAtLeast(0)][j]
                val pNextY = rings[(i + 1).coerceAtMost(stacks)][j]
                val jPrev = (j - 1 + slices) % slices
                val jNext = (j + 1) % slices
                val tY = pNextY - pPrevY
                val tTheta = rings[i][jNext] - rings[i][jPrev]
                val n = tTheta.cross(tY).normalized()
                verts.add(p.x); verts.add(p.y); verts.add(p.z)
                verts.add(n.x); verts.add(n.y); verts.add(n.z)
                verts.add((j.toFloat() / slices) * 2f); verts.add(v * 3f)
            }
        }
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = (i * stride + j + 1).toShort()
                val d = ((i + 1) * stride + j + 1).toShort()
                inds.add(a); inds.add(c); inds.add(b)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray(), inds.size)
    }
}
