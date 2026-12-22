package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.VerticalGripAudioEngine
import com.example.data.ClimberRepository
import com.example.data.RouteCatalog
import com.example.data.RouteProgressRepository
import com.example.data.VerticalGripDatabase
import com.example.engine3d.GripMapStorage
import com.example.engine3d.PortraitCacheManager
import com.example.model.AppSettingsRepository
import com.example.model.CareerCatalog
import com.example.model.ClimbingEvent
import com.example.ui.AppScreen
import com.example.ui.ClimbingViewModel
import com.example.ui.components.GuideDialog
import com.example.ui.editor.CharacterEditorScreen
import com.example.ui.game.ClimbingGameScreen
import com.example.ui.home.HomeScreen
import com.example.ui.settings.SettingsDialog
import com.example.ui.theme.VerticalGripTheme

class MainActivity : ComponentActivity() {

    private lateinit var audioEngine: VerticalGripAudioEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        audioEngine = VerticalGripAudioEngine()

        val db = VerticalGripDatabase.getInstance(applicationContext)
        val repository = RouteProgressRepository(db.routeRecordDao())
        val climberRepository = ClimberRepository(db.climberDao())
        val settingsRepository = AppSettingsRepository(applicationContext)
        val gripMapStorage = GripMapStorage(applicationContext)
        val portraitCacheManager = PortraitCacheManager(applicationContext)
        val factory = ClimbingViewModel.Factory(
            repository = repository,
            climberRepository = climberRepository,
            settingsRepository = settingsRepository,
            audioEngine = audioEngine,
            gripMapStorage = gripMapStorage,
            portraitCacheManager = portraitCacheManager
        )

        setContent {
            VerticalGripTheme {
                val viewModel: ClimbingViewModel = viewModel(factory = factory)
                val screen by viewModel.screen.collectAsState()
                val routeRecords by viewModel.routeRecords.collectAsState()
                val climberEntities by viewModel.climberEntities.collectAsState()
                val portraits by viewModel.portraits.collectAsState()
                val appSettings by viewModel.appSettings.collectAsState()
                val selectedCharacterId by viewModel.selectedCharacterId.collectAsState()
                val selectedCragId by viewModel.selectedCragId.collectAsState()
                val selectedPreviewRouteId by viewModel.selectedPreviewRouteId.collectAsState()
                val currentMonth by viewModel.currentMonth.collectAsState()
                val showGuide by viewModel.showGuide.collectAsState()
                val showSettings by viewModel.showSettings.collectAsState()
                val isNewBest by viewModel.isNewBest.collectAsState()
                val isFirstAscent by viewModel.isFirstAscent.collectAsState()
                val showGripHeatmap by viewModel.showGripHeatmap.collectAsState()
                val orbitYawDeg by viewModel.orbitYawDeg.collectAsState()
                val orbitPitchDeg by viewModel.orbitPitchDeg.collectAsState()
                val activeVisualProfile by viewModel.activeVisualProfile.collectAsState()
                val lastTrainingBanner by viewModel.lastTrainingBanner.collectAsState()
                val lastTrainingReport by viewModel.lastTrainingReport.collectAsState()
                val surfaceField by viewModel.surfaceField.collectAsState()
                val snapshot by viewModel.snapshot.collectAsState()

                val haptic = LocalHapticFeedback.current
                LaunchedEffect(viewModel) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is ClimbingEvent.HoldGrabbed,
                            is ClimbingEvent.ShakeStarted,
                            is ClimbingEvent.BoltClipped -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            is ClimbingEvent.LimbSlipped,
                            is ClimbingEvent.FallStarted,
                            is ClimbingEvent.RopeCaught,
                            is ClimbingEvent.GroundFall,
                            is ClimbingEvent.SummitReached -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            is ClimbingEvent.HoldReleased,
                            is ClimbingEvent.LoweringStarted -> Unit
                        }
                    }
                }

                Crossfade(
                    targetState = screen,
                    animationSpec = tween(220),
                    label = "screen_crossfade"
                ) { active ->
                    when (active) {
                        is AppScreen.Home -> HomeScreen(
                            characters = viewModel.baseCharacters,
                            climberEntities = climberEntities,
                            portraits = portraits,
                            selectedCharacterId = selectedCharacterId,
                            crags = viewModel.crags,
                            selectedCragId = selectedCragId,
                            routeRecords = routeRecords,
                            currentMonth = currentMonth,
                            bannerMessage = lastTrainingBanner,
                            onDismissBanner = viewModel::dismissTrainingBanner,
                            onSelectCharacter = viewModel::selectCharacter,
                            onEditCharacter = viewModel::openCharacterEditor,
                            onSelectCrag = viewModel::selectCragInCarousel,
                            onOpenCrag = viewModel::openCrag,
                            onOpenSettings = viewModel::openSettings,
                            onOpenGuide = viewModel::openGuide
                        )

                        is AppScreen.CragView -> ClimbingGameScreen(
                            cragBrowseMode = true,
                            crag = RouteCatalog.cragById(active.cragId),
                            selectedPreviewRouteId = selectedPreviewRouteId,
                            routeRecords = routeRecords,
                            activeSkills = viewModel.currentSkills(),
                            activeIsFemale = viewModel.currentIsFemale(),
                            snapshot = snapshot,
                            surfaceField = surfaceField,
                            visualProfile = activeVisualProfile,
                            currentMonth = currentMonth,
                            graphicsQuality = appSettings.graphicsQuality,
                            orbitYawDeg = orbitYawDeg,
                            orbitPitchDeg = orbitPitchDeg,
                            showHeatmap = false,
                            isNewBest = false,
                            isFirstAscent = false,
                            trainingReport = null,
                            classifiedCragRoutes = viewModel.classifiedRoutesFor(active.cragId),
                            onPhysicsStep = viewModel::stepPhysicsFromGL,
                            onOrbitDrag = viewModel::orbitCameraBy,
                            onResetOrbit = viewModel::resetOrbitCamera,
                            onSelectPreviewRoute = viewModel::selectPreviewRoute,
                            onStartRoute = viewModel::startRoute,
                            onJoystickDragStart = viewModel::onJoystickDragStart,
                            onJoystickDrag = viewModel::onJoystickDrag,
                            onJoystickRelease = viewModel::onJoystickRelease,
                            onJoystickShakeOut = viewModel::onJoystickShakeOut,
                            onGrabRope = viewModel::onGrabRopePad,
                            onCancelRopeClip = viewModel::onCancelRopeClip,
                            onResumeFromLastBolt = viewModel::resumeFromLastBolt,
                            onManualLower = viewModel::startManualLowering,
                            onSkipLowering = viewModel::skipLowering,
                            onRestart = viewModel::restartCurrentRoute,
                            onNextRoute = viewModel::startNextRoute,
                            onOpenSettings = viewModel::openSettings,
                            onBack = viewModel::backFromCragView
                        )

                        is AppScreen.Climbing -> ClimbingGameScreen(
                            cragBrowseMode = false,
                            crag = RouteCatalog.cragById(active.cragId),
                            selectedPreviewRouteId = active.routeId,
                            routeRecords = routeRecords,
                            activeSkills = viewModel.currentSkills(),
                            activeIsFemale = viewModel.currentIsFemale(),
                            snapshot = snapshot,
                            surfaceField = surfaceField,
                            visualProfile = activeVisualProfile,
                            currentMonth = currentMonth,
                            graphicsQuality = appSettings.graphicsQuality,
                            orbitYawDeg = orbitYawDeg,
                            orbitPitchDeg = orbitPitchDeg,
                            showHeatmap = showGripHeatmap,
                            isNewBest = isNewBest,
                            isFirstAscent = isFirstAscent,
                            trainingReport = lastTrainingReport,
                            classifiedCragRoutes = viewModel.classifiedRoutesFor(active.cragId),
                            onPhysicsStep = viewModel::stepPhysicsFromGL,
                            onOrbitDrag = viewModel::orbitCameraBy,
                            onResetOrbit = viewModel::resetOrbitCamera,
                            onSelectPreviewRoute = viewModel::selectPreviewRoute,
                            onStartRoute = viewModel::startRoute,
                            onJoystickDragStart = viewModel::onJoystickDragStart,
                            onJoystickDrag = viewModel::onJoystickDrag,
                            onJoystickRelease = viewModel::onJoystickRelease,
                            onJoystickShakeOut = viewModel::onJoystickShakeOut,
                            onGrabRope = viewModel::onGrabRopePad,
                            onCancelRopeClip = viewModel::onCancelRopeClip,
                            onResumeFromLastBolt = viewModel::resumeFromLastBolt,
                            onManualLower = viewModel::startManualLowering,
                            onSkipLowering = viewModel::skipLowering,
                            onRestart = viewModel::restartCurrentRoute,
                            onNextRoute = viewModel::startNextRoute,
                            onOpenSettings = viewModel::openSettings,
                            onBack = viewModel::backFromClimbing
                        )

                        is AppScreen.CharacterEditor -> {
                            val baseChar = CareerCatalog.characterById(active.characterId)
                            CharacterEditorScreen(
                                baseCharacter = baseChar,
                                initialName = viewModel.currentDisplayName(active.characterId),
                                initialIsFemale = viewModel.currentIsFemale(active.characterId),
                                initialHeightCm = viewModel.currentHeightCm(active.characterId),
                                initialSkills = viewModel.currentSkills(active.characterId),
                                initialAppearance = viewModel.currentAppearance(active.characterId),
                                portraitPath = portraits[active.characterId],
                                surfaceField = surfaceField,
                                snapshot = snapshot,
                                cragId = selectedCragId,
                                currentMonth = currentMonth,
                                graphicsQuality = appSettings.graphicsQuality,
                                onSave = { n, fem, hCm, wKg, mMass, app ->
                                    viewModel.saveCharacterProfile(active.characterId, n, fem, hCm, wKg, mMass, app)
                                },
                                onReset = { viewModel.resetCharacterAppearance(active.characterId) },
                                onBack = viewModel::backFromEditor
                            )
                        }
                    }
                }

                if (showGuide) {
                    GuideDialog(onDismiss = viewModel::closeGuide)
                }

                if (showSettings) {
                    SettingsDialog(
                        settings = appSettings,
                        onSelectQuality = viewModel::updateGraphicsQuality,
                        onMusicVolumeChange = viewModel::updateMusicVolume,
                        onToggleMusicMute = viewModel::setMusicMuted,
                        onSfxVolumeChange = viewModel::updateSfxVolume,
                        onToggleSfxMute = viewModel::setSfxMuted,
                        onDismiss = viewModel::closeSettings
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::audioEngine.isInitialized) audioEngine.start()
    }

    override fun onPause() {
        if (::audioEngine.isInitialized) audioEngine.stop()
        super.onPause()
    }

    override fun onDestroy() {
        if (::audioEngine.isInitialized) audioEngine.stop()
        super.onDestroy()
    }
}
