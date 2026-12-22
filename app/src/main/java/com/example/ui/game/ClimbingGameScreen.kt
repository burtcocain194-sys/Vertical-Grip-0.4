package com.example.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RouteRecord
import com.example.engine3d.RenderOverlayState
import com.example.engine3d.RockSurfaceField
import com.example.model.CalloutStyle
import com.example.model.CharacterSkills
import com.example.model.CharacterVisualProfile
import com.example.model.ClimbPhase
import com.example.model.ClimbTrainingReport
import com.example.model.ClimbingRoute
import com.example.model.CragArea
import com.example.model.CragClimateResolver
import com.example.model.FallOutcomeType
import com.example.model.GraphicsQuality
import com.example.model.monthNameShort
import com.example.model.HeartRateZone
import com.example.model.LimbType
import com.example.model.LoweringMood
import com.example.model.MuscleGroup
import com.example.model.PhysicsSnapshot
import com.example.model.RouteDifficultyAdvisor
import com.example.model.RouteFitCategory
import com.example.model.Vec2
import com.example.ui.formatClimbTime
import com.example.ui.theme.CarabinerGold
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.GripExcellent
import com.example.ui.theme.GripHard
import com.example.ui.theme.GripModerate
import com.example.ui.theme.GripOverhang
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.SandMuted
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SlateSurface
import kotlin.math.roundToInt

@Composable
fun ClimbingGameScreen(
    cragBrowseMode: Boolean,
    crag: CragArea,
    selectedPreviewRouteId: String?,
    routeRecords: Map<String, RouteRecord>,
    activeSkills: CharacterSkills,
    activeIsFemale: Boolean,
    snapshot: PhysicsSnapshot,
    surfaceField: RockSurfaceField,
    visualProfile: CharacterVisualProfile?,
    currentMonth: Int,
    graphicsQuality: GraphicsQuality,
    orbitYawDeg: Float,
    orbitPitchDeg: Float,
    showHeatmap: Boolean,
    isNewBest: Boolean,
    isFirstAscent: Boolean,
    trainingReport: ClimbTrainingReport?,
    classifiedCragRoutes: Map<RouteFitCategory, List<ClimbingRoute>>,
    onPhysicsStep: (Float) -> PhysicsSnapshot,
    onOrbitDrag: (Float, Float) -> Unit,
    onResetOrbit: () -> Unit,
    onSelectPreviewRoute: (String) -> Unit,
    onStartRoute: (String) -> Unit,
    onJoystickDragStart: (LimbType) -> Unit,
    onJoystickDrag: (LimbType, Vec2) -> Unit,
    onJoystickRelease: (LimbType) -> Unit,
    onJoystickShakeOut: (LimbType, Boolean) -> Unit,
    onGrabRope: (LimbType?) -> Unit,
    onCancelRopeClip: () -> Unit,
    onResumeFromLastBolt: () -> Unit,
    onManualLower: () -> Unit,
    onSkipLowering: () -> Unit,
    onRestart: () -> Unit,
    onNextRoute: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val seasonProf = CragClimateResolver.resolve(crag.id, currentMonth)
    val overlayState = RenderOverlayState(
        snapshot = snapshot,
        cragId = crag.id,
        currentMonth = currentMonth,
        graphicsQuality = graphicsQuality,
        showHeatmap = showHeatmap,
        orbitYawDeg = orbitYawDeg,
        orbitPitchDeg = orbitPitchDeg,
        characterVisual = visualProfile,
        cragBrowseMode = cragBrowseMode,
        previewRoutes = crag.routes,
        selectedPreviewRouteId = selectedPreviewRouteId,
        loweringMood = snapshot.loweringMood
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateDeep)
    ) {
        // Full-screen 3D Outdoor Crag Scene
        ClimbingGLView(
            surfaceField = surfaceField,
            overlayState = overlayState,
            onPhysicsStep = onPhysicsStep,
            onOrbitDrag = onOrbitDrag,
            onResetOrbit = onResetOrbit,
            modifier = Modifier.fillMaxSize()
        )

        if (cragBrowseMode) {
            CragBrowseOverlay(
                crag = crag,
                currentMonth = currentMonth,
                seasonBadge = seasonProf.currentWeatherShort,
                conditionAlert = seasonProf.conditionAlert,
                selectedPreviewRouteId = selectedPreviewRouteId,
                routeRecords = routeRecords,
                activeSkills = activeSkills,
                activeIsFemale = activeIsFemale,
                onSelectRoute = onSelectPreviewRoute,
                onStartRoute = onStartRoute,
                onOpenSettings = onOpenSettings,
                onBack = onBack
            )
        } else {
            // Active climb / fall / lowering / evaluation UI
            ActiveClimbHud(
                snapshot = snapshot,
                seasonBadge = seasonProf.badgeText,
                onManualLower = onManualLower,
                onOpenSettings = onOpenSettings,
                onBack = onBack
            )

            // Floating physics callouts
            val latestCallout = snapshot.callouts.lastOrNull()
            if (latestCallout != null && snapshot.phase != ClimbPhase.SUMMIT) {
                val badgeBg = when (latestCallout.style) {
                    CalloutStyle.POSITIVE -> GripExcellent.copy(alpha = 0.88f)
                    CalloutStyle.WARNING -> GripOverhang.copy(alpha = 0.90f)
                    CalloutStyle.GOLD -> CarabinerGold.copy(alpha = 0.92f)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = badgeBg,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 68.dp)
                ) {
                    Text(
                        text = latestCallout.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (latestCallout.style == CalloutStyle.GOLD) SlateDeep else ChalkWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Corner 4-Limb Joysticks + Central Rope Grab Pad during CLIMBING
            if (snapshot.phase == ClimbPhase.CLIMBING) {
                val isClipping = snapshot.ropeClip.isHoldingRope
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    // Left Hand (above Left Foot)
                    LimbJoystick(
                        limbType = LimbType.LEFT_HAND,
                        limbState = snapshot.limbs[LimbType.LEFT_HAND],
                        isClipping = isClipping && snapshot.ropeClip.holdingRopeLimb == LimbType.LEFT_HAND,
                        onDragStart = { onJoystickDragStart(LimbType.LEFT_HAND) },
                        onDrag = { v -> onJoystickDrag(LimbType.LEFT_HAND, v) },
                        onRelease = { onJoystickRelease(LimbType.LEFT_HAND) },
                        onShakeOut = { w -> onJoystickShakeOut(LimbType.LEFT_HAND, w) },
                        joystickSize = 90.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 112.dp)
                    )
                    // Left Foot
                    LimbJoystick(
                        limbType = LimbType.LEFT_FOOT,
                        limbState = snapshot.limbs[LimbType.LEFT_FOOT],
                        onDragStart = { onJoystickDragStart(LimbType.LEFT_FOOT) },
                        onDrag = { v -> onJoystickDrag(LimbType.LEFT_FOOT, v) },
                        onRelease = { onJoystickRelease(LimbType.LEFT_FOOT) },
                        onShakeOut = { w -> onJoystickShakeOut(LimbType.LEFT_FOOT, w) },
                        joystickSize = 86.dp,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                    // Right Hand (above Right Foot)
                    LimbJoystick(
                        limbType = LimbType.RIGHT_HAND,
                        limbState = snapshot.limbs[LimbType.RIGHT_HAND],
                        isClipping = isClipping && snapshot.ropeClip.holdingRopeLimb == LimbType.RIGHT_HAND,
                        onDragStart = { onJoystickDragStart(LimbType.RIGHT_HAND) },
                        onDrag = { v -> onJoystickDrag(LimbType.RIGHT_HAND, v) },
                        onRelease = { onJoystickRelease(LimbType.RIGHT_HAND) },
                        onShakeOut = { w -> onJoystickShakeOut(LimbType.RIGHT_HAND, w) },
                        joystickSize = 90.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = 112.dp)
                    )
                    // Right Foot
                    LimbJoystick(
                        limbType = LimbType.RIGHT_FOOT,
                        limbState = snapshot.limbs[LimbType.RIGHT_FOOT],
                        onDragStart = { onJoystickDragStart(LimbType.RIGHT_FOOT) },
                        onDrag = { v -> onJoystickDrag(LimbType.RIGHT_FOOT, v) },
                        onRelease = { onJoystickRelease(LimbType.RIGHT_FOOT) },
                        onShakeOut = { w -> onJoystickShakeOut(LimbType.RIGHT_FOOT, w) },
                        joystickSize = 86.dp,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )

                    // Central Rope-Grab / Cancel-Clip Pad when near an unclipped bolt or Sauschwanz anchor
                    AnimatedVisibility(
                        visible = snapshot.ropeClip.canGrabRope || snapshot.ropeClip.isHoldingRope,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    ) {
                        val holding = snapshot.ropeClip.isHoldingRope
                        val anchor = snapshot.ropeClip.isAnchor
                        Button(
                            onClick = {
                                if (holding) onCancelRopeClip() else onGrabRope(null)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (holding) SlateSurface else if (anchor) CarabinerGold else SafetyOrange,
                                contentColor = if (!holding && anchor) SlateDeep else ChalkWhite
                            ),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, ChalkWhite.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("rope_grab_button")
                        ) {
                            Icon(
                                imageVector = if (holding) Icons.Filled.Close else Icons.Filled.Link,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    holding -> "Seil lösen"
                                    anchor -> "Umlenker klippen"
                                    else -> "Seil greifen"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Dynamic fall outcome prompt (Rope Catch vs Water Splash vs Light/Hard/Severe Ground Fall)
            if (snapshot.phase == ClimbPhase.CAUGHT_ON_ROPE) {
                val fo = snapshot.fallOutcome
                val isGround = fo.type.isGroundFall
                val isWater = fo.type.isWaterFall
                val accentColor = when {
                    isGround && fo.type == FallOutcomeType.GROUND_FALL_SEVERE -> Color(0xFFDC2626)
                    isGround -> GripHard
                    isWater -> Color(0xFF0EA5E9)
                    else -> SafetyOrange
                }
                val titleText = if (fo.type != FallOutcomeType.NONE) fo.type.title else "Ins Seil gestürzt"
                val subText = fo.subtitle.ifBlank { "Du hängst sicher in der letzten Exe." }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SlateSurface.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, accentColor),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ChalkWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodySmall,
                            color = SandMuted
                        )
                        if (fo.penalties.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(fo.penalties) { pen ->
                                    Surface(
                                        color = accentColor.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                                    ) {
                                        Text(
                                            text = "${pen.label} ${"%.1f".format(pen.delta)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ChalkWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = if (isGround || isWater) onBack else onManualLower,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text(if (isGround || isWater) "Beenden" else "Ablassen", color = ChalkWhite)
                            }
                            Button(
                                onClick = onResumeFromLastBolt,
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.15f)
                                    .height(48.dp)
                                    .testTag("resume_climb_button")
                            ) {
                                Text(
                                    text = if (isGround || isWater) "Vom Boden starten" else "Weiter",
                                    fontWeight = FontWeight.Bold,
                                    color = ChalkWhite,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 3D Lowering Mood Banner + Skip Button
            if (snapshot.phase == ClimbPhase.LOWERING) {
                val moodColor = when (snapshot.loweringMood) {
                    LoweringMood.CELEBRATING -> CarabinerGold
                    LoweringMood.EXHAUSTED_LIMP -> GripHard
                    LoweringMood.CALM_ROUTINE -> GripExcellent
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SlateSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, moodColor.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (snapshot.loweringIsAnchorTop) "Ablassen vom Umlenker" else "Ablassen zum Wandfuß",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = moodColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = snapshot.loweringMood.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ChalkWhite
                                )
                                Text(
                                    text = snapshot.loweringMood.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SandMuted
                                )
                            }
                            OutlinedButton(
                                onClick = onSkipLowering,
                                border = BorderStroke(1.dp, ChalkWhite.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("skip_lowering_button")
                            ) {
                                Icon(Icons.Filled.FastForward, contentDescription = null, tint = ChalkWhite, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Weiter", color = ChalkWhite)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { snapshot.loweringProgress.coerceIn(0f, 1f) },
                            color = moodColor,
                            trackColor = SlateDeep,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Extended Post-Climb Evaluation Sheet
            if (snapshot.phase == ClimbPhase.SUMMIT) {
                EvaluationSheet(
                    snapshot = snapshot,
                    report = trainingReport,
                    isNewBest = isNewBest,
                    isFirstAscent = isFirstAscent,
                    classifiedRoutes = classifiedCragRoutes,
                    onStartRecommendedRoute = onStartRoute,
                    onRestart = onRestart,
                    onNextRoute = onNextRoute,
                    onBackToCrag = onBack
                )
            }
        }
    }
}

@Composable
private fun CragBrowseOverlay(
    crag: CragArea,
    currentMonth: Int,
    seasonBadge: String,
    conditionAlert: String?,
    selectedPreviewRouteId: String?,
    routeRecords: Map<String, RouteRecord>,
    activeSkills: CharacterSkills,
    activeIsFemale: Boolean,
    onSelectRoute: (String) -> Unit,
    onStartRoute: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val selected = crag.routes.firstOrNull { it.id == selectedPreviewRouteId } ?: crag.routes.first()
    val fit = RouteDifficultyAdvisor.classifyRoute(selected, activeSkills, activeIsFemale)
    val selectedIdx = crag.routes.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
    val selectedClosure = CragClimateResolver.closureForRoute(crag.id, selectedIdx, currentMonth)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateDeep.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("crag_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = ChalkWhite)
                    }
                    Column {
                        Text(crag.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChalkWhite)
                        Text(seasonBadge, style = MaterialTheme.typography.labelSmall, color = CarabinerGold)
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = SlateDeep.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("crag_settings_button")) {
                    Icon(Icons.Filled.Tune, contentDescription = "Einstellungen", tint = CarabinerGold)
                }
            }
        }

        if (conditionAlert != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFB45309).copy(alpha = 0.90f),
                border = BorderStroke(1.dp, ChalkWhite.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp, start = 16.dp, end = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = ChalkWhite, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = conditionAlert,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                }
            }
        }

        // Bottom 10-route chip selector + slim start card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(crag.routes, key = { it.id }) { route ->
                    val isSel = route.id == selected.id
                    val done = (routeRecords[route.id]?.completedCount ?: 0) > 0
                    val routeIdx = crag.routes.indexOfFirst { it.id == route.id }.coerceAtLeast(0)
                    val closure = CragClimateResolver.closureForRoute(crag.id, routeIdx, currentMonth)
                    val isHardClosed = closure?.isHardBlock == true
                    val cat = RouteDifficultyAdvisor.classifyRoute(route, activeSkills, activeIsFemale)
                    val catColor = when {
                        isHardClosed -> SandMuted
                        cat == RouteFitCategory.COMFORT -> GripExcellent
                        cat == RouteFitCategory.OPTIMAL -> CarabinerGold
                        else -> GripHard
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) catColor else SlateDeep.copy(alpha = 0.88f),
                        border = BorderStroke(1.5.dp, if (isSel) ChalkWhite else catColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectRoute(route.id) }
                            .testTag("route_chip_${route.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            if (isHardClosed) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Gesperrt",
                                    tint = if (isSel) SlateDeep else Color(0xFFF59E0B),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = "${route.grade} · ${route.heightMeters.toInt()}m",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSel) SlateDeep else catColor
                            )
                            if (done && !isHardClosed) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Geklettert",
                                    tint = if (isSel) SlateDeep else GripExcellent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, if (selectedClosure?.isHardBlock == true) Color(0xFFF59E0B) else SlateBorder),
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = selected.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val fitBg = when (fit) {
                                RouteFitCategory.COMFORT -> GripExcellent
                                RouteFitCategory.OPTIMAL -> CarabinerGold
                                RouteFitCategory.CHALLENGING -> GripHard
                            }
                            Surface(color = fitBg.copy(alpha = 0.22f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = fit.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = fitBg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (selectedClosure != null) {
                            Text(
                                text = "${selectedClosure.title}: ${selectedClosure.detail} (ab ${monthNameShort(selectedClosure.reopensMonth)})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFBBF24)
                            )
                        } else {
                            Text(
                                text = "UIAA ${selected.grade} · ${"%.1f".format(selected.heightMeters)} m · ${selected.styleTag.label} · ${selected.bolts.size - 1} Exen",
                                style = MaterialTheme.typography.bodySmall,
                                color = SandMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    val blocked = selectedClosure?.isHardBlock == true
                    Button(
                        onClick = { if (!blocked) onStartRoute(selected.id) },
                        enabled = !blocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SafetyOrange,
                            contentColor = ChalkWhite,
                            disabledContainerColor = SlateBorder,
                            disabledContentColor = SandMuted
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("start_route_button")
                    ) {
                        Icon(
                            imageVector = if (blocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (blocked) "Gesperrt" else "Start", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveClimbHud(
    snapshot: PhysicsSnapshot,
    seasonBadge: String,
    onManualLower: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val hrColor = when (snapshot.heartRateZone) {
        HeartRateZone.LOW -> GripExcellent
        HeartRateZone.OPTIMAL -> CarabinerGold
        HeartRateZone.HIGH -> GripOverhang
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SlateDeep.copy(alpha = 0.80f),
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 10.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("climb_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = ChalkWhite)
                }
                Column {
                    Text(
                        text = "${snapshot.route.name} · ${snapshot.route.grade}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${"%.1f".format(snapshot.altitudeMeters)}m · ${formatClimbTime(snapshot.elapsedMs)} · $seasonBadge",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SandMuted
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Live Heart Rate Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateDeep.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, hrColor.copy(alpha = 0.7f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = "Puls", tint = hrColor, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${snapshot.heartRateBpm}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                }
            }

            if (snapshot.phase == ClimbPhase.CLIMBING) {
                Surface(
                    shape = CircleShape,
                    color = SlateDeep.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    IconButton(onClick = onManualLower, modifier = Modifier.testTag("manual_lower_button")) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Ablassen", tint = CarabinerGold)
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = SlateDeep.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("climb_settings_button")) {
                    Icon(Icons.Filled.Tune, contentDescription = "Einstellungen", tint = ChalkWhite)
                }
            }
        }
    }
}

@Composable
private fun EvaluationSheet(
    snapshot: PhysicsSnapshot,
    report: ClimbTrainingReport?,
    isNewBest: Boolean,
    isFirstAscent: Boolean,
    classifiedRoutes: Map<RouteFitCategory, List<ClimbingRoute>>,
    onStartRecommendedRoute: (String) -> Unit,
    onRestart: () -> Unit,
    onNextRoute: () -> Unit,
    onBackToCrag: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface,
            border = BorderStroke(1.5.dp, CarabinerGold.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Section 1: Wie gut geklettert?
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isFirstAscent -> "Erstbegehung!"
                                    isNewBest -> "Neue Bestzeit!"
                                    report?.isSummit == true -> "Route gemeistert!"
                                    else -> "Route beendet"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CarabinerGold
                            )
                            Text(
                                text = "${snapshot.route.name} (${snapshot.route.grade})",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ChalkWhite
                            )
                        }
                        Surface(
                            color = SafetyOrange,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "${report?.performancePoints ?: 0}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ChalkWhite
                                )
                                Text(
                                    text = report?.performanceGradeLabel ?: "Fertig",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = ChalkWhite
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EvalMiniBox("Zeit", formatClimbTime(snapshot.elapsedMs), Modifier.weight(1f))
                        EvalMiniBox("Stürze", "${snapshot.falls}", Modifier.weight(1f))
                        EvalMiniBox("Ø Puls", "${report?.avgHeartRateBpm ?: snapshot.heartRateBpm}", Modifier.weight(1f))
                    }

                    HorizontalDivider(color = SlateBorder)

                    // Section 2: Trainingserfolg
                    Text(
                        text = "Trainingserfolg",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                    if (report == null || !report.hasEarnedProgress) {
                        Text(
                            text = "Zu kurze Kletterzeit für messbaren Trainingserfolg.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SandMuted
                        )
                    } else {
                        report.categories.forEach { cat ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SlateCard)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ChalkWhite)
                                    Text(cat.detailText, style = MaterialTheme.typography.labelSmall, color = SandMuted)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${cat.scorePct}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = CarabinerGold)
                                    Text(cat.skillGainLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = GripExcellent)
                                }
                            }
                        }
                        if (report.muscleGains.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(MuscleGroup.entries) { mg ->
                                    val g = report.muscleGains[mg] ?: 0f
                                    Surface(color = SlateDeep, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "${mg.shortName} +${"%.1f".format(g)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GripExcellent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = SlateBorder)

                    // Section 3: Komfort / Optimal / Anspruchsvoll routes
                    Text(
                        text = "Passende Routen für dich",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                    FitRecommendationRow(
                        label = "Komfort (${report?.comfortRangeLabel ?: "—"})",
                        color = GripExcellent,
                        routes = classifiedRoutes[RouteFitCategory.COMFORT].orEmpty(),
                        onPickRoute = onStartRecommendedRoute
                    )
                    FitRecommendationRow(
                        label = "Optimal (${report?.optimalRangeLabel ?: "—"})",
                        color = CarabinerGold,
                        routes = classifiedRoutes[RouteFitCategory.OPTIMAL].orEmpty(),
                        onPickRoute = onStartRecommendedRoute
                    )
                    FitRecommendationRow(
                        label = "Anspruchsvoll (${report?.challengingRangeLabel ?: "—"})",
                        color = GripHard,
                        routes = classifiedRoutes[RouteFitCategory.CHALLENGING].orEmpty(),
                        onPickRoute = onStartRecommendedRoute
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onBackToCrag,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("eval_crag_button")
                    ) {
                        Text("Wand", color = ChalkWhite)
                    }
                    OutlinedButton(
                        onClick = onRestart,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("eval_restart_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = ChalkWhite, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nochmal", color = ChalkWhite)
                    }
                    Button(
                        onClick = onNextRoute,
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("eval_next_button")
                    ) {
                        Text("Nächste", fontWeight = FontWeight.Bold, color = ChalkWhite)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = ChalkWhite, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EvalMiniBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = SlateCard, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SandMuted)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = ChalkWhite)
        }
    }
}

@Composable
private fun FitRecommendationRow(
    label: String,
    color: Color,
    routes: List<ClimbingRoute>,
    onPickRoute: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
        if (routes.isEmpty()) {
            Text("—", style = MaterialTheme.typography.labelSmall, color = SandMuted)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(routes.take(4), key = { it.id }) { r ->
                    Surface(
                        color = color.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPickRoute(r.id) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = "${r.grade} · ${r.name}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ChalkWhite
                            )
                        }
                    }
                }
            }
        }
    }
}
