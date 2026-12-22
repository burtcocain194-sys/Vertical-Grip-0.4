package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.MusicMode
import com.example.audio.VerticalGripAudioEngine
import com.example.data.ClimberEntity
import com.example.data.ClimberRepository
import com.example.data.RouteCatalog
import com.example.data.RouteProgressRepository
import com.example.data.RouteRecord
import com.example.engine.ClimbingPhysicsEngine
import com.example.engine3d.GripMapStorage
import com.example.engine3d.PortraitCacheManager
import com.example.engine3d.RockSurfaceField
import com.example.model.AppSettings
import com.example.model.AppSettingsRepository
import com.example.model.CareerCatalog
import com.example.model.CareerCharacter
import com.example.model.CharacterAppearance
import com.example.model.CharacterSkills
import com.example.model.CharacterVisualProfile
import com.example.model.ClimbPhase
import com.example.model.ClimbTrainingReport
import com.example.model.ClimbingEvent
import com.example.model.ClimbingRoute
import com.example.model.CragArea
import com.example.model.CragClimateResolver
import com.example.model.EnvironmentTheme
import com.example.model.GraphicsQuality
import com.example.model.LifeStage
import com.example.model.LimbType
import com.example.model.PhysicsSnapshot
import com.example.model.RouteDifficultyAdvisor
import com.example.model.RouteFitCategory
import com.example.model.SeasonalEnvironmentProfile
import com.example.model.SkillType
import com.example.model.Vec2
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Home : AppScreen
    data class CragView(val cragId: String) : AppScreen
    data class Climbing(val routeId: String, val cragId: String) : AppScreen
    data class CharacterEditor(val characterId: String) : AppScreen
}

class ClimbingViewModel(
    private val repository: RouteProgressRepository,
    private val climberRepository: ClimberRepository,
    private val settingsRepository: AppSettingsRepository,
    private val audioEngine: VerticalGripAudioEngine,
    private val gripMapStorage: GripMapStorage? = null,
    private val portraitCacheManager: PortraitCacheManager? = null
) : ViewModel() {

    val crags: List<CragArea> = RouteCatalog.crags
    val routes: List<ClimbingRoute> = RouteCatalog.allRoutes
    val baseCharacters: List<CareerCharacter> = CareerCatalog.characters

    val routeRecords: StateFlow<Map<String, RouteRecord>> = repository.allRecords
        .map { list -> list.associateBy { it.routeId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val climberEntities: StateFlow<Map<String, ClimberEntity>> = climberRepository.allClimbers
        .map { list -> list.associateBy { it.characterId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val portraits: StateFlow<Map<String, String>> =
        portraitCacheManager?.portraits ?: MutableStateFlow(emptyMap())

    val appSettings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _selectedCharacterId = MutableStateFlow(CareerCatalog.characters.first().id)
    val selectedCharacterId: StateFlow<String> = _selectedCharacterId.asStateFlow()

    private val _selectedCragId = MutableStateFlow(RouteCatalog.crags.first().id)
    val selectedCragId: StateFlow<String> = _selectedCragId.asStateFlow()

    private val _selectedPreviewRouteId = MutableStateFlow<String?>(RouteCatalog.crags.first().routes.first().id)
    val selectedPreviewRouteId: StateFlow<String?> = _selectedPreviewRouteId.asStateFlow()

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _showGuide = MutableStateFlow(false)
    val showGuide: StateFlow<Boolean> = _showGuide.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showFirstTip = MutableStateFlow(true)
    val showFirstTip: StateFlow<Boolean> = _showFirstTip.asStateFlow()

    private val _isNewBest = MutableStateFlow(false)
    val isNewBest: StateFlow<Boolean> = _isNewBest.asStateFlow()

    private val _isFirstAscent = MutableStateFlow(false)
    val isFirstAscent: StateFlow<Boolean> = _isFirstAscent.asStateFlow()

    private val _activeVisualProfile = MutableStateFlow<CharacterVisualProfile?>(null)
    val activeVisualProfile: StateFlow<CharacterVisualProfile?> = _activeVisualProfile.asStateFlow()

    private val _showGripHeatmap = MutableStateFlow(false)
    val showGripHeatmap: StateFlow<Boolean> = _showGripHeatmap.asStateFlow()

    private val _orbitYawDeg = MutableStateFlow(0f)
    val orbitYawDeg: StateFlow<Float> = _orbitYawDeg.asStateFlow()

    private val _orbitPitchDeg = MutableStateFlow(0f)
    val orbitPitchDeg: StateFlow<Float> = _orbitPitchDeg.asStateFlow()

    private val _lastTrainingBanner = MutableStateFlow<String?>(null)
    val lastTrainingBanner: StateFlow<String?> = _lastTrainingBanner.asStateFlow()

    private val _lastTrainingReport = MutableStateFlow<ClimbTrainingReport?>(null)
    val lastTrainingReport: StateFlow<ClimbTrainingReport?> = _lastTrainingReport.asStateFlow()

    private val _currentMonth = MutableStateFlow(5)
    val currentMonth: StateFlow<Int> = _currentMonth.asStateFlow()

    private var engine = ClimbingPhysicsEngine(routes.first())

    private val _surfaceField = MutableStateFlow(engine.rockSurface)
    val surfaceField: StateFlow<RockSurfaceField> = _surfaceField.asStateFlow()

    private val _snapshot = MutableStateFlow(engine.snapshot())
    val snapshot: StateFlow<PhysicsSnapshot> = _snapshot.asStateFlow()

    private val _events = MutableSharedFlow<ClimbingEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ClimbingEvent> = _events.asSharedFlow()

    private var summitSavedForRun = false
    private var lastVisitedCragId: String? = null
    private var lastLowerTickMs: Long = 0L
    private var lastHeartbeatMs: Long = 0L
    @Volatile private var lastUiEmitMs: Long = 0L

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { s ->
                _currentMonth.value = s.currentMonth
                audioEngine.applySettings(s)
            }
        }
        viewModelScope.launch {
            val saved = settingsRepository.settings.first()
            _currentMonth.value = saved.currentMonth
            audioEngine.applySettings(saved)
            audioEngine.setMusicState(MusicMode.MENU_RELAXED, 72f)
            audioEngine.setAmbience(CragClimateResolver.resolve(_selectedCragId.value, saved.currentMonth).ambienceType)
        }
        viewModelScope.launch {
            climberRepository.selectClimber(_selectedCharacterId.value)
        }
        viewModelScope.launch {
            climberEntities.collect {
                refreshAllPortraits()
            }
        }
        refreshActiveVisual()
        refreshAllPortraits()
    }

    private fun refreshAllPortraits() {
        val mgr = portraitCacheManager ?: return
        val profiles = baseCharacters.map { c -> c.id to visualProfileFor(c.id) }
        viewModelScope.launch {
            for ((id, visual) in profiles) {
                mgr.ensurePortrait(id, visual)
            }
        }
    }

    private fun refreshPortraitFor(characterId: String) {
        val mgr = portraitCacheManager ?: return
        val visual = visualProfileFor(characterId)
        viewModelScope.launch {
            mgr.ensurePortrait(characterId, visual)
        }
    }

    fun currentSeasonalProfile(cragId: String = _selectedCragId.value): SeasonalEnvironmentProfile =
        CragClimateResolver.resolve(cragId, _currentMonth.value)

    fun currentSkills(charId: String = _selectedCharacterId.value): CharacterSkills =
        climberEntities.value[charId]?.toSkills() ?: CareerCatalog.characterById(charId).baseSkills

    fun currentDisplayName(charId: String = _selectedCharacterId.value): String =
        climberEntities.value[charId]?.displayName ?: CareerCatalog.characterById(charId).name

    fun currentIsFemale(charId: String = _selectedCharacterId.value): Boolean =
        climberEntities.value[charId]?.isFemale ?: CareerCatalog.characterById(charId).isFemale

    fun currentHeightCm(charId: String = _selectedCharacterId.value): Int =
        climberEntities.value[charId]?.heightCm ?: CareerCatalog.characterById(charId).heightCm

    fun currentAppearance(charId: String = _selectedCharacterId.value): CharacterAppearance {
        val base = CareerCatalog.characterById(charId)
        return climberEntities.value[charId]?.toAppearance(base.appearance) ?: base.appearance
    }

    fun visualProfileFor(charId: String = _selectedCharacterId.value): CharacterVisualProfile {
        val base = CareerCatalog.characterById(charId)
        val skills = currentSkills(charId)
        val app = currentAppearance(charId)
        val hCm = currentHeightCm(charId)
        return CharacterVisualProfile.from(
            character = base,
            stage = LifeStage.ADULT_PRO,
            skills = skills,
            overrideAppearance = app,
            overrideHeightCm = hCm
        )
    }

    private fun refreshActiveVisual() {
        _activeVisualProfile.value = visualProfileFor(_selectedCharacterId.value)
    }

    fun selectCharacter(characterId: String) {
        audioEngine.playUiTap()
        _selectedCharacterId.value = characterId
        refreshActiveVisual()
        viewModelScope.launch {
            climberRepository.selectClimber(characterId)
            refreshActiveVisual()
        }
    }

    fun selectCragInCarousel(cragId: String) {
        audioEngine.playUiTap()
        _selectedCragId.value = cragId
        _selectedPreviewRouteId.value = RouteCatalog.cragById(cragId).routes.firstOrNull()?.id
        audioEngine.setAmbience(CragClimateResolver.resolve(cragId, _currentMonth.value).ambienceType)
    }

    fun openHome() {
        audioEngine.playUiTap()
        _showSettings.value = false
        _screen.value = AppScreen.Home
        audioEngine.setMusicState(MusicMode.MENU_RELAXED, 72f)
    }

    fun openSettings() {
        audioEngine.playUiTap()
        _showSettings.value = true
    }

    fun closeSettings() {
        audioEngine.playUiTap()
        _showSettings.value = false
    }

    fun openGuide() {
        audioEngine.playUiTap()
        _showGuide.value = true
    }

    fun closeGuide() {
        audioEngine.playUiTap()
        _showGuide.value = false
    }

    fun dismissFirstTip() {
        _showFirstTip.value = false
    }

    fun dismissTrainingBanner() {
        _lastTrainingBanner.value = null
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        audioEngine.playUiTap()
        viewModelScope.launch {
            settingsRepository.setGraphicsQuality(quality)
        }
    }

    fun updateMusicVolume(volume: Float) {
        viewModelScope.launch {
            settingsRepository.setMusicVolume(volume)
        }
    }

    fun setMusicMuted(muted: Boolean) {
        audioEngine.playUiTap()
        viewModelScope.launch {
            settingsRepository.setMusicMuted(muted)
        }
    }

    fun updateSfxVolume(volume: Float) {
        viewModelScope.launch {
            settingsRepository.setSfxVolume(volume)
        }
    }

    fun setSfxMuted(muted: Boolean) {
        audioEngine.playUiTap()
        viewModelScope.launch {
            settingsRepository.setSfxMuted(muted)
        }
    }

    private fun advanceMonthIfCragChanged(cragId: String) {
        val prev = lastVisitedCragId
        if (prev != null && prev != cragId) {
            val nextMonth = (_currentMonth.value % 12) + 1
            _currentMonth.value = nextMonth
            viewModelScope.launch {
                settingsRepository.setCurrentMonth(nextMonth)
            }
        }
        lastVisitedCragId = cragId
        audioEngine.setAmbience(CragClimateResolver.resolve(cragId, _currentMonth.value).ambienceType)
    }

    fun openCrag(cragId: String) {
        audioEngine.playUiTap()
        advanceMonthIfCragChanged(cragId)
        _selectedCragId.value = cragId
        val crag = RouteCatalog.cragById(cragId)
        val firstRoute = crag.routes.first()
        _selectedPreviewRouteId.value = firstRoute.id

        val field = RockSurfaceField(firstRoute)
        _surfaceField.value = field
        _orbitYawDeg.value = 0f
        _orbitPitchDeg.value = 0f
        _lastTrainingReport.value = null
        refreshActiveVisual()

        engine.reset(
            newRoute = firstRoute,
            existingSurface = field,
            environment = EnvironmentTheme.OUTDOOR_CRAG,
            hasRope = true,
            hasClippingUI = true,
            showClipTutorialOverlay = false,
            skills = currentSkills(),
            isFemale = currentIsFemale(),
            isFirstAscent = (routeRecords.value[firstRoute.id]?.completedCount ?: 0) == 0,
            heightScale = visualProfileFor().heightScale,
            isTopRope = false,
            activeIndoorRouteId = null,
            startOnGround = true
        )
        _snapshot.value = engine.snapshot()
        _screen.value = AppScreen.CragView(cragId)
        audioEngine.setMusicState(MusicMode.MENU_RELAXED, 74f)
    }

    fun selectPreviewRoute(routeId: String) {
        audioEngine.playUiTap()
        _selectedPreviewRouteId.value = routeId
    }

    fun openCharacterEditor(characterId: String = _selectedCharacterId.value) {
        audioEngine.playUiTap()
        _selectedCharacterId.value = characterId
        refreshActiveVisual()
        _screen.value = AppScreen.CharacterEditor(characterId)
        audioEngine.setMusicState(MusicMode.MENU_RELAXED, 72f)
    }

    fun saveCharacterProfile(
        characterId: String,
        displayName: String,
        isFemale: Boolean,
        heightCm: Int,
        targetWeightKg: Float,
        muscleMassPercent: Float,
        appearance: CharacterAppearance
    ) {
        audioEngine.playUiTap()
        viewModelScope.launch {
            val saved = climberRepository.saveCustomProfile(
                characterId = characterId,
                displayName = displayName,
                isFemale = isFemale,
                heightCm = heightCm,
                targetWeightKg = targetWeightKg,
                appearance = appearance,
                muscleMassPercent = muscleMassPercent
            )
            refreshActiveVisual()
            portraitCacheManager?.ensurePortrait(
                characterId,
                CharacterVisualProfile.from(
                    character = CareerCatalog.characterById(characterId),
                    stage = LifeStage.ADULT_PRO,
                    skills = saved.toSkills(),
                    overrideAppearance = saved.toAppearance(CareerCatalog.characterById(characterId).appearance),
                    overrideHeightCm = saved.heightCm
                )
            )
            _lastTrainingBanner.value = "Profil von ${displayName.trim().ifEmpty { currentDisplayName(characterId) }} gespeichert."
        }
    }

    fun resetCharacterAppearance(characterId: String) {
        audioEngine.playUiTap()
        viewModelScope.launch {
            val reset = climberRepository.resetAppearance(characterId)
            refreshActiveVisual()
            portraitCacheManager?.ensurePortrait(
                characterId,
                CharacterVisualProfile.from(
                    character = CareerCatalog.characterById(characterId),
                    stage = LifeStage.ADULT_PRO,
                    skills = reset.toSkills(),
                    overrideAppearance = reset.toAppearance(CareerCatalog.characterById(characterId).appearance),
                    overrideHeightCm = reset.heightCm
                )
            )
            _lastTrainingBanner.value = "Aussehen auf Standard zurückgesetzt."
        }
    }

    fun startRoute(routeId: String) {
        audioEngine.playUiTap()
        val route = RouteCatalog.getRoute(routeId)
        val cragId = route.cragId.ifEmpty { CragClimateResolver.cragIdFromRouteId(route.id) }
        val activeMonth = _currentMonth.value
        val routeIndex = RouteCatalog.cragById(cragId).routes.indexOfFirst { it.id == route.id }.coerceAtLeast(0)
        val closure = CragClimateResolver.closureForRoute(cragId, routeIndex, activeMonth)
        if (closure?.isHardBlock == true) {
            _lastTrainingBanner.value = "${closure.title}: ${closure.detail}"
            return
        }
        advanceMonthIfCragChanged(cragId)
        _selectedCragId.value = cragId
        _selectedPreviewRouteId.value = route.id

        val seasonProf = CragClimateResolver.resolve(cragId, _currentMonth.value)
        val charId = _selectedCharacterId.value
        val skills = currentSkills(charId)
        val isFem = currentIsFemale(charId)
        val visual = visualProfileFor(charId)
        val isFirstAscent = (routeRecords.value[route.id]?.completedCount ?: 0) == 0

        val field = RockSurfaceField(route)
        gripMapStorage?.loadInto(route.id, field)

        summitSavedForRun = false
        _lastTrainingReport.value = null
        _isNewBest.value = false
        _isFirstAscent.value = isFirstAscent
        _showFirstTip.value = true
        _orbitYawDeg.value = 0f
        _orbitPitchDeg.value = 0f
        _activeVisualProfile.value = visual

        engine.reset(
            newRoute = route,
            existingSurface = field,
            environment = if (seasonProf.isCoastal) EnvironmentTheme.MEDITERRANEAN_COVE else EnvironmentTheme.OUTDOOR_CRAG,
            hasRope = true,
            hasClippingUI = true,
            showClipTutorialOverlay = false,
            skills = skills,
            isFemale = isFem,
            isFirstAscent = isFirstAscent,
            heightScale = visual.heightScale,
            isTopRope = false,
            activeIndoorRouteId = null,
            startOnGround = true,
            frictionMultiplier = seasonProf.frictionMultiplier,
            isWaterFloor = seasonProf.hasWaterFloor
        )
        _surfaceField.value = field
        _snapshot.value = engine.snapshot()
        _screen.value = AppScreen.Climbing(route.id, cragId)
        // Always start every route with relaxed music!
        audioEngine.setMusicState(MusicMode.CLIMB_ADAPTIVE, 74f)
        viewModelScope.launch {
            repository.recordAttempt(route.id)
        }
    }

    fun startManualLowering() {
        audioEngine.playUiTap()
        engine.startManualLowering()
        _snapshot.value = engine.snapshot()
    }

    fun skipLowering() {
        audioEngine.playUiTap()
        engine.skipLowering()
        _snapshot.value = engine.snapshot()
    }

    fun restartCurrentRoute() {
        val climbing = _screen.value as? AppScreen.Climbing ?: return
        startRoute(climbing.routeId)
    }

    fun startNextRoute() {
        val climbing = _screen.value as? AppScreen.Climbing ?: return
        val idx = routes.indexOfFirst { it.id == climbing.routeId }
        val next = routes.getOrNull(idx + 1) ?: routes.first()
        startRoute(next.id)
    }

    fun backFromClimbing() {
        audioEngine.playUiTap()
        savePartialClimbTrainingIfEarned()
        val climbing = _screen.value as? AppScreen.Climbing
        val cragId = climbing?.cragId ?: _selectedCragId.value
        _lastTrainingReport.value = null
        openCrag(cragId)
    }

    fun backFromCragView() {
        openHome()
    }

    fun backFromEditor() {
        openHome()
    }

    private fun savePartialClimbTrainingIfEarned() {
        if (summitSavedForRun) return
        val report = engine.buildTrainingReport(isSummit = false)
        if (!report.hasEarnedProgress) return
        summitSavedForRun = true
        val charId = _selectedCharacterId.value
        viewModelScope.launch {
            val (before, after) = climberRepository.applySkillGains(
                characterId = charId,
                gains = report.skillGains,
                muscleGains = report.muscleGains,
                fatDeltaKg = report.fatDeltaKg
            )
            _lastTrainingReport.value = report.copy(beforeSkills = before, afterSkills = after)
        }
    }

    fun classifiedRoutesFor(cragId: String = _selectedCragId.value): Map<RouteFitCategory, List<ClimbingRoute>> {
        val crag = RouteCatalog.cragById(cragId)
        val skills = currentSkills()
        val isFem = currentIsFemale()
        return crag.routes.groupBy { RouteDifficultyAdvisor.classifyRoute(it, skills, isFem) }
    }

    fun recommendedRoutesAcrossWorld(): Map<RouteFitCategory, List<ClimbingRoute>> {
        val skills = currentSkills()
        val isFem = currentIsFemale()
        val byCat = routes.groupBy { RouteDifficultyAdvisor.classifyRoute(it, skills, isFem) }
        return byCat.mapValues { (_, list) -> list.take(3) }
    }

    fun resumeFromLastBolt() {
        audioEngine.playUiTap()
        engine.resumeFromLastBolt()
        _snapshot.value = engine.snapshot()
    }

    fun toggleGripHeatmap() {
        audioEngine.playUiTap()
        _showGripHeatmap.value = !_showGripHeatmap.value
    }

    fun orbitCameraBy(deltaYawDeg: Float, deltaPitchDeg: Float) {
        _orbitYawDeg.value = (_orbitYawDeg.value + deltaYawDeg).coerceIn(-72f, 72f)
        _orbitPitchDeg.value = (_orbitPitchDeg.value + deltaPitchDeg).coerceIn(-35f, 42f)
    }

    fun resetOrbitCamera() {
        _orbitYawDeg.value = 0f
        _orbitPitchDeg.value = 0f
    }

    fun onJoystickDragStart(limb: LimbType) {
        _showFirstTip.value = false
        engine.onJoystickDragStart(limb)
        _snapshot.value = engine.snapshot()
    }

    fun onJoystickDrag(limb: LimbType, normalizedVector: Vec2) {
        engine.onJoystickDrag(limb, normalizedVector)
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastUiEmitMs >= 24L) {
            lastUiEmitMs = nowMs
            _snapshot.value = engine.snapshot()
        }
    }

    fun onJoystickRelease(limb: LimbType) {
        engine.onJoystickRelease(limb)
        _snapshot.value = engine.snapshot()
    }

    fun onJoystickShakeOut(limb: LimbType, fromWiggle: Boolean) {
        _showFirstTip.value = false
        engine.triggerShakeOut(limb, fromWiggle)
        _snapshot.value = engine.snapshot()
    }

    fun onGrabRopePad(preferredLimb: LimbType? = null) {
        _showFirstTip.value = false
        engine.triggerGrabRope(preferredLimb)
        _snapshot.value = engine.snapshot()
    }

    fun onCancelRopeClip() {
        engine.cancelRopeClip()
        _snapshot.value = engine.snapshot()
    }

    fun stepPhysicsFromGL(dtSeconds: Float): PhysicsSnapshot {
        val currentScreen = _screen.value
        if (currentScreen !is AppScreen.Climbing || _showGuide.value || _showSettings.value) {
            return engine.snapshot()
        }
        val emitted = engine.step(dtSeconds)
        val snap = engine.snapshot()

        // Smooth live adaptive music driven by real-time heart rate & phase!
        when (snap.phase) {
            ClimbPhase.CLIMBING -> audioEngine.setMusicState(MusicMode.CLIMB_ADAPTIVE, snap.heartRateBpm.toFloat())
            ClimbPhase.FALLING, ClimbPhase.CAUGHT_ON_ROPE -> audioEngine.setMusicState(MusicMode.CLIMB_ADAPTIVE, maxOf(snap.heartRateBpm.toFloat(), 148f))
            ClimbPhase.LOWERING -> {
                audioEngine.setMusicState(MusicMode.LOWERING_RELEASE, 86f)
                val now = System.currentTimeMillis()
                if (now - lastLowerTickMs >= 480L) {
                    lastLowerTickMs = now
                    audioEngine.playRopeLowerTick()
                }
            }
            ClimbPhase.SUMMIT -> audioEngine.setMusicState(MusicMode.SUMMIT_CELEBRATE, 92f)
        }

        // Subtle heartbeat audio when pulse runs very high during climbing
        val nowMs = System.currentTimeMillis()
        if (snap.phase == ClimbPhase.CLIMBING && snap.heartRateBpm >= 162) {
            val beatGap = (60_000L / snap.heartRateBpm.coerceAtLeast(100)).coerceIn(320L, 620L)
            if (nowMs - lastHeartbeatMs >= beatGap) {
                lastHeartbeatMs = nowMs
                audioEngine.playHeartbeat()
            }
        }

        if (emitted.isNotEmpty() || nowMs - lastUiEmitMs >= 80L) {
            lastUiEmitMs = nowMs
            _snapshot.value = snap
        }

        val wet = currentSeasonalProfile(currentScreen.cragId).wetnessBoost
        for (event in emitted) {
            _events.tryEmit(event)
            when (event) {
                is ClimbingEvent.HoldGrabbed -> audioEngine.playHoldContact(event.limb.isHand, wet)
                is ClimbingEvent.HoldReleased -> Unit
                is ClimbingEvent.LimbSlipped -> audioEngine.playSlip()
                is ClimbingEvent.ShakeStarted -> audioEngine.playChalkPuff()
                is ClimbingEvent.BoltClipped -> {
                    if (event.isAnchor) audioEngine.playAnchorClip() else audioEngine.playQuickdrawClip()
                }
                is ClimbingEvent.FallStarted -> audioEngine.playSlip()
                is ClimbingEvent.RopeCaught -> audioEngine.playFallCatch()
                is ClimbingEvent.GroundFall -> {
                    audioEngine.playFallCatch()
                    val map = mutableMapOf<SkillType, Float>()
                    for (p in event.info.penalties) {
                        val st = when (p.label) {
                            "Mut" -> SkillType.MUT
                            "Ausdauer" -> SkillType.AUSDAUER
                            "Kraft" -> SkillType.KRAFT
                            "Flexibilität" -> SkillType.GELENKIGKEIT
                            "Balance" -> SkillType.BALANCE
                            else -> null
                        }
                        if (st != null) map[st] = p.delta
                    }
                    if (map.isNotEmpty()) {
                        val charId = _selectedCharacterId.value
                        viewModelScope.launch {
                            climberRepository.applySkillPenalties(charId, map)
                            refreshPortraitFor(charId)
                        }
                    }
                }
                is ClimbingEvent.LoweringStarted -> Unit
                is ClimbingEvent.SummitReached -> {
                    if (!summitSavedForRun) {
                        summitSavedForRun = true
                        audioEngine.playSummitChime()
                        val isSummitTop = snap.loweringIsAnchorTop
                        val report = engine.buildTrainingReport(isSummit = isSummitTop)
                        _lastTrainingReport.value = report
                        val charId = _selectedCharacterId.value
                        viewModelScope.launch {
                            val (before, after) = climberRepository.applySkillGains(
                                characterId = charId,
                                gains = report.skillGains,
                                muscleGains = report.muscleGains,
                                fatDeltaKg = report.fatDeltaKg
                            )
                            refreshPortraitFor(charId)
                            var newBest = false
                            var firstAsc = false
                            if (isSummitTop) {
                                val res = repository.recordSummit(snap.route.id, snap.elapsedMs, snap.falls)
                                newBest = res.first
                                firstAsc = res.second
                            }
                            _isNewBest.value = newBest
                            _isFirstAscent.value = firstAsc
                            _lastTrainingReport.value = report.copy(
                                isFirstAscent = firstAsc,
                                beforeSkills = before,
                                afterSkills = after
                            )
                        }
                    }
                }
            }
        }
        return snap
    }

    fun tickFrame(dtSeconds: Float) {
        stepPhysicsFromGL(dtSeconds)
    }

    override fun onCleared() {
        portraitCacheManager?.dispose()
        super.onCleared()
    }

    class Factory(
        private val repository: RouteProgressRepository,
        private val climberRepository: ClimberRepository,
        private val settingsRepository: AppSettingsRepository,
        private val audioEngine: VerticalGripAudioEngine,
        private val gripMapStorage: GripMapStorage? = null,
        private val portraitCacheManager: PortraitCacheManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ClimbingViewModel(
                repository = repository,
                climberRepository = climberRepository,
                settingsRepository = settingsRepository,
                audioEngine = audioEngine,
                gripMapStorage = gripMapStorage,
                portraitCacheManager = portraitCacheManager
            ) as T
        }
    }
}

fun formatClimbTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    val tenths = ((ms % 1000L) / 100L).coerceIn(0L, 9L)
    return "%d:%02d.%d".format(mins, secs, tenths)
}
