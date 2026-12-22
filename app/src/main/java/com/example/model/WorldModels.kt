package com.example.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class GraphicsQuality(
    val displayName: String,
    val shortDesc: String,
    val renderScale: Float,
    val cliffCols: Int,
    val cliffRows: Int,
    val shadowSteps: Int,
    val anisotropy: Float,
    val treeDensity: Float,
    val particleMultiplier: Float,
    val hairSegments: Int,
    val enableRimAndSss: Boolean
) {
    LOW(
        displayName = "Niedrig",
        shortDesc = "70% Auflösung · maximale Akkulaufzeit",
        renderScale = 0.72f,
        cliffCols = 112,
        cliffRows = 72,
        shadowSteps = 5,
        anisotropy = 1f,
        treeDensity = 0.35f,
        particleMultiplier = 0.25f,
        hairSegments = 1,
        enableRimAndSss = false
    ),
    MEDIUM(
        displayName = "Mittel",
        shortDesc = "85% Auflösung · ausgewogene Grafik",
        renderScale = 0.85f,
        cliffCols = 168,
        cliffRows = 96,
        shadowSteps = 9,
        anisotropy = 4f,
        treeDensity = 0.65f,
        particleMultiplier = 0.6f,
        hairSegments = 2,
        enableRimAndSss = true
    ),
    HIGH(
        displayName = "Hoch",
        shortDesc = "100% Auflösung · volle Beleuchtung & Physik",
        renderScale = 1.0f,
        cliffCols = 232,
        cliffRows = 128,
        shadowSteps = 13,
        anisotropy = 8f,
        treeDensity = 1.0f,
        particleMultiplier = 1.0f,
        hairSegments = 3,
        enableRimAndSss = true
    ),
    ULTRA(
        displayName = "Sehr hoch",
        shortDesc = "Maximale Detailtiefe · Flaggschiff-Geräte",
        renderScale = 1.0f,
        cliffCols = 296,
        cliffRows = 160,
        shadowSteps = 16,
        anisotropy = 16f,
        treeDensity = 1.25f,
        particleMultiplier = 1.35f,
        hairSegments = 4,
        enableRimAndSss = true
    )
}

enum class Season(val label: String) {
    SPRING("Frühling"),
    SUMMER("Sommer"),
    AUTUMN("Herbst"),
    WINTER("Winter")
}

enum class ClimateZone(val label: String) {
    TEMPERATE("Gemäßigt"),
    SANDSTONE_VALLEY("Sandsteintal"),
    MEDITERRANEAN("Mediterran"),
    TROPICAL_MONSOON("Tropisch"),
    ARDECHE_GORGE("Kalkschlucht"),
    ARID_DESERT("Wüste"),
    BOREAL_CONTINENTAL("Boreal"),
    HIGH_DESERT("Hochwüste"),
    DOLOMITES_ALPINE("Dolomiten"),
    HIGHLAND_GRANITE("Hochland"),
    BOREAL_ALPINE("Alpin-Boreal"),
    HIGH_ALPINE("Hochalpin")
}

enum class RockFormationType {
    SANDSTONE_SLAB,
    TOWER_CHIMNEY,
    COASTAL_KARST,
    LATERITE_GROTTO,
    PONT_D_ARC_ARCH,
    CANYON_GULLY,
    BASALT_CRACK,
    MOAB_SPLITTER,
    DOLOMITES_SPIRES,
    GRANITE_FLAKES,
    ALPINE_PILLAR,
    ALPINE_ROOF
}

enum class AmbienceType {
    FOREST_WIND,
    VALLEY_WIND,
    COASTAL_WAVES,
    MONSOON_COAST,
    RIVER_GORGE,
    DESERT_WIND,
    ALPINE_WIND,
    WATERFALL_ALPINE
}

enum class RouteStyleTag(val label: String) {
    STRAIGHT("Gerade"),
    CURVED("Geschwungen"),
    DIAGONAL("Querung"),
    CRACK("Riss"),
    CHIMNEY("Kamin"),
    GULLY("Schlucht")
}

enum class LoweringMood(val label: String, val subtitle: String) {
    EXHAUSTED_LIMP("Völlig ausgepowert", "Deine Unterarme brennen — du hängst erschöpft im Seil."),
    CELEBRATING("Starke Leistung!", "Erstbegehung oder große Herausforderung gemeistert!"),
    CALM_ROUTINE("Souverän geklettert", "Ruhig und kontrolliert zurück zum Wandfuß.")
}

enum class RouteFitCategory(val label: String) {
    COMFORT("Komfort"),
    OPTIMAL("Optimal"),
    CHALLENGING("Anspruchsvoll")
}

enum class ClosureType(val label: String) {
    BIRD_NESTING("Nistzeit"),
    FIRE_RISK("Waldbrand"),
    ICE_HAZARD("Eisglätte")
}

data class RouteClosureInfo(
    val type: ClosureType,
    val title: String,
    val detail: String,
    val reopensMonth: Int,
    val isHardBlock: Boolean
)

data class MonthlyClimate(
    val avgHighC: Int,
    val avgLowC: Int,
    val precipMm: Int,
    val condition: String
)

enum class FallOutcomeType(
    val title: String,
    val isGroundFall: Boolean,
    val isWaterFall: Boolean
) {
    NONE("", false, false),
    ROPE_CATCH("Ins Seil gestürzt", false, false),
    WATER_SPLASH("Ins Wasser gestürzt", false, true),
    GROUND_FALL_LIGHT("Bodensturz", true, false),
    GROUND_FALL_HARD("Harter Bodensturz", true, false),
    GROUND_FALL_SEVERE("Schwerer Bodensturz", true, false)
}

data class SkillPenalty(
    val label: String,
    val delta: Float
)

data class FallOutcomeInfo(
    val type: FallOutcomeType = FallOutcomeType.NONE,
    val fallHeightMeters: Float = 0f,
    val subtitle: String = "",
    val penalties: List<SkillPenalty> = emptyList()
)

data class RgbaColor(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {
    fun lerp(other: RgbaColor, t: Float): RgbaColor {
        val k = t.coerceIn(0f, 1f)
        return RgbaColor(
            r + (other.r - r) * k,
            g + (other.g - g) * k,
            b + (other.b - b) * k,
            a + (other.a - a) * k
        )
    }
}

data class SeasonalEnvironmentProfile(
    val cragId: String,
    val month: Int,
    val season: Season,
    val climateZone: ClimateZone,
    val weatherLabel: String,
    val avgHighC: Int,
    val avgLowC: Int,
    val precipMm: Int,
    val skyTop: RgbaColor,
    val skyHorizon: RgbaColor,
    val sunColor: RgbaColor,
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val ambientLow: RgbaColor,
    val ambientHigh: RgbaColor,
    val fogColor: RgbaColor,
    val fogDensity: Float,
    val foliageColor: RgbaColor,
    val groundTint: RgbaColor,
    val waterTint: RgbaColor,
    val rockTempR: Float,
    val rockTempG: Float,
    val rockTempB: Float,
    val snowCover: Float,
    val wetnessBoost: Float,
    val frictionMultiplier: Float,
    val rainIntensity: Float,
    val snowIntensity: Float,
    val leafIntensity: Float,
    val dustIntensity: Float,
    val ambienceType: AmbienceType,
    val isCoastal: Boolean,
    val isRiver: Boolean,
    val hasWaterfall: Boolean,
    val hasLake: Boolean,
    val hasArch: Boolean,
    val hasCave: Boolean,
    val hasGravelBeach: Boolean,
    val hasKayaks: Boolean,
    val wildlifeKind: String, // "", "ibex", "bears"
    val treeKind: String, // "broadleaf", "pine", "palm", "cactus", "birch", "holm_oak", "larch"
    val isIceRisk: Boolean,
    val isMonsoonWet: Boolean,
    val isFireRisk: Boolean,
    val conditionAlert: String? // compact menu warning e.g. "Vereist · sehr glatt", "Monsun · nass"
) {
    val monthShort: String get() = monthNameShort(month)
    val badgeText: String get() = "$monthShort · ${season.label}"
    val currentWeatherShort: String get() = "$monthShort · $avgHighC °C · $weatherLabel"
    val hasWaterFloor: Boolean get() = isCoastal || isRiver
}

fun monthNameShort(month: Int): String = when (((month - 1) % 12 + 12) % 12 + 1) {
    1 -> "Jan"
    2 -> "Feb"
    3 -> "Mär"
    4 -> "Apr"
    5 -> "Mai"
    6 -> "Jun"
    7 -> "Jul"
    8 -> "Aug"
    9 -> "Sep"
    10 -> "Okt"
    11 -> "Nov"
    else -> "Dez"
}

fun monthNameFull(month: Int): String = when (((month - 1) % 12 + 12) % 12 + 1) {
    1 -> "Januar"
    2 -> "Februar"
    3 -> "März"
    4 -> "April"
    5 -> "Mai"
    6 -> "Juni"
    7 -> "Juli"
    8 -> "August"
    9 -> "September"
    10 -> "Oktober"
    11 -> "November"
    else -> "Dezember"
}

object CragClimateResolver {

    /**
     * Real-world 12-month climate averages (avg high °C, avg low °C, precip mm, short German weather label).
     * Sources: DWD/Dahn, Dresden, Marseille/Calanques, WMO Goa, Vallon-Pont-d'Arc, Sedona AZ,
     * Sochi/Caucasus, Moab UT, Cortina/Dolomites, Black Hills SD, Squamish BC, Estes Park CO.
     */
    private val climateTables: Map<String, List<MonthlyClimate>> = mapOf(
        "pfalz" to listOf(
            MonthlyClimate(3, -1, 45, "Frost & Raureif"),
            MonthlyClimate(5, -1, 40, "Kühl & feucht"),
            MonthlyClimate(10, 2, 45, "Milde Sonne"),
            MonthlyClimate(15, 5, 50, "Frühlingsluft"),
            MonthlyClimate(19, 9, 70, "Angenehm klar"),
            MonthlyClimate(22, 12, 75, "Warm & sonnig"),
            MonthlyClimate(24, 14, 70, "Sommerlich"),
            MonthlyClimate(24, 13, 65, "Sonnig"),
            MonthlyClimate(19, 10, 55, "Altweibersommer"),
            MonthlyClimate(14, 6, 60, "Goldener Herbst"),
            MonthlyClimate(8, 2, 55, "Nebel & Laub"),
            MonthlyClimate(4, -1, 60, "Kalt & frostig")
        ),
        "elbsandstein" to listOf(
            MonthlyClimate(2, -2, 54, "Eis & Schnee"),
            MonthlyClimate(4, -1, 33, "Frostig"),
            MonthlyClimate(8, 1, 29, "Klare Talluft"),
            MonthlyClimate(13, 5, 32, "Mild & trocken"),
            MonthlyClimate(18, 9, 54, "Frühlingsklar"),
            MonthlyClimate(22, 12, 77, "Warm"),
            MonthlyClimate(25, 15, 70, "Sonnig"),
            MonthlyClimate(24, 14, 68, "Warmer Wind"),
            MonthlyClimate(19, 11, 46, "Klare Sicht"),
            MonthlyClimate(14, 7, 49, "Herbstnebel"),
            MonthlyClimate(8, 3, 34, "Klamm & kühl"),
            MonthlyClimate(4, 1, 39, "Kalt & glatt")
        ),
        "mittelmeer" to listOf(
            MonthlyClimate(12, 4, 48, "Kühler Seewind"),
            MonthlyClimate(13, 4, 30, "Frische Brise"),
            MonthlyClimate(16, 6, 28, "Frühlingssonne"),
            MonthlyClimate(19, 9, 52, "Meeresbrise"),
            MonthlyClimate(23, 13, 40, "Ideal sonnig"),
            MonthlyClimate(28, 17, 27, "Warm & klar"),
            MonthlyClimate(31, 19, 11, "Heiß & trocken"),
            MonthlyClimate(31, 19, 26, "Glühend heiß"),
            MonthlyClimate(26, 15, 80, "Warmes Licht"),
            MonthlyClimate(21, 12, 72, "Mild & windig"),
            MonthlyClimate(16, 7, 78, "Küstenregen"),
            MonthlyClimate(13, 4, 43, "Klar & kühl")
        ),
        "goa" to listOf(
            MonthlyClimate(32, 20, 0, "Tropisch trocken"),
            MonthlyClimate(32, 21, 0, "Sonnig & warm"),
            MonthlyClimate(32, 23, 1, "Heiß & klar"),
            MonthlyClimate(33, 26, 12, "Sehr warm"),
            MonthlyClimate(33, 26, 113, "Schwül"),
            MonthlyClimate(30, 25, 868, "Monsunregen"),
            MonthlyClimate(29, 24, 995, "Starker Monsun"),
            MonthlyClimate(29, 24, 519, "Monsunschauer"),
            MonthlyClimate(30, 24, 252, "Feucht-warm"),
            MonthlyClimate(32, 24, 125, "Aufklarend"),
            MonthlyClimate(33, 22, 31, "Warm & sonnig"),
            MonthlyClimate(32, 21, 17, "Perfekt sonnig")
        ),
        "ardeche" to listOf(
            MonthlyClimate(9, 2, 70, "Kühl & klar"),
            MonthlyClimate(11, 3, 60, "Frische Luft"),
            MonthlyClimate(15, 5, 60, "Mildes Tal"),
            MonthlyClimate(18, 8, 70, "Frühlingslicht"),
            MonthlyClimate(23, 12, 80, "Warm & grün"),
            MonthlyClimate(28, 15, 60, "Sonnig"),
            MonthlyClimate(31, 18, 40, "Heiß im Canyon"),
            MonthlyClimate(31, 18, 50, "Sommerglanz"),
            MonthlyClimate(25, 14, 90, "Mild & golden"),
            MonthlyClimate(20, 10, 110, "Herbstregen"),
            MonthlyClimate(14, 6, 115, "Feucht & ruhig"),
            MonthlyClimate(10, 3, 80, "Still & kühl")
        ),
        "arizona" to listOf(
            MonthlyClimate(13, -1, 53, "Klar & kühl"),
            MonthlyClimate(16, 1, 55, "Milde Wüste"),
            MonthlyClimate(18, 3, 63, "Frühlingswind"),
            MonthlyClimate(23, 6, 29, "Wüstenblüte"),
            MonthlyClimate(28, 9, 18, "Trocken & warm"),
            MonthlyClimate(34, 14, 9, "Sehr heiß"),
            MonthlyClimate(36, 18, 42, "Glühend heiß"),
            MonthlyClimate(34, 17, 48, "Heiß & Gewitter"),
            MonthlyClimate(31, 14, 49, "Warm & klar"),
            MonthlyClimate(25, 9, 42, "Canyon-Sonne"),
            MonthlyClimate(18, 2, 35, "Optimal klar"),
            MonthlyClimate(14, -1, 38, "Kühle Nächte")
        ),
        "russland" to listOf(
            MonthlyClimate(10, 3, 180, "Feucht & kalt"),
            MonthlyClimate(10, 3, 132, "Schneegraupel"),
            MonthlyClimate(12, 5, 122, "Bergwind"),
            MonthlyClimate(16, 9, 109, "Tauwetter"),
            MonthlyClimate(21, 13, 89, "Frühlingsfrisch"),
            MonthlyClimate(25, 17, 102, "Warm"),
            MonthlyClimate(28, 20, 109, "Klar & warm"),
            MonthlyClimate(29, 21, 114, "Sommerlich"),
            MonthlyClimate(25, 16, 127, "Herbstsonne"),
            MonthlyClimate(20, 12, 135, "Buntes Laub"),
            MonthlyClimate(15, 7, 175, "Kühler Regen"),
            MonthlyClimate(12, 4, 185, "Nass & kalt")
        ),
        "utah" to listOf(
            MonthlyClimate(6, -7, 23, "Dauerfrost"),
            MonthlyClimate(11, -3, 20, "Kalt & klar"),
            MonthlyClimate(18, 1, 23, "Trocken & klar"),
            MonthlyClimate(23, 5, 20, "Perfekte Sonne"),
            MonthlyClimate(28, 10, 18, "Warm & trocken"),
            MonthlyClimate(34, 15, 10, "Wüstenhitze"),
            MonthlyClimate(38, 19, 18, "Extrem heiß"),
            MonthlyClimate(36, 18, 23, "Heiß & Staub"),
            MonthlyClimate(31, 12, 25, "Warm & klar"),
            MonthlyClimate(23, 4, 25, "Beste Saison"),
            MonthlyClimate(13, -2, 20, "Kühl & sonnig"),
            MonthlyClimate(6, -7, 23, "Frost & Reif")
        ),
        "dolomiten" to listOf(
            MonthlyClimate(1, -9, 63, "Tiefwinter"),
            MonthlyClimate(3, -8, 50, "Eis & Schnee"),
            MonthlyClimate(7, -4, 60, "Altschnee"),
            MonthlyClimate(11, 0, 70, "Firn & Sonne"),
            MonthlyClimate(15, 4, 95, "Frische Alpenluft"),
            MonthlyClimate(20, 8, 120, "Klare Zinnen"),
            MonthlyClimate(24, 11, 140, "Bergsommer"),
            MonthlyClimate(23, 11, 145, "Sonnig & frisch"),
            MonthlyClimate(18, 7, 100, "Goldene Lärchen"),
            MonthlyClimate(12, 3, 90, "Klar & kühl"),
            MonthlyClimate(5, -2, 115, "Erster Schnee"),
            MonthlyClimate(1, -7, 80, "Tiefwinter")
        ),
        "rushmore" to listOf(
            MonthlyClimate(3, -8, 13, "Trockenfrost"),
            MonthlyClimate(2, -8, 20, "Schnee & Eis"),
            MonthlyClimate(7, -4, 36, "Kalt & windig"),
            MonthlyClimate(10, 0, 66, "Wechselhaft"),
            MonthlyClimate(16, 6, 122, "Frühlingsregen"),
            MonthlyClimate(22, 11, 91, "Warm & klar"),
            MonthlyClimate(26, 16, 91, "Bergsommer"),
            MonthlyClimate(26, 14, 58, "Trocken & warm"),
            MonthlyClimate(21, 10, 46, "Klare Herbstluft"),
            MonthlyClimate(13, 3, 46, "Kühl & sonnig"),
            MonthlyClimate(7, -3, 23, "Frostig"),
            MonthlyClimate(3, -8, 13, "Eis & Schnee")
        ),
        "kanada" to listOf(
            MonthlyClimate(4, -1, 356, "Eisregen & Nebel"),
            MonthlyClimate(8, 0, 208, "Sehr nass"),
            MonthlyClimate(11, 1, 257, "Regenschauer"),
            MonthlyClimate(14, 4, 147, "Feucht & grün"),
            MonthlyClimate(19, 7, 84, "Aufklarend"),
            MonthlyClimate(21, 11, 66, "Frisch & sonnig"),
            MonthlyClimate(24, 12, 46, "Beste Saison"),
            MonthlyClimate(24, 12, 58, "Trocken & klar"),
            MonthlyClimate(21, 9, 119, "Herbstnebel"),
            MonthlyClimate(14, 6, 274, "Starkregen"),
            MonthlyClimate(8, 2, 401, "Dauerregen"),
            MonthlyClimate(4, -1, 338, "Nass & vereist")
        ),
        "rockies" to listOf(
            MonthlyClimate(3, -9, 10, "Hochalpines Eis"),
            MonthlyClimate(5, -8, 13, "Frost & Wind"),
            MonthlyClimate(7, -6, 23, "Wintersturm"),
            MonthlyClimate(12, -3, 33, "Schmelzwasser"),
            MonthlyClimate(17, 2, 51, "Kühle Gipfelluft"),
            MonthlyClimate(23, 5, 46, "Alpensonne"),
            MonthlyClimate(26, 8, 56, "Klare Höhe"),
            MonthlyClimate(25, 7, 48, "Beste Saison"),
            MonthlyClimate(21, 3, 30, "Erster Firn"),
            MonthlyClimate(16, -1, 20, "Nachtfrost"),
            MonthlyClimate(8, -5, 15, "Wintereinbruch"),
            MonthlyClimate(4, -8, 13, "Hochalpines Eis")
        )
    )

    fun cragIdFromRouteId(routeId: String): String = when {
        routeId.startsWith("pf_") -> "pfalz"
        routeId.startsWith("es_") -> "elbsandstein"
        routeId.startsWith("mm_") -> "mittelmeer"
        routeId.startsWith("go_") -> "goa"
        routeId.startsWith("ad_") -> "ardeche"
        routeId.startsWith("az_") -> "arizona"
        routeId.startsWith("ru_") -> "russland"
        routeId.startsWith("ut_") -> "utah"
        routeId.startsWith("dl_") -> "dolomiten"
        routeId.startsWith("mr_") -> "rushmore"
        routeId.startsWith("ka_") -> "kanada"
        routeId.startsWith("rm_") -> "rockies"
        else -> "pfalz"
    }

    fun climateForCrag(cragId: String): ClimateZone = when (cragId) {
        "pfalz" -> ClimateZone.TEMPERATE
        "elbsandstein" -> ClimateZone.SANDSTONE_VALLEY
        "mittelmeer" -> ClimateZone.MEDITERRANEAN
        "goa" -> ClimateZone.TROPICAL_MONSOON
        "ardeche" -> ClimateZone.ARDECHE_GORGE
        "arizona" -> ClimateZone.ARID_DESERT
        "russland" -> ClimateZone.BOREAL_CONTINENTAL
        "utah" -> ClimateZone.HIGH_DESERT
        "dolomiten" -> ClimateZone.DOLOMITES_ALPINE
        "rushmore" -> ClimateZone.HIGHLAND_GRANITE
        "kanada" -> ClimateZone.BOREAL_ALPINE
        "rockies" -> ClimateZone.HIGH_ALPINE
        else -> ClimateZone.TEMPERATE
    }

    fun formationForCrag(cragId: String): RockFormationType = when (cragId) {
        "pfalz" -> RockFormationType.SANDSTONE_SLAB
        "elbsandstein" -> RockFormationType.TOWER_CHIMNEY
        "mittelmeer" -> RockFormationType.COASTAL_KARST
        "goa" -> RockFormationType.LATERITE_GROTTO
        "ardeche" -> RockFormationType.PONT_D_ARC_ARCH
        "arizona" -> RockFormationType.CANYON_GULLY
        "russland" -> RockFormationType.BASALT_CRACK
        "utah" -> RockFormationType.MOAB_SPLITTER
        "dolomiten" -> RockFormationType.DOLOMITES_SPIRES
        "rushmore" -> RockFormationType.GRANITE_FLAKES
        "kanada" -> RockFormationType.ALPINE_PILLAR
        "rockies" -> RockFormationType.ALPINE_ROOF
        else -> RockFormationType.SANDSTONE_SLAB
    }

    fun seasonForMonth(month: Int): Season = when (((month - 1) % 12 + 12) % 12 + 1) {
        3, 4, 5 -> Season.SPRING
        6, 7, 8 -> Season.SUMMER
        9, 10, 11 -> Season.AUTUMN
        else -> Season.WINTER
    }

    fun highlightForCrag(cragId: String): String = when (cragId) {
        "pfalz" -> "Buntsandstein · Mischwald"
        "elbsandstein" -> "Türme · Kamine · Nebel"
        "mittelmeer" -> "Kalkkliff · Türkismeer"
        "goa" -> "Laterit · Palmen · Wasserfall"
        "ardeche" -> "Pont d'Arc · Felsbogen · Fluss"
        "arizona" -> "Red Canyon · Säulen"
        "russland" -> "Basalt · Taiga · Bären"
        "utah" -> "Risswände · Naturbogen"
        "dolomiten" -> "Zinnen · Steinböcke"
        "rushmore" -> "Granitnadeln · Black Hills"
        "kanada" -> "Fjord · Wasserfall · Granit"
        "rockies" -> "Hochwand · Überhänge"
        else -> "Naturfels"
    }

    fun climateForMonth(cragId: String, monthRaw: Int): MonthlyClimate {
        val m = ((monthRaw - 1) % 12 + 12) % 12
        return climateTables[cragId]?.getOrNull(m) ?: MonthlyClimate(16, 7, 50, "Mild & klar")
    }

    /**
     * Real-world seasonal wildlife nesting closures & extreme-weather warnings per route index (0..9).
     * Hard-blocked routes cannot be started during breeding season (respects real conservation zones).
     */
    fun closureForRoute(cragId: String, routeIndex: Int, monthRaw: Int): RouteClosureInfo? {
        val month = ((monthRaw - 1) % 12 + 12) % 12 + 1
        return when (cragId) {
            "pfalz" -> if (month in 2..7 && routeIndex in 7..9) {
                RouteClosureInfo(ClosureType.BIRD_NESTING, "Wanderfalke-Nistzeit", "Sektor zum Vogelschutz gesperrt.", 8, true)
            } else null
            "elbsandstein" -> if (month in 2..8 && routeIndex in listOf(1, 5, 9)) {
                RouteClosureInfo(ClosureType.BIRD_NESTING, "Uhu & Wanderfalke", "Gipfel in der Brutzeit gesperrt.", 9, true)
            } else null
            "mittelmeer" -> when {
                month in 3..6 && routeIndex in 7..9 -> RouteClosureInfo(ClosureType.BIRD_NESTING, "Felsenbrüter-Schutz", "Ruhezone während der Brutzeit.", 7, true)
                month in 7..8 && routeIndex in 4..6 -> RouteClosureInfo(ClosureType.FIRE_RISK, "Waldbrand-Risiko", "Zustieg wegen extremer Trockenheit gesperrt.", 9, true)
                else -> null
            }
            "ardeche" -> when {
                month in 2..6 && routeIndex in listOf(2, 5, 8, 9) -> RouteClosureInfo(ClosureType.BIRD_NESTING, "Zone de Quiétude", "Wanderfalke & Habichtsadler brüten hier.", 7, true)
                else -> null
            }
            "utah" -> if (month in 3..8 && routeIndex in listOf(4, 7, 9)) {
                RouteClosureInfo(ClosureType.BIRD_NESTING, "Greifvogel-Schutz", "BLM-Sperre für brütende Falken & Adler.", 9, true)
            } else null
            "dolomiten" -> when {
                month in 2..7 && routeIndex in listOf(6, 8) -> RouteClosureInfo(ClosureType.BIRD_NESTING, "Steinadler-Horst", "Felsband bis Ende Juli gesperrt.", 8, true)
                else -> null
            }
            "rushmore" -> if (month in 2..7 && routeIndex in listOf(5, 9)) {
                RouteClosureInfo(ClosureType.BIRD_NESTING, "Präriefalke-Schutz", "Nistplatz in den Granitnadeln.", 8, true)
            } else null
            "kanada" -> if (month in 3..7 && routeIndex in listOf(3, 7, 9)) {
                RouteClosureInfo(ClosureType.BIRD_NESTING, "Wanderfalke-Brut", "BC Parks Ruhezone am Granitpfeiler.", 8, true)
            } else null
            "rockies" -> if (month in 2..7 && routeIndex in listOf(2, 6, 8)) {
                RouteClosureInfo(ClosureType.BIRD_NESTING, "Adler- & Falkenschutz", "Bundesweite Brutzeit-Sperrung.", 8, true)
            } else null
            else -> null
        }
    }

    fun closedRouteCount(cragId: String, monthRaw: Int): Int =
        (0..9).count { closureForRoute(cragId, it, monthRaw)?.isHardBlock == true }

    fun resolve(cragId: String, monthRaw: Int): SeasonalEnvironmentProfile {
        val month = ((monthRaw - 1) % 12 + 12) % 12 + 1
        val season = seasonForMonth(month)
        val zone = climateForCrag(cragId)
        val mc = climateForMonth(cragId, month)
        val phase = ((month - 1) / 12f) * 2f * PI.toFloat()
        val warmth = (0.5f - 0.5f * cos(phase - 0.55f)).coerceIn(0f, 1f)
        val sunElev = (0.36f + 0.36f * warmth)
        val sunAz = -0.58f + 0.24f * sin(phase)

        val isCoastal = cragId == "mittelmeer" || cragId == "goa"
        val isRiver = cragId == "ardeche"
        val hasWaterfall = cragId == "kanada" || cragId == "goa"
        val hasLake = cragId == "kanada" || cragId == "rockies" || cragId == "rushmore" || cragId == "russland"
        val hasArch = cragId == "ardeche" || cragId == "utah"
        val hasCave = cragId == "ardeche" || cragId == "goa" || cragId == "mittelmeer"
        val hasGravelBeach = cragId == "ardeche"
        val hasKayaks = cragId == "ardeche" && month in 5..9
        val wildlifeKind = when (cragId) {
            "dolomiten" -> "ibex"
            "russland" -> "bears"
            else -> ""
        }

        val treeKind = when (cragId) {
            "pfalz" -> "broadleaf"
            "elbsandstein", "kanada", "rockies", "rushmore", "mittelmeer" -> "pine"
            "dolomiten" -> "larch"
            "ardeche" -> "holm_oak"
            "russland" -> "birch"
            "goa" -> "palm"
            "arizona", "utah" -> "cactus"
            else -> "broadleaf"
        }
        val ambience = when (cragId) {
            "mittelmeer" -> AmbienceType.COASTAL_WAVES
            "ardeche" -> AmbienceType.RIVER_GORGE
            "goa" -> if (month in 6..9) AmbienceType.MONSOON_COAST else AmbienceType.COASTAL_WAVES
            "arizona", "utah" -> AmbienceType.DESERT_WIND
            "kanada" -> AmbienceType.WATERFALL_ALPINE
            "rockies", "russland", "rushmore", "dolomiten" -> AmbienceType.ALPINE_WIND
            "elbsandstein" -> AmbienceType.VALLEY_WIND
            else -> AmbienceType.FOREST_WIND
        }

        val isMonsoonWet = cragId == "goa" && month in 6..9
        val isIceRisk = (mc.avgLowC <= 0 && mc.precipMm >= 18 && cragId in setOf("elbsandstein", "dolomiten", "rockies", "kanada", "rushmore", "pfalz", "russland")) ||
            (cragId == "dolomiten" && month in listOf(11, 12, 1, 2, 3, 4)) ||
            (cragId == "rockies" && month in listOf(10, 11, 12, 1, 2, 3, 4)) ||
            (cragId == "russland" && month in listOf(11, 12, 1, 2, 3))
        val isFireRisk = cragId == "mittelmeer" && month in 7..8

        var skyTop = when (season) {
            Season.SPRING -> RgbaColor(0.24f, 0.50f, 0.78f)
            Season.SUMMER -> RgbaColor(0.16f, 0.44f, 0.79f)
            Season.AUTUMN -> RgbaColor(0.28f, 0.44f, 0.66f)
            Season.WINTER -> RgbaColor(0.32f, 0.43f, 0.58f)
        }
        var skyHor = when (season) {
            Season.SPRING -> RgbaColor(0.76f, 0.85f, 0.90f)
            Season.SUMMER -> RgbaColor(0.72f, 0.82f, 0.90f)
            Season.AUTUMN -> RgbaColor(0.86f, 0.68f, 0.50f)
            Season.WINTER -> RgbaColor(0.72f, 0.78f, 0.86f)
        }
        var sunCol = when (season) {
            Season.SPRING -> RgbaColor(1.48f, 1.38f, 1.22f)
            Season.SUMMER -> RgbaColor(1.62f, 1.48f, 1.24f)
            Season.AUTUMN -> RgbaColor(1.56f, 1.20f, 0.84f)
            Season.WINTER -> RgbaColor(1.26f, 1.30f, 1.42f)
        }
        val ambLow = when (season) {
            Season.WINTER -> RgbaColor(0.28f, 0.33f, 0.44f)
            Season.AUTUMN -> RgbaColor(0.30f, 0.28f, 0.35f)
            else -> RgbaColor(0.26f, 0.31f, 0.40f)
        }
        val ambHigh = when (season) {
            Season.WINTER -> RgbaColor(0.52f, 0.62f, 0.80f)
            Season.AUTUMN -> RgbaColor(0.52f, 0.54f, 0.68f)
            else -> RgbaColor(0.48f, 0.60f, 0.80f)
        }
        var foliage = when (season) {
            Season.SPRING -> RgbaColor(0.32f, 0.60f, 0.24f)
            Season.SUMMER -> RgbaColor(0.20f, 0.46f, 0.19f)
            Season.AUTUMN -> RgbaColor(0.78f, 0.44f, 0.14f)
            Season.WINTER -> RgbaColor(0.28f, 0.36f, 0.33f)
        }
        var ground = when (season) {
            Season.SPRING -> RgbaColor(0.38f, 0.48f, 0.26f)
            Season.SUMMER -> RgbaColor(0.36f, 0.42f, 0.24f)
            Season.AUTUMN -> RgbaColor(0.48f, 0.36f, 0.22f)
            Season.WINTER -> RgbaColor(0.72f, 0.76f, 0.80f)
        }
        var water = RgbaColor(0.10f, 0.46f, 0.58f)
        var snow = 0f
        var wet = (mc.precipMm / 350f).coerceIn(0.03f, 0.45f)
        var rain = if (mc.precipMm >= 160 && mc.avgLowC > 2) 0.55f else 0f
        var snowFx = 0f
        var leafFx = 0f
        var dustFx = 0f
        var fogDens = 0.008f

        when (zone) {
            ClimateZone.TEMPERATE, ClimateZone.SANDSTONE_VALLEY -> {
                if (season == Season.AUTUMN) { leafFx = 0.75f; fogDens = 0.012f }
                else if (season == Season.WINTER) {
                    snow = if (month == 1 || month == 2) 0.55f else 0.34f
                    snowFx = if (month == 1 || month == 2) 0.70f else 0.35f
                    fogDens = 0.015f
                    wet = 0.22f
                } else if (zone == ClimateZone.SANDSTONE_VALLEY) fogDens = 0.012f
            }
            ClimateZone.MEDITERRANEAN -> {
                skyTop = if (season == Season.WINTER) RgbaColor(0.22f, 0.44f, 0.70f) else RgbaColor(0.10f, 0.42f, 0.80f)
                skyHor = RgbaColor(0.74f, 0.85f, 0.92f)
                foliage = RgbaColor(0.24f, 0.42f, 0.23f)
                ground = RgbaColor(0.60f, 0.54f, 0.42f)
                water = RgbaColor(0.05f, 0.58f, 0.68f)
            }
            ClimateZone.ARDECHE_GORGE -> {
                skyTop = when (season) {
                    Season.SUMMER -> RgbaColor(0.14f, 0.46f, 0.82f)
                    Season.AUTUMN -> RgbaColor(0.22f, 0.46f, 0.74f)
                    Season.WINTER -> RgbaColor(0.30f, 0.46f, 0.66f)
                    Season.SPRING -> RgbaColor(0.18f, 0.50f, 0.82f)
                }
                skyHor = RgbaColor(0.78f, 0.87f, 0.92f)
                foliage = when (season) {
                    Season.AUTUMN -> RgbaColor(0.68f, 0.52f, 0.20f)
                    Season.WINTER -> RgbaColor(0.32f, 0.40f, 0.28f)
                    else -> RgbaColor(0.24f, 0.48f, 0.22f)
                }
                ground = RgbaColor(0.72f, 0.68f, 0.60f) // pale Ardèche limestone pebbles
                water = RgbaColor(0.12f, 0.40f, 0.30f) // signature emerald-olive Ardèche river!
                if (season == Season.AUTUMN) leafFx = 0.45f
                fogDens = if (season == Season.WINTER) 0.013f else 0.007f
            }
            ClimateZone.TROPICAL_MONSOON -> {
                skyTop = if (isMonsoonWet) RgbaColor(0.24f, 0.32f, 0.38f) else RgbaColor(0.12f, 0.48f, 0.80f)
                skyHor = if (isMonsoonWet) RgbaColor(0.54f, 0.62f, 0.65f) else RgbaColor(0.84f, 0.78f, 0.66f)
                sunCol = if (isMonsoonWet) RgbaColor(1.02f, 1.04f, 1.00f) else RgbaColor(1.66f, 1.44f, 1.12f)
                foliage = if (isMonsoonWet) RgbaColor(0.14f, 0.50f, 0.18f) else RgbaColor(0.20f, 0.48f, 0.20f)
                ground = RgbaColor(0.48f, 0.28f, 0.16f)
                water = RgbaColor(0.06f, 0.50f, 0.56f)
                rain = if (isMonsoonWet) 0.88f else 0f
                wet = if (isMonsoonWet) 0.72f else 0.10f
                fogDens = if (isMonsoonWet) 0.018f else 0.009f
            }
            ClimateZone.ARID_DESERT, ClimateZone.HIGH_DESERT -> {
                skyTop = RgbaColor(0.16f, 0.40f, 0.76f)
                skyHor = if (season == Season.AUTUMN) RgbaColor(0.92f, 0.66f, 0.46f) else RgbaColor(0.88f, 0.78f, 0.64f)
                foliage = RgbaColor(0.36f, 0.44f, 0.24f)
                ground = RgbaColor(0.68f, 0.40f, 0.24f)
                dustFx = if (season == Season.SUMMER || season == Season.AUTUMN) 0.52f else 0.22f
                snow = if (zone == ClimateZone.HIGH_DESERT && season == Season.WINTER) 0.24f else 0f
            }
            ClimateZone.DOLOMITES_ALPINE -> {
                skyTop = RgbaColor(0.12f, 0.38f, 0.78f)
                skyHor = RgbaColor(0.78f, 0.86f, 0.94f)
                foliage = when (season) {
                    Season.AUTUMN -> RgbaColor(0.86f, 0.58f, 0.14f) // golden alpine larches!
                    Season.WINTER -> RgbaColor(0.24f, 0.34f, 0.28f)
                    else -> RgbaColor(0.24f, 0.44f, 0.24f)
                }
                ground = if (season == Season.WINTER) RgbaColor(0.84f, 0.88f, 0.93f) else RgbaColor(0.66f, 0.64f, 0.58f)
                snow = when (season) {
                    Season.WINTER -> 0.88f
                    Season.SPRING -> 0.36f
                    Season.AUTUMN -> 0.22f
                    Season.SUMMER -> 0.04f
                }
                snowFx = if (season == Season.WINTER) 0.75f else 0f
                leafFx = if (season == Season.AUTUMN) 0.35f else 0f
            }
            ClimateZone.BOREAL_CONTINENTAL, ClimateZone.BOREAL_ALPINE, ClimateZone.HIGHLAND_GRANITE -> {
                if (season == Season.AUTUMN) { foliage = RgbaColor(0.82f, 0.54f, 0.14f); leafFx = 0.65f }
                else if (season == Season.WINTER) {
                    snow = if (zone == ClimateZone.HIGHLAND_GRANITE) 0.55f else 0.78f
                    snowFx = 0.82f
                    fogDens = 0.015f
                    ground = RgbaColor(0.80f, 0.84f, 0.90f)
                }
                water = RgbaColor(0.08f, 0.44f, 0.54f)
            }
            ClimateZone.HIGH_ALPINE -> {
                skyTop = RgbaColor(0.10f, 0.34f, 0.74f)
                skyHor = RgbaColor(0.76f, 0.84f, 0.92f)
                snow = when (season) {
                    Season.WINTER -> 0.92f
                    Season.SPRING -> 0.48f
                    Season.AUTUMN -> 0.40f
                    Season.SUMMER -> 0.12f
                }
                snowFx = if (season == Season.WINTER) 0.88f else if (season == Season.AUTUMN) 0.28f else 0f
                if (season == Season.WINTER) ground = RgbaColor(0.84f, 0.88f, 0.94f)
            }
        }

        val frictionMult = when {
            isIceRisk -> 0.68f
            isMonsoonWet -> 0.74f
            wet > 0.35f -> 0.86f
            else -> 1.0f
        }
        val closedCount = closedRouteCount(cragId, month)
        val alert = when {
            isIceRisk -> "Vereist · sehr glatt"
            isMonsoonWet -> "Monsun · sehr nass"
            isFireRisk -> "Hitze · Waldbrand-Schutz"
            closedCount > 0 -> "Nistzeit · $closedCount gesperrt"
            else -> null
        }

        val rockTemp = when (season) {
            Season.AUTUMN -> Triple(1.04f, 0.98f, 0.92f)
            Season.WINTER -> Triple(0.95f, 0.98f, 1.04f)
            Season.SUMMER -> Triple(1.02f, 1.00f, 0.97f)
            Season.SPRING -> Triple(1.00f, 1.00f, 1.00f)
        }

        return SeasonalEnvironmentProfile(
            cragId = cragId,
            month = month,
            season = season,
            climateZone = zone,
            weatherLabel = mc.condition,
            avgHighC = mc.avgHighC,
            avgLowC = mc.avgLowC,
            precipMm = mc.precipMm,
            skyTop = skyTop,
            skyHorizon = skyHor,
            sunColor = sunCol,
            sunDirX = sunAz,
            sunDirY = sunElev,
            sunDirZ = 0.68f,
            ambientLow = ambLow,
            ambientHigh = ambHigh,
            fogColor = skyHor,
            fogDensity = fogDens,
            foliageColor = foliage,
            groundTint = ground,
            waterTint = water,
            rockTempR = rockTemp.first,
            rockTempG = rockTemp.second,
            rockTempB = rockTemp.third,
            snowCover = snow,
            wetnessBoost = wet,
            frictionMultiplier = frictionMult,
            rainIntensity = rain,
            snowIntensity = snowFx,
            leafIntensity = leafFx,
            dustIntensity = dustFx,
            ambienceType = ambience,
            isCoastal = isCoastal,
            isRiver = isRiver,
            hasWaterfall = hasWaterfall,
            hasLake = hasLake,
            hasArch = hasArch,
            hasCave = hasCave,
            hasGravelBeach = hasGravelBeach,
            hasKayaks = hasKayaks,
            wildlifeKind = wildlifeKind,
            treeKind = treeKind,
            isIceRisk = isIceRisk,
            isMonsoonWet = isMonsoonWet,
            isFireRisk = isFireRisk,
            conditionAlert = alert
        )
    }
}
