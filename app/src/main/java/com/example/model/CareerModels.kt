package com.example.model

import kotlin.math.abs

enum class MuscleGroup(
    val displayName: String,
    val shortName: String,
    val description: String
) {
    UNTERARM("Unterarm", "UA", "Greifen & Halten an Griffen"),
    OBERARM("Oberarm", "OA", "Hochziehen & Wegdrücken"),
    OBERSCHENKEL("Oberschenkel", "OS", "Aufstehen aus der Hocke"),
    WADEN("Waden", "WD", "Stehen auf kleinen Tritten"),
    RUMPF("Rumpf", "RU", "Körperspannung im Überhang")
}

enum class SkillType(
    val displayName: String,
    val shortName: String,
    val description: String
) {
    AUSDAUER("Ausdauer", "AUS", "Puls-Steuerung & Durchhaltevermögen"),
    KRAFT("Kraft", "KRF", "Gesamtwert aus 5 Muskelgruppen"),
    GELENKIGKEIT("Flexibilität", "FLX", "Bewegungsumfang & hohe Tritte"),
    MUT("Mut", "MUT", "Ruhe an Kanten, Runouts & kleinen Tritten"),
    BALANCE("Balance", "BAL", "Gewichtsverlagerung & Füße entlasten Arme"),
    GRIFFKRAFT("Griffkraft", "GRF", "Macht kleinere & rutschigere Griffe greifbar"),
    KONZENTRATION("Konzentration", "KON", "Sauberes, schnelles Greifen & Seilzug"),
    GEWICHT("Gewicht", "KG", "Masse aus Skelett, Muskeln & Fettpolster")
}

enum class HairStyle(val label: String) {
    CURLS("Locken"),
    LONG_WAVE("Langes Haar"),
    MAN_BUN("Dutt"),
    SHORT_CROP("Kurzhaar")
}

enum class GlassesStyle(val label: String) {
    NONE("Keine"),
    THIN_LARGE("Große Brille"),
    THIN_RECT("Brille"),
    SUNGLASSES("Sonnenbrille")
}

enum class TopStyle(val label: String) {
    FITTED("Eng"),
    LOOSE("Lässig"),
    RIBBED_TANK("Feinripp-Tank"),
    TSHIRT("T-Shirt")
}

enum class PantsStyle(val label: String) {
    SHORTS("Shorts"),
    LEGGINGS("Leggings"),
    LOOSE("Locker"),
    POCKET_BLACK("Taschenhose"),
    KNEE_PATCH("Knie-Schutz")
}

data class CharacterSkills(
    val ausdauer: Float = 8f,
    val kraft: Float = 8f,
    val gelenkigkeit: Float = 8f,
    val mut: Float = 8f,
    val balance: Float = 8f,
    val griffkraft: Float = 8f,
    val konzentration: Float = 8f,
    val gewicht: Float = 74f,
    val muskelUnterarm: Float = kraft,
    val muskelOberarm: Float = kraft,
    val muskelOberschenkel: Float = kraft,
    val muskelWaden: Float = kraft,
    val muskelRumpf: Float = kraft,
    val fatKg: Float = 7.5f,
    val baseFrameKg: Float = 64.0f
) {
    operator fun get(skill: SkillType): Float = when (skill) {
        SkillType.AUSDAUER -> ausdauer
        SkillType.KRAFT -> muscleAverage
        SkillType.GELENKIGKEIT -> gelenkigkeit
        SkillType.MUT -> mut
        SkillType.BALANCE -> balance
        SkillType.GRIFFKRAFT -> griffkraft
        SkillType.KONZENTRATION -> konzentration
        SkillType.GEWICHT -> bodyWeightKg()
    }

    fun getMuscle(group: MuscleGroup): Float = when (group) {
        MuscleGroup.UNTERARM -> muskelUnterarm
        MuscleGroup.OBERARM -> muskelOberarm
        MuscleGroup.OBERSCHENKEL -> muskelOberschenkel
        MuscleGroup.WADEN -> muskelWaden
        MuscleGroup.RUMPF -> muskelRumpf
    }

    val muscleAverage: Float
        get() = (muskelUnterarm + muskelOberarm + muskelOberschenkel + muskelWaden + muskelRumpf) / 5f

    /** Effective average factoring in sex-balanced physics factors (UI still shows 5..100). */
    fun effectiveAverage(isFemale: Boolean): Float {
        val strMul = if (isFemale) FEMALE_STRENGTH_FACTOR else 1.0f
        val flxMul = if (isFemale) 1.0f else MALE_FLEXIBILITY_FACTOR
        return (ausdauer + muscleAverage * strMul + gelenkigkeit * flxMul + mut + balance + griffkraft * strMul + konzentration) / 7f
    }

    fun addMuscle(group: MuscleGroup, delta: Float): CharacterSkills {
        val updated = when (group) {
            MuscleGroup.UNTERARM -> copy(muskelUnterarm = (muskelUnterarm + delta).coerceIn(5f, 100f))
            MuscleGroup.OBERARM -> copy(muskelOberarm = (muskelOberarm + delta).coerceIn(5f, 100f))
            MuscleGroup.OBERSCHENKEL -> copy(muskelOberschenkel = (muskelOberschenkel + delta).coerceIn(5f, 100f))
            MuscleGroup.WADEN -> copy(muskelWaden = (muskelWaden + delta).coerceIn(5f, 100f))
            MuscleGroup.RUMPF -> copy(muskelRumpf = (muskelRumpf + delta).coerceIn(5f, 100f))
        }
        return updated.copy(kraft = updated.muscleAverage, gewicht = updated.bodyWeightKg())
    }

    fun add(skill: SkillType, delta: Float): CharacterSkills = when (skill) {
        SkillType.AUSDAUER -> copy(ausdauer = (ausdauer + delta).coerceIn(5f, 100f))
        SkillType.KRAFT -> copy(
            muskelUnterarm = (muskelUnterarm + delta).coerceIn(5f, 100f),
            muskelOberarm = (muskelOberarm + delta).coerceIn(5f, 100f),
            muskelOberschenkel = (muskelOberschenkel + delta).coerceIn(5f, 100f),
            muskelWaden = (muskelWaden + delta).coerceIn(5f, 100f),
            muskelRumpf = (muskelRumpf + delta).coerceIn(5f, 100f)
        ).let { it.copy(kraft = it.muscleAverage, gewicht = it.bodyWeightKg()) }
        SkillType.GELENKIGKEIT -> copy(gelenkigkeit = (gelenkigkeit + delta).coerceIn(5f, 100f))
        SkillType.MUT -> copy(mut = (mut + delta).coerceIn(5f, 100f))
        SkillType.BALANCE -> copy(balance = (balance + delta).coerceIn(5f, 100f))
        SkillType.GRIFFKRAFT -> copy(griffkraft = (griffkraft + delta).coerceIn(5f, 100f))
        SkillType.KONZENTRATION -> copy(konzentration = (konzentration + delta).coerceIn(5f, 100f))
        SkillType.GEWICHT -> copy(fatKg = (fatKg + delta).coerceIn(1.5f, 28f)).let { it.copy(gewicht = it.bodyWeightKg()) }
    }

    fun addAll(delta: Float): CharacterSkills = copy(
        ausdauer = (ausdauer + delta).coerceIn(5f, 100f),
        muskelUnterarm = (muskelUnterarm + delta).coerceIn(5f, 100f),
        muskelOberarm = (muskelOberarm + delta).coerceIn(5f, 100f),
        muskelOberschenkel = (muskelOberschenkel + delta).coerceIn(5f, 100f),
        muskelWaden = (muskelWaden + delta).coerceIn(5f, 100f),
        muskelRumpf = (muskelRumpf + delta).coerceIn(5f, 100f),
        gelenkigkeit = (gelenkigkeit + delta).coerceIn(5f, 100f),
        mut = (mut + delta).coerceIn(5f, 100f),
        balance = (balance + delta).coerceIn(5f, 100f),
        griffkraft = (griffkraft + delta).coerceIn(5f, 100f),
        konzentration = (konzentration + delta).coerceIn(5f, 100f)
    ).let { it.copy(kraft = it.muscleAverage, gewicht = it.bodyWeightKg()) }

    fun adjustFat(deltaKg: Float): CharacterSkills =
        copy(fatKg = (fatKg + deltaKg).coerceIn(1.5f, 28f)).let { it.copy(gewicht = it.bodyWeightKg()) }

    fun bodyWeightKg(@Suppress("UNUSED_PARAMETER") heightScale: Float = 1.0f): Float =
        (baseFrameKg + muscleMassKg() + fatKg).coerceIn(38f, 140f)

    fun muscleMassKg(@Suppress("UNUSED_PARAMETER") heightScale: Float = 1.0f): Float =
        (muscleAverage / 100f) * 9.5f

    fun applyDetraining(daysSinceLastClimb: Float): CharacterSkills {
        if (daysSinceLastClimb <= 7f) return this
        val extraWeeks = ((daysSinceLastClimb - 7f) / 7f).coerceAtMost(12f)
        val physDrop = extraWeeks * 1.4f
        val techDrop = extraWeeks * 0.7f
        val fatGain = extraWeeks * 0.35f
        return copy(
            ausdauer = (ausdauer - physDrop * 1.15f).coerceAtLeast(5f),
            muskelUnterarm = (muskelUnterarm - physDrop).coerceAtLeast(5f),
            muskelOberarm = (muskelOberarm - physDrop).coerceAtLeast(5f),
            muskelOberschenkel = (muskelOberschenkel - physDrop * 0.85f).coerceAtLeast(5f),
            muskelWaden = (muskelWaden - physDrop * 0.85f).coerceAtLeast(5f),
            muskelRumpf = (muskelRumpf - physDrop * 0.9f).coerceAtLeast(5f),
            griffkraft = (griffkraft - physDrop * 1.05f).coerceAtLeast(5f),
            gelenkigkeit = (gelenkigkeit - techDrop * 0.95f).coerceAtLeast(5f),
            balance = (balance - techDrop * 0.65f).coerceAtLeast(5f),
            konzentration = (konzentration - techDrop * 0.65f).coerceAtLeast(5f),
            mut = (mut - techDrop * 0.55f).coerceAtLeast(5f),
            fatKg = (fatKg + fatGain).coerceAtMost(26f)
        ).let { it.copy(kraft = it.muscleAverage, gewicht = it.bodyWeightKg()) }
    }

    val average: Float
        get() = (ausdauer + muscleAverage + gelenkigkeit + mut + balance + griffkraft + konzentration) / 7f

    val muscleFactor: Float
        get() = 0.78f + ((muscleAverage + griffkraft) / 200f) * 0.72f

    fun weightLoadFactorForHeight(heightScale: Float = 1.0f): Float {
        val hNorm = heightScale.coerceIn(0.75f, 1.15f)
        val idealRefKg = 70.0f * (hNorm * hNorm)
        return (bodyWeightKg() / idealRefKg.coerceAtLeast(42f)).coerceIn(0.78f, 1.42f)
    }

    val weightLoadFactor: Float
        get() = weightLoadFactorForHeight(1.0f)

    companion object {
        const val FEMALE_STRENGTH_FACTOR = 0.70f
        const val MALE_FLEXIBILITY_FACTOR = 0.85f
    }
}

data class TrainingCategoryScore(
    val id: String,
    val label: String,
    val scorePct: Int,
    val detailText: String,
    val skillGainLabel: String
)

data class ClimbTrainingReport(
    val routeName: String,
    val routeId: String = "",
    val cragId: String = "",
    val grade: String,
    val isSummit: Boolean,
    val isFirstAscent: Boolean = false,
    val movementScore: Int,
    val effortScore: Int,
    val courageScore: Int,
    val enduranceScore: Int,
    val stretchScore: Int,
    val totalMoves: Int,
    val dynamicMoves: Int,
    val maxRunoutMeters: Float,
    val shakeOuts: Int,
    val activeClimbSeconds: Float,
    val skillGains: Map<SkillType, Float>,
    val categories: List<TrainingCategoryScore>,
    val muscleGains: Map<MuscleGroup, Float> = emptyMap(),
    val fatDeltaKg: Float = 0f,
    val avgHeartRateBpm: Int = 110,
    val optimalHrSeconds: Float = 0f,
    val highHrSeconds: Float = 0f,
    val performancePoints: Int = 0,
    val performanceGradeLabel: String = "Gut",
    val comfortRangeLabel: String = "3 – 4",
    val optimalRangeLabel: String = "4+ – 5",
    val challengingRangeLabel: String = "5+ – 6",
    val beforeSkills: CharacterSkills? = null,
    val afterSkills: CharacterSkills? = null,
    val fallsCount: Int = 0
) {
    val totalGain: Float get() = skillGains.values.sum() + muscleGains.values.sum()
    val overallScore: Int get() = ((movementScore + effortScore + courageScore + enduranceScore + stretchScore) / 5f).toInt()
    val hasEarnedProgress: Boolean get() = totalGain >= 0.05f || fatDeltaKg <= -0.02f
}

data class CharacterAppearance(
    val skinR: Float,
    val skinG: Float,
    val skinB: Float,
    val hairR: Float,
    val hairG: Float,
    val hairB: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val pantsR: Float,
    val pantsG: Float,
    val pantsB: Float,
    val shoeR: Float,
    val shoeG: Float,
    val shoeB: Float,
    val baseHeightFactor: Float = 1.0f,
    val accentHex: Long = 0xFFE86A33,
    val isFemale: Boolean = false,
    val hairStyle: HairStyle = HairStyle.SHORT_CROP,
    val glassesStyle: GlassesStyle = GlassesStyle.NONE,
    val topStyle: TopStyle = TopStyle.TSHIRT,
    val pantsStyle: PantsStyle = PantsStyle.LOOSE,
    val hasFreckles: Boolean = false,
    val hasGoatee: Boolean = false,
    val hasBroadShoulders: Boolean = false,
    val hasRounderBuild: Boolean = false,
    val hasStrongerLegs: Boolean = false,
    val hasPronouncedBrow: Boolean = false,
    val harnessR: Float = 0.22f,
    val harnessG: Float = 0.25f,
    val harnessB: Float = 0.30f,
    val harnessAccentR: Float = 0.92f,
    val harnessAccentG: Float = 0.68f,
    val harnessAccentB: Float = 0.18f,
    val shoeHeelLoopNeonOrange: Boolean = false,
    val shoeHasWhiteEmblem: Boolean = false,
    val pocketAccentRed: Boolean = false
)

enum class LifeStage(
    val ageYears: Int,
    val label: String,
    val heightScale: Float,
    val headScale: Float,
    val stageMuscleMult: Float,
    val wearsHelmet: Boolean,
    val wearsHarness: Boolean,
    val isSwimwear: Boolean
) {
    CHILD_6(6, "Kind", 0.72f, 1.24f, 0.78f, false, true, false),
    CHILD_10(10, "Jugend", 0.85f, 1.10f, 0.88f, false, true, false),
    TEEN_16(16, "Sport", 0.96f, 1.00f, 0.98f, false, true, false),
    ADULT_PRO(26, "Outdoor", 1.00f, 0.96f, 1.04f, false, true, false)
}

data class CareerCharacter(
    val id: String,
    val name: String,
    val archetype: String,
    val bio: String,
    val heightCm: Int,
    val isFemale: Boolean,
    val baseSkills: CharacterSkills,
    val appearance: CharacterAppearance
) {
    val strengthFactor: Float get() = if (isFemale) CharacterSkills.FEMALE_STRENGTH_FACTOR else 1.0f
    val flexibilityFactor: Float get() = if (isFemale) 1.0f else CharacterSkills.MALE_FLEXIBILITY_FACTOR
}

enum class EnvironmentTheme {
    PLAYGROUND_PYRAMID,
    MEDITERRANEAN_COVE,
    INDOOR_GYM,
    INDOOR_LEAD_ARENA,
    OUTDOOR_CRAG
}

enum class LevelGoalMode {
    PLAYGROUND_TOP,
    COVE_WATER_JUMP,
    INDOOR_TOPROPE,
    LEAD_CLIPPING_TUTORIAL,
    LEAD_OUTDOOR_PRO,
    FREE_BOULDER
}

data class CareerLevelDef(
    val levelNumber: Int,
    val routeId: String,
    val title: String,
    val subtitle: String,
    val locationLabel: String,
    val lifeStage: LifeStage,
    val environment: EnvironmentTheme,
    val goalMode: LevelGoalMode,
    val hasRope: Boolean,
    val hasClippingUI: Boolean,
    val showClipTutorialOverlay: Boolean = false,
    val maxWaterFallHeight: Float? = null,
    val completionTitle: String,
    val completionMessage: String
)

data class CharacterVisualProfile(
    val characterId: String,
    val lifeStage: LifeStage,
    val appearance: CharacterAppearance,
    val muscleScale: Float,
    val heightScale: Float,
    val forearmScale: Float = muscleScale,
    val upperArmScale: Float = muscleScale,
    val thighScale: Float = muscleScale,
    val calfScale: Float = muscleScale,
    val coreScale: Float = muscleScale,
    val fatScale: Float = 1.0f
) {
    fun visualHash(): Int {
        var h = 20261222
        h = 31 * h + characterId.hashCode()
        h = 31 * h + appearance.hashCode()
        h = 31 * h + (heightScale * 1000f).toInt()
        h = 31 * h + (forearmScale * 100f).toInt()
        h = 31 * h + (upperArmScale * 100f).toInt()
        h = 31 * h + (thighScale * 100f).toInt()
        h = 31 * h + (calfScale * 100f).toInt()
        h = 31 * h + (coreScale * 100f).toInt()
        h = 31 * h + (fatScale * 100f).toInt()
        return h
    }

    companion object {
        private fun segScale(stageMult: Float, muscleVal: Float, gripBonus: Float = 0f): Float {
            val m = 0.78f + ((muscleVal + gripBonus) / 100f) * 0.54f
            return (stageMult * m).coerceIn(0.68f, 1.56f)
        }

        fun from(
            character: CareerCharacter,
            stage: LifeStage,
            skills: CharacterSkills,
            overrideAppearance: CharacterAppearance? = null,
            overrideHeightCm: Int? = null
        ): CharacterVisualProfile {
            val app = overrideAppearance ?: character.appearance
            val hCm = (overrideHeightCm ?: character.heightCm).coerceIn(145, 210)
            val finalHeight = (hCm / 178f).coerceIn(0.82f, 1.18f)
            val combinedMuscle = (stage.stageMuscleMult * skills.muscleFactor).coerceIn(0.72f, 1.48f)
            val fatScale = (0.94f + (skills.fatKg / 14f) * 0.24f + if (app.hasRounderBuild) 0.10f else 0f).coerceIn(0.92f, 1.32f)
            val legBoost = if (app.hasStrongerLegs) 1.14f else 1.0f
            return CharacterVisualProfile(
                characterId = character.id,
                lifeStage = stage,
                appearance = app,
                muscleScale = combinedMuscle,
                heightScale = finalHeight,
                forearmScale = segScale(stage.stageMuscleMult, skills.muskelUnterarm, skills.griffkraft * 0.18f),
                upperArmScale = segScale(stage.stageMuscleMult, skills.muskelOberarm) * (if (app.hasBroadShoulders) 1.08f else 1.0f),
                thighScale = segScale(stage.stageMuscleMult, skills.muskelOberschenkel) * legBoost,
                calfScale = segScale(stage.stageMuscleMult, skills.muskelWaden) * legBoost,
                coreScale = (segScale(stage.stageMuscleMult, skills.muskelRumpf) * fatScale).coerceIn(0.72f, 1.55f),
                fatScale = fatScale
            )
        }
    }
}

/**
 * Classifies UIAA routes into Komfort / Optimal / Anspruchsvoll using the character's
 * effective skills (including 0.70× female strength factor AND 0.85× male flexibility factor).
 */
object RouteDifficultyAdvisor {
    fun uiaaToNumeric(grade: String): Float {
        val g = grade.trim()
        val numStr = g.takeWhile { it.isDigit() }
        val base = numStr.toFloatOrNull() ?: 4f
        val suffix = g.drop(numStr.length)
        val off = when {
            suffix.startsWith("+") -> 0.35f
            suffix.startsWith("-") -> -0.30f
            else -> 0f
        }
        return base + off
    }

    fun recommendedUiaaNumeric(skills: CharacterSkills, isFemale: Boolean): Float {
        val eff = skills.effectiveAverage(isFemale)
        return (2.9f + (eff / 100f) * 6.4f).coerceIn(3.0f, 9.2f)
    }

    fun classifyRoute(route: ClimbingRoute, skills: CharacterSkills, isFemale: Boolean): RouteFitCategory {
        val routeVal = uiaaToNumeric(route.grade)
        val target = recommendedUiaaNumeric(skills, isFemale)
        val diff = routeVal - target
        return when {
            diff <= -0.65f -> RouteFitCategory.COMFORT
            diff <= 0.75f -> RouteFitCategory.OPTIMAL
            else -> RouteFitCategory.CHALLENGING
        }
    }

    fun numericToUiaa(v: Float): String {
        val c = v.coerceIn(3.0f, 9.5f)
        val base = c.toInt()
        val frac = c - base
        return when {
            frac < 0.25f -> "$base"
            frac < 0.62f -> "$base+"
            else -> "${(base + 1).coerceAtMost(9)}-"
        }
    }

    fun rangeLabels(skills: CharacterSkills, isFemale: Boolean): Triple<String, String, String> {
        val t = recommendedUiaaNumeric(skills, isFemale)
        val comfort = "${numericToUiaa(maxOf(3f, t - 2.0f))} – ${numericToUiaa(maxOf(3f, t - 0.7f))}"
        val optimal = "${numericToUiaa(maxOf(3f, t - 0.6f))} – ${numericToUiaa(minOf(9.2f, t + 0.7f))}"
        val challenging = "${numericToUiaa(minOf(9.0f, t + 0.8f))} – ${numericToUiaa(minOf(9.4f, t + 2.1f))}"
        return Triple(comfort, optimal, challenging)
    }

    fun computePerformanceGrade(
        overallClimbPct: Int,
        route: ClimbingRoute,
        skills: CharacterSkills,
        isFemale: Boolean,
        falls: Int,
        isSummit: Boolean
    ): Pair<Int, String> {
        val routeVal = uiaaToNumeric(route.grade)
        val target = recommendedUiaaNumeric(skills, isFemale)
        val challengeBonus = ((routeVal - target) * 14f).coerceIn(-12f, 24f)
        val summitBonus = if (isSummit) 16f else -10f
        val fallPenalty = falls * 7f
        val raw = (overallClimbPct * 0.78f + summitBonus + challengeBonus - fallPenalty).coerceIn(12f, 100f).toInt()
        val label = when {
            raw >= 90 -> "Herausragend"
            raw >= 78 -> "Stark"
            raw >= 64 -> "Gut"
            raw >= 48 -> "Solide"
            else -> "Weiter üben"
        }
        return raw to label
    }

    fun pickMood(
        isSummit: Boolean,
        isFirstAscent: Boolean,
        avgRestStamina: Float,
        avgBpm: Int,
        route: ClimbingRoute,
        skills: CharacterSkills,
        isFemale: Boolean
    ): LoweringMood {
        val challengeDiff = uiaaToNumeric(route.grade) - recommendedUiaaNumeric(skills, isFemale)
        return when {
            isSummit && (isFirstAscent || challengeDiff >= 0.45f) -> LoweringMood.CELEBRATING
            avgRestStamina < 34f || avgBpm >= 152 || !isSummit -> LoweringMood.EXHAUSTED_LIMP
            else -> LoweringMood.CALM_ROUTINE
        }
    }
}

object CareerCatalog {
    val characters: List<CareerCharacter> = listOf(
        // 1. Julia (w · 175 cm · 81 kg) -> Flex 23, Kraft 29 (5 Muskeln), Rest einstellig
        CareerCharacter(
            id = "julia",
            name = "Julia",
            archetype = "Allrounderin",
            bio = "Kräftig & flexibel mit markanter Körperspannung und warmherziger Energie am Fels.",
            heightCm = 175,
            isFemale = true,
            baseSkills = CharacterSkills(
                ausdauer = 8f, kraft = 29f, gelenkigkeit = 23f, mut = 7f, balance = 8f,
                griffkraft = 9f, konzentration = 7f, gewicht = 81f,
                muskelUnterarm = 29f, muskelOberarm = 29f, muskelOberschenkel = 29f, muskelWaden = 29f, muskelRumpf = 29f,
                fatKg = 14.2f, baseFrameKg = 64.05f
            ),
            appearance = CharacterAppearance(
                skinR = 0.87f, skinG = 0.70f, skinB = 0.58f,
                hairR = 0.30f, hairG = 0.18f, hairB = 0.11f,
                shirtR = 0.62f, shirtG = 0.24f, shirtB = 0.38f,
                pantsR = 0.18f, pantsG = 0.19f, pantsB = 0.24f,
                shoeR = 0.82f, shoeG = 0.34f, shoeB = 0.28f,
                baseHeightFactor = 175f / 178f,
                accentHex = 0xFFC65D7B,
                isFemale = true,
                hairStyle = HairStyle.CURLS,
                glassesStyle = GlassesStyle.NONE,
                topStyle = TopStyle.FITTED,
                pantsStyle = PantsStyle.LEGGINGS,
                hasRounderBuild = true,
                harnessR = 0.24f, harnessG = 0.28f, harnessB = 0.34f,
                harnessAccentR = 0.90f, harnessAccentG = 0.52f, harnessAccentB = 0.64f
            )
        ),
        // 2. Sunny (w · 169 cm · 62 kg) -> Balance 31, Ausdauer 29, Rest einstellig
        CareerCharacter(
            id = "sunny",
            name = "Sunny",
            archetype = "Technikerin",
            bio = "Helle Haut mit Sommersprossen, starke Beine, große Brille und türkiser Klettergurt.",
            heightCm = 169,
            isFemale = true,
            baseSkills = CharacterSkills(
                ausdauer = 29f, kraft = 8f, gelenkigkeit = 9f, mut = 7f, balance = 31f,
                griffkraft = 7f, konzentration = 8f, gewicht = 62f,
                muskelUnterarm = 7f, muskelOberarm = 6f, muskelOberschenkel = 10f, muskelWaden = 9f, muskelRumpf = 8f,
                fatKg = 6.2f, baseFrameKg = 55.04f
            ),
            appearance = CharacterAppearance(
                skinR = 0.93f, skinG = 0.78f, skinB = 0.67f,
                hairR = 0.86f, hairG = 0.72f, hairB = 0.38f,
                shirtR = 0.86f, shirtG = 0.78f, shirtB = 0.66f,
                pantsR = 0.34f, pantsG = 0.44f, pantsB = 0.36f,
                shoeR = 0.16f, shoeG = 0.68f, shoeB = 0.68f,
                baseHeightFactor = 169f / 178f,
                accentHex = 0xFF28B5B5,
                isFemale = true,
                hairStyle = HairStyle.LONG_WAVE,
                glassesStyle = GlassesStyle.THIN_LARGE,
                topStyle = TopStyle.LOOSE,
                pantsStyle = PantsStyle.SHORTS,
                hasFreckles = true,
                hasStrongerLegs = true,
                harnessR = 0.11f, harnessG = 0.68f, harnessB = 0.70f,
                harnessAccentR = 0.92f, harnessAccentG = 0.96f, harnessAccentB = 0.96f
            )
        ),
        // 3. Johnny (m · 192 cm · 82 kg) -> OA 42, UA 21, Mut 21, Beine/Rumpf & Rest einstellig
        CareerCharacter(
            id = "johnny",
            name = "Johnny",
            archetype = "Power-Kletterer",
            bio = "Sehr groß, ausgeprägte Oberarme, weißes Feinripp-Unterhemd, schwarze Taschenhose & Sonnenbrille.",
            heightCm = 192,
            isFemale = false,
            baseSkills = CharacterSkills(
                ausdauer = 8f, kraft = 17.8f, gelenkigkeit = 7f, mut = 21f, balance = 7f,
                griffkraft = 9f, konzentration = 7f, gewicht = 82f,
                muskelUnterarm = 21f, muskelOberarm = 42f, muskelOberschenkel = 9f, muskelWaden = 8f, muskelRumpf = 9f,
                fatKg = 6.8f, baseFrameKg = 73.5f
            ),
            appearance = CharacterAppearance(
                skinR = 0.66f, skinG = 0.45f, skinB = 0.32f,
                hairR = 0.08f, hairG = 0.07f, hairB = 0.07f,
                shirtR = 0.95f, shirtG = 0.95f, shirtB = 0.94f,
                pantsR = 0.12f, pantsG = 0.13f, pantsB = 0.15f,
                shoeR = 0.78f, shoeG = 0.16f, shoeB = 0.16f,
                baseHeightFactor = 192f / 178f,
                accentHex = 0xFFD64545,
                isFemale = false,
                hairStyle = HairStyle.SHORT_CROP,
                glassesStyle = GlassesStyle.SUNGLASSES,
                topStyle = TopStyle.RIBBED_TANK,
                pantsStyle = PantsStyle.POCKET_BLACK,
                harnessR = 0.92f, harnessG = 0.93f, harnessB = 0.94f,
                harnessAccentR = 0.24f, harnessAccentG = 0.26f, harnessAccentB = 0.30f,
                pocketAccentRed = true
            )
        ),
        // 4. Gary (m · 180 cm · 78 kg) -> Mut 23, Balance 27, UA 19, Rest einstellig
        CareerCharacter(
            id = "gary",
            name = "Gary",
            archetype = "Abenteurer",
            bio = "Breite Schultern, Männer-Dutt, Ziegenbart, weinrotes Shirt & gelbe Hose mit schwarzen Knien.",
            heightCm = 180,
            isFemale = false,
            baseSkills = CharacterSkills(
                ausdauer = 8f, kraft = 10.4f, gelenkigkeit = 7f, mut = 23f, balance = 27f,
                griffkraft = 9f, konzentration = 8f, gewicht = 78f,
                muskelUnterarm = 19f, muskelOberarm = 9f, muskelOberschenkel = 8f, muskelWaden = 8f, muskelRumpf = 8f,
                fatKg = 7.4f, baseFrameKg = 69.6f
            ),
            appearance = CharacterAppearance(
                skinR = 0.88f, skinG = 0.70f, skinB = 0.56f,
                hairR = 0.58f, hairG = 0.44f, hairB = 0.24f,
                shirtR = 0.46f, shirtG = 0.11f, shirtB = 0.18f,
                pantsR = 0.86f, pantsG = 0.72f, pantsB = 0.18f,
                shoeR = 0.14f, shoeG = 0.36f, shoeB = 0.76f,
                baseHeightFactor = 180f / 178f,
                accentHex = 0xFFE6B830,
                isFemale = false,
                hairStyle = HairStyle.MAN_BUN,
                glassesStyle = GlassesStyle.THIN_RECT,
                topStyle = TopStyle.TSHIRT,
                pantsStyle = PantsStyle.KNEE_PATCH,
                hasGoatee = true,
                hasBroadShoulders = true,
                hasPronouncedBrow = true,
                harnessR = 0.14f, harnessG = 0.34f, harnessB = 0.72f,
                harnessAccentR = 0.94f, harnessAccentG = 0.78f, harnessAccentB = 0.18f,
                shoeHeelLoopNeonOrange = true,
                shoeHasWhiteEmblem = true
            )
        )
    )

    fun characterById(id: String): CareerCharacter =
        characters.firstOrNull { it.id == id } ?: characters.first()

    // Legacy compatibility helper kept minimal so existing physics tests remain green
    val levels: List<CareerLevelDef> = emptyList()
    fun levelByNumber(num: Int): CareerLevelDef? = null
    fun levelByRouteId(routeId: String): CareerLevelDef? = null
}
