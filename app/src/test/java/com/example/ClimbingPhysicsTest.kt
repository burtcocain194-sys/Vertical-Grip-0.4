package com.example

import com.example.data.RouteCatalog
import com.example.engine.ClimbingPhysicsEngine
import com.example.engine3d.BrushMode
import com.example.engine3d.CharacterMeshBuilders
import com.example.engine3d.MeshBuilders
import com.example.engine3d.QuickdrawMeshBuilders
import com.example.engine3d.RockSurfaceField
import com.example.engine3d.SkinnedBones
import com.example.engine3d.SkinnedMeshData
import com.example.model.CareerCatalog
import com.example.model.CharacterSkills
import com.example.model.CharacterVisualProfile
import com.example.model.ClimbPhase
import com.example.model.ClimbingEvent
import com.example.model.CragClimateResolver
import com.example.model.FallOutcomeType
import com.example.model.GlassesStyle
import com.example.model.GraphicsQuality
import com.example.model.HairStyle
import com.example.model.LifeStage
import com.example.model.LimbType
import com.example.model.PantsStyle
import com.example.model.RouteDifficultyAdvisor
import com.example.model.RouteFitCategory
import com.example.model.Season
import com.example.model.TopStyle
import com.example.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimbingPhysicsTest {

    @Test
    fun allTwelveClimateCragsHaveTenRoutesEachAscendingUiaa() {
        val crags = RouteCatalog.crags
        assertEquals(12, crags.size)
        assertEquals(
            listOf(
                "pfalz", "elbsandstein", "mittelmeer", "goa", "ardeche", "arizona",
                "russland", "utah", "dolomiten", "rushmore", "kanada", "rockies"
            ),
            crags.map { it.id }
        )
        for (crag in crags) {
            assertEquals("Expected 10 routes at ${crag.name}", 10, crag.routes.size)
        }
        val routes = RouteCatalog.allRoutes
        assertEquals(120, routes.size)

        // Verify average UIAA difficulty ascends from crag 1 (Pfalz) to crag 12 (Rockies)
        val firstAvg = crags.first().routes.map { RouteDifficultyAdvisor.uiaaToNumeric(it.grade) }.average()
        val midAvg = crags[5].routes.map { RouteDifficultyAdvisor.uiaaToNumeric(it.grade) }.average()
        val lastAvg = crags.last().routes.map { RouteDifficultyAdvisor.uiaaToNumeric(it.grade) }.average()
        assertTrue("Expected ascending grades ($firstAvg < $midAvg < $lastAvg)", firstAvg < midAvg && midAvg < lastAvg)

        // Varied route heights across the catalog
        val heights = routes.map { it.anchorBolt.y }.distinct()
        assertTrue("Expected varied anchor heights across 120 routes, got ${heights.size}", heights.size >= 4)

        for (route in routes) {
            val holdIds = route.holds.map { it.id }.toSet()
            assertTrue("Missing start LH in ${route.id}", route.startLeftHand in holdIds)
            assertTrue("Missing start RH in ${route.id}", route.startRightHand in holdIds)
            assertTrue("Missing start LF in ${route.id}", route.startLeftFoot in holdIds)
            assertTrue("Missing start RF in ${route.id}", route.startRightFoot in holdIds)
            assertTrue("Missing anchor bolt in ${route.id}", route.bolts.any { it.isAnchor })
        }
    }

    @Test
    fun seasonalClimateResolverSupportsAllCragsClosuresAndLandmarks() {
        val months = listOf(1, 4, 7, 10) // Winter, Spring, Summer, Autumn
        val expectedSeasons = setOf(Season.WINTER, Season.SPRING, Season.SUMMER, Season.AUTUMN)
        for (crag in RouteCatalog.crags) {
            val resolvedSeasons = months.map { CragClimateResolver.resolve(crag.id, it).season }.toSet()
            assertEquals("Expected 4 seasons for ${crag.id}", expectedSeasons, resolvedSeasons)
        }
        // Goa monsoon rain peak in July
        val goaJuly = CragClimateResolver.resolve("goa", 7)
        assertTrue("Expected Goa monsoon rain in July", goaJuly.rainIntensity > 0.5f)
        assertTrue("Expected Goa monsoon wetness warning", goaJuly.isMonsoonWet)
        // Rockies winter snow & ice risk
        val rockiesJan = CragClimateResolver.resolve("rockies", 1)
        assertTrue("Expected Rockies snow in January", rockiesJan.snowCover > 0.7f)
        assertTrue("Expected Rockies ice risk in January", rockiesJan.isIceRisk)
        // Ardèche Pont d'Arc landmarks & summer kayaks
        val ardecheJuly = CragClimateResolver.resolve("ardeche", 7)
        assertTrue("Expected Ardèche natural arch", ardecheJuly.hasArch)
        assertTrue("Expected Ardèche river", ardecheJuly.isRiver)
        assertTrue("Expected Ardèche kayaks in July", ardecheJuly.hasKayaks)
        assertTrue("Expected no kayaks in January", !CragClimateResolver.resolve("ardeche", 1).hasKayaks)
        // Wildlife cutouts
        assertEquals("ibex", CragClimateResolver.resolve("dolomiten", 6).wildlifeKind)
        assertEquals("bears", CragClimateResolver.resolve("russland", 6).wildlifeKind)
        // Bird nesting closures in spring
        assertTrue("Expected closed Pfalz routes in April", CragClimateResolver.closedRouteCount("pfalz", 4) > 0)
        assertEquals(0, CragClimateResolver.closedRouteCount("pfalz", 9))
    }

    @Test
    fun fourDefinedCharactersHaveExpectedNamesAndBalanceFactors() {
        val chars = CareerCatalog.characters
        assertEquals(listOf("julia", "sunny", "johnny", "gary"), chars.map { it.id })
        val julia = CareerCatalog.characterById("julia")
        val johnny = CareerCatalog.characterById("johnny")
        assertEquals(0.70f, julia.strengthFactor, 0.001f)
        assertEquals(1.0f, julia.flexibilityFactor, 0.001f)
        assertEquals(1.0f, johnny.strengthFactor, 0.001f)
        assertEquals(0.85f, johnny.flexibilityFactor, 0.001f)

        val equalSkills = CharacterSkills(
            ausdauer = 40f, kraft = 50f, gelenkigkeit = 60f,
            mut = 40f, balance = 40f, griffkraft = 50f, konzentration = 40f,
            muskelUnterarm = 50f, muskelOberarm = 50f, muskelOberschenkel = 50f,
            muskelWaden = 50f, muskelRumpf = 50f
        )
        // Male flexibility factor (0.85) strictly reduces max high-step reach vs female (1.0)
        val route = RouteCatalog.crags.first().routes.first()
        val femEng = ClimbingPhysicsEngine(route).apply {
            reset(newRoute = route, skills = equalSkills, isFemale = true, startOnGround = false)
        }
        val maleEng = ClimbingPhysicsEngine(route).apply {
            reset(newRoute = route, skills = equalSkills, isFemale = false, startOnGround = false)
        }
        femEng.onJoystickDragStart(LimbType.RIGHT_FOOT)
        femEng.onJoystickDrag(LimbType.RIGHT_FOOT, Vec2(0.25f, 1.0f))
        maleEng.onJoystickDragStart(LimbType.RIGHT_FOOT)
        maleEng.onJoystickDrag(LimbType.RIGHT_FOOT, Vec2(0.25f, 1.0f))
        repeat(16) {
            femEng.step(0.025f)
            maleEng.step(0.025f)
        }
        val femFootY = femEng.snapshot().limbs[LimbType.RIGHT_FOOT]!!.position.y
        val maleFootY = maleEng.snapshot().limbs[LimbType.RIGHT_FOOT]!!.position.y
        assertTrue("Expected female (1.0x flex) higher foot ($femFootY) than male (0.85x flex) ($maleFootY)", femFootY > maleFootY)
    }

    @Test
    fun femaleStrengthFactorReducesEffectiveGripComparedToMale() {
        val equalSkills = CharacterSkills(
            ausdauer = 50f, kraft = 80f, gelenkigkeit = 50f,
            mut = 50f, balance = 50f, griffkraft = 80f, konzentration = 50f
        )
        val route = RouteCatalog.crags.last().routes.first()
        val femEng = ClimbingPhysicsEngine(route).apply {
            reset(newRoute = route, skills = equalSkills, isFemale = true, startOnGround = false)
        }
        val maleEng = ClimbingPhysicsEngine(route).apply {
            reset(newRoute = route, skills = equalSkills, isFemale = false, startOnGround = false)
        }
        repeat(120) {
            femEng.step(0.03f)
            maleEng.step(0.03f)
        }
        val femStam = femEng.snapshot().limbs[LimbType.RIGHT_HAND]!!.stamina
        val maleStam = maleEng.snapshot().limbs[LimbType.RIGHT_HAND]!!.stamina
        assertTrue("Expected female (0.70x strength) stamina ($femStam) <= male (1.0x) ($maleStam)", femStam <= maleStam)
    }

    @Test
    fun routeDifficultyAdvisorClassifiesComfortOptimalAndChallenging() {
        val skills = CharacterSkills(
            ausdauer = 20f, kraft = 20f, gelenkigkeit = 20f,
            mut = 20f, balance = 20f, griffkraft = 20f, konzentration = 20f
        )
        val easy = RouteCatalog.crags.first().routes.first() // ~3
        val hard = RouteCatalog.crags.last().routes.last()   // ~9
        assertEquals(RouteFitCategory.COMFORT, RouteDifficultyAdvisor.classifyRoute(easy, skills, isFemale = true))
        assertEquals(RouteFitCategory.CHALLENGING, RouteDifficultyAdvisor.classifyRoute(hard, skills, isFemale = true))
    }

    @Test
    fun loweringSequenceRunsAndCompletesToEvaluation() {
        val route = RouteCatalog.crags.first().routes.first()
        val eng = ClimbingPhysicsEngine(route)
        eng.reset(newRoute = route, startOnGround = false)
        eng.startManualLowering()
        assertEquals(ClimbPhase.LOWERING, eng.snapshot().phase)
        repeat(10) { eng.step(0.05f) }
        assertTrue("Expected lowering progress > 0", eng.snapshot().loweringProgress > 0f)
        eng.skipLowering()
        assertEquals(ClimbPhase.SUMMIT, eng.snapshot().phase)
        assertTrue("Expected loweringComplete = true", eng.snapshot().loweringComplete)
    }

    @Test
    fun sculptedCliffAndPigtailAnchorMeshesAreValid() {
        val route = RouteCatalog.crags.first().routes.first()
        val field = RockSurfaceField(route)
        val lowMesh = MeshBuilders.buildCliffMesh(field, cols = GraphicsQuality.LOW.cliffCols, rows = GraphicsQuality.LOW.cliffRows)
        assertTrue("LOW cliff mesh should have vertices", lowMesh.vertices.size > 1000)

        val ultraMesh = MeshBuilders.buildCliffMesh(field, cols = GraphicsQuality.ULTRA.cliffCols, rows = GraphicsQuality.ULTRA.cliffRows)
        assertNotNull("ULTRA cliff mesh (>32k verts) must use 32-bit intIndices", ultraMesh.intIndices)
        assertTrue("ULTRA cliff mesh should have >100k indices", ultraMesh.indexCount > 100000)

        val pigtail = QuickdrawMeshBuilders.buildSauschwanzHook()
        val backupRing = QuickdrawMeshBuilders.buildBackupAnchorRing()
        assertTrue("Sauschwanz pigtail hook must be non-empty", pigtail.indexCount > 100)
        assertTrue("Backup anchor ring must be non-empty", backupRing.indexCount > 60)
    }

    @Test
    fun anatomicalCharacterMeshesIncludingHandsAndHairAreValid() {
        fun validateSkinnedMesh(label: String, mesh: SkinnedMeshData, expectMorphs: Boolean) {
            assertTrue("$label must have >= 100 vertices (${mesh.vertexCount})", mesh.vertexCount >= 100)
            assertTrue("$label indices must be triangle multiples (${mesh.indexCount})", mesh.indexCount % 3 == 0 && mesh.indexCount >= 300)
            for (v in mesh.vertices) {
                assertTrue("$label has non-finite float", v.isFinite())
            }
            for (idx in mesh.indices) {
                assertTrue("$label index out of bounds: $idx / ${mesh.vertexCount}", idx in 0 until mesh.vertexCount)
            }
            var hasBlink = false
            var hasExpr = false
            for (i in 0 until mesh.vertexCount) {
                val off = i * SkinnedBones.STRIDE_FLOATS
                val b0 = mesh.vertices[off + 12].toInt()
                val b1 = mesh.vertices[off + 13].toInt()
                val w0 = mesh.vertices[off + 14]
                val w1 = mesh.vertices[off + 15]
                assertTrue("$label bone0 out of range: $b0", b0 in 0 until SkinnedBones.BONE_COUNT)
                assertTrue("$label bone1 out of range: $b1", b1 in 0 until SkinnedBones.BONE_COUNT)
                assertEquals("$label bone weights must sum to 1.0", 1f, w0 + w1, 0.01f)
                if (kotlin.math.abs(mesh.vertices[off + 17]) > 1e-4f) hasBlink = true
                if (kotlin.math.abs(mesh.vertices[off + 19]) > 1e-4f || kotlin.math.abs(mesh.vertices[off + 20]) > 1e-4f) hasExpr = true
            }
            if (expectMorphs) {
                assertTrue("$label must include eyelid blink morph deltas", hasBlink)
                assertTrue("$label must include facial expression morph deltas", hasExpr)
            }
        }

        // Validate all 4 preset characters (Julia, Sunny, Johnny, Gary)
        for (c in CareerCatalog.characters) {
            val visual = CharacterVisualProfile.from(c, LifeStage.ADULT_PRO, c.baseSkills)
            val built = CharacterMeshBuilders.buildSkinnedCharacter(visual)
            validateSkinnedMesh("Preset_${c.id}", built.bodyMesh, expectMorphs = true)
            assertTrue("${c.id} should have detailed sculpted geometry", built.bodyMesh.vertexCount > 3000)
        }

        // Validate clothing, hair & glasses style combinations + close-up clip hands
        val baseChar = CareerCatalog.characterById("julia")
        val comboApp = baseChar.appearance.copy(
            hairStyle = HairStyle.MAN_BUN,
            topStyle = TopStyle.RIBBED_TANK,
            pantsStyle = PantsStyle.KNEE_PATCH,
            glassesStyle = GlassesStyle.SUNGLASSES,
            hasGoatee = true
        )
        val comboBuilt = CharacterMeshBuilders.buildSkinnedCharacter(
            CharacterVisualProfile.from(baseChar, LifeStage.ADULT_PRO, baseChar.baseSkills.addAll(25f), overrideAppearance = comboApp)
        )
        validateSkinnedMesh("CustomCombo", comboBuilt.bodyMesh, expectMorphs = true)

        validateSkinnedMesh("ClipHandL", CharacterMeshBuilders.buildClipHandSkinnedMesh(true, comboApp), expectMorphs = false)
        validateSkinnedMesh("ClipHandR", CharacterMeshBuilders.buildClipHandSkinnedMesh(false, comboApp), expectMorphs = false)

        // Verify muscle sliders visibly reshape the 3D skinned mesh vertices
        val slim = CharacterMeshBuilders.buildSkinnedCharacter(
            CharacterVisualProfile.from(baseChar, LifeStage.ADULT_PRO, baseChar.baseSkills)
        ).bodyMesh
        val buff = CharacterMeshBuilders.buildSkinnedCharacter(
            CharacterVisualProfile.from(
                baseChar, LifeStage.ADULT_PRO,
                baseChar.baseSkills.copy(muskelOberarm = 95f, muskelUnterarm = 95f, muskelRumpf = 95f)
            )
        ).bodyMesh
        var maxDelta = 0f
        val count = minOf(slim.vertexCount, buff.vertexCount)
        for (i in 0 until count) {
            val o = i * SkinnedBones.STRIDE_FLOATS
            val d = kotlin.math.abs(slim.vertices[o] - buff.vertices[o]) + kotlin.math.abs(slim.vertices[o + 2] - buff.vertices[o + 2])
            if (d > maxDelta) maxDelta = d
        }
        assertTrue("Muscle growth must noticeably reshape continuous mesh ($maxDelta)", maxDelta > 0.008f)

        val envMeshes = listOf(
            MeshBuilders.buildWaterPlane(16, 12),
            MeshBuilders.buildSpriteQuad(),
            MeshBuilders.buildArchedPalmFrond(),
            MeshBuilders.buildPontDArcArch(),
            MeshBuilders.buildErodedSpire(0),
            MeshBuilders.buildErodedSpire(1),
            MeshBuilders.buildErodedSpire(2)
        )
        for (m in envMeshes) {
            val vertCount = m.vertices.size / MeshBuilders.STRIDE_FLOATS
            assertTrue("Mesh must be non-empty ($vertCount)", vertCount >= 4)
            assertTrue("Indices must be triangle multiples", m.indexCount % 3 == 0 && m.indexCount >= 6)
            for (v in m.vertices) {
                assertTrue("Non-finite vertex value", v.isFinite())
            }
        }
    }

    @Test
    fun brushToolIncreasesAndDecreasesGripOn3DSurface() {
        val route = RouteCatalog.crags.first().routes.first()
        val field = RockSurfaceField(route)
        val before = field.sampleSurface(route.laneCenterX, 3.2f)

        repeat(4) {
            field.applyBrush(route.laneCenterX, 3.2f, radiusMeters = 0.6f, strength = 1.0f, mode = BrushMode.GRIP_PLUS)
        }
        val afterPlus = field.sampleSurface(route.laneCenterX, 3.2f)
        assertTrue("Expected Grip+ brush to increase grip", afterPlus.grip > before.grip)

        repeat(6) {
            field.applyBrush(route.laneCenterX, 3.2f, radiusMeters = 0.6f, strength = 1.0f, mode = BrushMode.GRIP_MINUS)
        }
        val afterMinus = field.sampleSurface(route.laneCenterX, 3.2f)
        assertTrue("Expected Glätten brush to decrease grip", afterMinus.grip < afterPlus.grip)

        field.resetBrushToAuto()
        val afterReset = field.sampleSurface(route.laneCenterX, 3.2f)
        assertEquals(before.grip, afterReset.grip, 0.01f)
    }

    @Test
    fun dragStartReleasesLimbAndReleasingThreeTriggersFall() {
        val route = RouteCatalog.crags[2].routes.first()
        val engine = ClimbingPhysicsEngine(route)
        engine.reset(newRoute = route, startOnGround = false)
        assertTrue(engine.snapshot().limbs[LimbType.LEFT_HAND]!!.isAttached)

        engine.onJoystickDragStart(LimbType.LEFT_HAND)
        assertNull(engine.snapshot().limbs[LimbType.LEFT_HAND]?.attachedHoldId)

        engine.onJoystickDragStart(LimbType.RIGHT_HAND)
        engine.onJoystickDragStart(LimbType.LEFT_FOOT)
        val events = mutableListOf<ClimbingEvent>()
        repeat(40) { events += engine.step(0.03f) }
        assertTrue("Expected fall when fewer than 2 limbs attached", events.any { it is ClimbingEvent.FallStarted })
    }

    @Test
    fun groundStartPoseStandsOnGroundWithArmsDown() {
        val route = RouteCatalog.crags.first().routes.first()
        val engine = ClimbingPhysicsEngine(route)
        val snap = engine.snapshot()
        assertTrue("Expected standing on ground at start", snap.isStandingOnGround)
        assertEquals(ClimbPhase.CLIMBING, snap.phase)
        repeat(30) { engine.step(0.03f) }
        assertEquals(ClimbPhase.CLIMBING, engine.snapshot().phase)
    }

    @Test
    fun unclippedGroundAndWaterFallsClassifyProperlyWithPenalties() {
        val route = RouteCatalog.crags.first().routes.first()
        val eng = ClimbingPhysicsEngine(route)
        eng.reset(newRoute = route, startOnGround = false, isWaterFloor = false)
        // Release 3 limbs with zero clipped bolts -> ground fall!
        eng.onJoystickDragStart(LimbType.LEFT_HAND)
        eng.onJoystickDragStart(LimbType.RIGHT_HAND)
        eng.onJoystickDragStart(LimbType.LEFT_FOOT)
        val events = mutableListOf<ClimbingEvent>()
        repeat(100) { events += eng.step(0.03f) }
        val gf = events.filterIsInstance<ClimbingEvent.GroundFall>().firstOrNull()
        assertNotNull("Expected GroundFall event without clipped bolt", gf)
        assertTrue("Expected ground fall flag true", gf!!.info.type.isGroundFall)
        assertTrue("Expected skill penalty on ground fall", gf.info.penalties.isNotEmpty())
        assertEquals(gf.info.type, eng.snapshot().fallOutcome.type)

        // Repeat over water floor -> WATER_SPLASH
        val waterEng = ClimbingPhysicsEngine(route)
        waterEng.reset(newRoute = route, startOnGround = false, isWaterFloor = true)
        waterEng.onJoystickDragStart(LimbType.LEFT_HAND)
        waterEng.onJoystickDragStart(LimbType.RIGHT_HAND)
        waterEng.onJoystickDragStart(LimbType.LEFT_FOOT)
        val wEvents = mutableListOf<ClimbingEvent>()
        repeat(100) { wEvents += waterEng.step(0.03f) }
        val wf = wEvents.filterIsInstance<ClimbingEvent.GroundFall>().firstOrNull()
        assertNotNull("Expected GroundFall(WATER_SPLASH) event", wf)
        assertEquals(FallOutcomeType.WATER_SPLASH, wf!!.info.type)
    }

    @Test
    fun naturalCliffRidgesTaperOnFlanksAndPortraitHashTracksEdits() {
        for (crag in RouteCatalog.crags) {
            val field = RockSurfaceField(crag.routes.first())
            val ridgeSamples = (0..8).map { idx ->
                val x = (idx / 8f) * field.worldWidth
                field.topRidgeHeightAt(x)
            }
            val minCenter = ridgeSamples.minOrNull()!!
            val maxCenter = ridgeSamples.maxOrNull()!!
            assertTrue("Expected crest above worldHeight at ${crag.id}", minCenter >= field.worldHeight + 0.50f)
            assertTrue("Expected non-flat top silhouette at ${crag.id} (diff=${maxCenter - minCenter})", maxCenter - minCenter >= 0.45f)

            val farLeftH = field.topRidgeHeightAt(-8.0f)
            val farRightH = field.topRidgeHeightAt(field.worldWidth + 8.0f)
            assertTrue("Expected left flank slope drop-off at ${crag.id}: $farLeftH vs $minCenter", farLeftH < minCenter - 2.0f)
            assertTrue("Expected right flank slope drop-off at ${crag.id}: $farRightH vs $minCenter", farRightH < minCenter - 2.0f)
        }

        val sunny = CareerCatalog.characterById("sunny")
        assertEquals(PantsStyle.SHORTS, sunny.appearance.pantsStyle)
        val v1 = CharacterVisualProfile.from(sunny, LifeStage.ADULT_PRO, sunny.baseSkills)
        val v2 = CharacterVisualProfile.from(sunny, LifeStage.ADULT_PRO, sunny.baseSkills.addAll(12f))
        val v3 = CharacterVisualProfile.from(
            sunny, LifeStage.ADULT_PRO, sunny.baseSkills,
            overrideAppearance = sunny.appearance.copy(shirtR = 0.2f), overrideHeightCm = 178
        )
        assertTrue("Expected visualHash to change when muscles change", v1.visualHash() != v2.visualHash())
        assertTrue("Expected visualHash to change when clothing/height changes", v1.visualHash() != v3.visualHash())
    }
}
