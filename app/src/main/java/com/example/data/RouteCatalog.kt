package com.example.data

import com.example.model.ClimbingRoute
import com.example.model.CragArea
import com.example.model.HoldType
import com.example.model.QuickdrawBolt
import com.example.model.RockHold
import com.example.model.RouteStyleTag
import com.example.model.WallAngle
import com.example.model.WallZone
import kotlin.math.sin

/**
 * 10 worldwide climate-zone climbing crags × 10 routes each = 100 routes!
 * Ascending difficulty curve:
 *   1. Pfalz (3 – 4)
 *   2. Elbsandsteingebirge (3+ – 4+)
 *   3. Mittelmeerküste (4 – 5)
 *   4. Indien · Goa (4+ – 5+)
 *   5. Arizona (5 – 6-)
 *   6. Russland (5+ – 6+)
 *   7. Utah (6 – 7)
 *   8. Mount Rushmore (7- – 8-)
 *   9. Kanada (7+ – 8+)
 *  10. Rocky Mountains (8 – 9)
 * Routes feature a lively mix of straight, curved, diagonal, crack, chimney, and gully lines
 * with side-offset quickdraws reachable laterally across features.
 */
object RouteCatalog {

    private val tenLaneOffsets = listOf(
        3.2f, 6.3f, 9.4f, 12.5f, 15.6f, 18.7f, 21.8f, 24.9f, 28.0f, 31.1f
    )

    private const val CRAG_WIDTH = 34.4f

    val crags: List<CragArea> by lazy {
        listOf(
            pfalzCrag(),
            elbsandsteinCrag(),
            mittelmeerCrag(),
            goaCrag(),
            ardecheCrag(),
            arizonaCrag(),
            russlandCrag(),
            utahCrag(),
            dolomitenCrag(),
            rushmoreCrag(),
            kanadaCrag(),
            rockiesCrag()
        )
    }

    val allRoutes: List<ClimbingRoute> by lazy { crags.flatMap { it.routes } }

    fun getRoute(id: String): ClimbingRoute =
        allRoutes.firstOrNull { it.id == id } ?: allRoutes.first()

    fun cragById(id: String): CragArea =
        crags.firstOrNull { it.id == id } ?: crags.first()

    private data class RouteSpec(
        val id: String,
        val name: String,
        val grade: String,
        val difficultyLevel: Int,
        val description: String,
        val anchorY: Float,
        val overhangPercent: Int,
        val style: LaneHoldStyle,
        val routeStyle: RouteStyleTag,
        val curveAmp: Float = 0f,
        val curveFreq: Float = 1.0f,
        val diagDrift: Float = 0f,
        val sideBoltBias: Float = 0f
    )

    private fun zonesFor(height: Float, overhangPct: Int): List<WallZone> = when {
        overhangPct >= 38 -> listOf(
            WallZone(0f, 3.2f, WallAngle.VERTICAL, 0.06f),
            WallZone(3.2f, 6.8f, WallAngle.STEEP, 0.34f),
            WallZone(6.8f, height, WallAngle.OVERHANG, 0.56f)
        )
        overhangPct >= 22 -> listOf(
            WallZone(0f, 3.5f, WallAngle.VERTICAL, 0.04f),
            WallZone(3.5f, 7.2f, WallAngle.STEEP, 0.24f),
            WallZone(7.2f, height, WallAngle.VERTICAL, 0.14f)
        )
        overhangPct >= 10 -> listOf(
            WallZone(0f, 4.4f, WallAngle.SLAB, 0f),
            WallZone(4.4f, 8.2f, WallAngle.VERTICAL, 0.12f),
            WallZone(8.2f, height, WallAngle.STEEP, 0.18f)
        )
        else -> listOf(
            WallZone(0f, 6.0f, WallAngle.SLAB, 0f),
            WallZone(6.0f, height, WallAngle.VERTICAL, 0.03f)
        )
    }

    private fun buildCrag(
        cragId: String,
        cragName: String,
        gradeRange: String,
        description: String,
        height: Float,
        specs: List<RouteSpec>
    ): CragArea {
        val routes = specs.mapIndexed { idx, spec ->
            val laneX = tenLaneOffsets[idx]
            buildCurvedRoute(
                id = spec.id,
                name = spec.name,
                grade = spec.grade,
                difficultyLevel = spec.difficultyLevel,
                cragId = cragId,
                cragName = cragName,
                cragGradeRange = gradeRange,
                description = spec.description,
                width = CRAG_WIDTH,
                height = height,
                laneX = laneX,
                anchorY = spec.anchorY,
                overhangPercent = spec.overhangPercent,
                zones = zonesFor(height, spec.overhangPercent),
                holdStyle = spec.style,
                routeStyle = spec.routeStyle,
                curveAmp = spec.curveAmp,
                curveFreq = spec.curveFreq,
                diagDrift = spec.diagDrift,
                sideBoltBias = spec.sideBoltBias
            )
        }
        return CragArea(
            id = cragId,
            name = cragName,
            gradeRange = gradeRange,
            description = description,
            routes = attachCompanionLines(routes)
        )
    }

    private fun pfalzCrag() = buildCrag(
        cragId = "pfalz",
        cragName = "Pfalz",
        gradeRange = "3 – 4",
        description = "Sonnige Buntsandstein-Platten, runde Stufen, Bänder und einladende Einsteiger-Risse.",
        height = 12.2f,
        specs = listOf(
            RouteSpec("pf_waldband", "Waldband", "3", 1, "Breite Bänder und riesige Henkel zum entspannten Einrollen.", 8.5f, 0, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.STRAIGHT),
            RouteSpec("pf_morgenlicht", "Morgenlicht", "3", 1, "Sanft geschwungene Sandstein-Platte mit großen Tritten.", 9.6f, 0, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.CURVED, 0.55f, 1.0f),
            RouteSpec("pf_eichenkante", "Eichenkante", "3", 1, "Klare Kante mit seitlich gesetzten Exen.", 10.4f, 0, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.DIAGONAL, 0.25f, 0.9f, 0.55f, 0.48f),
            RouteSpec("pf_fuchsriss", "Fuchsriss", "3+", 1, "Gutmütiger Anfänger-Riss mit guten Rastpunkten.", 9.1f, 0, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.CRACK, 0.30f, 1.6f),
            RouteSpec("pf_kiefernplatte", "Kiefernplatte", "3+", 1, "Ausgewogene Reibungsplatte über breite Absätze.", 11.2f, 0, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.CURVED, -0.58f, 1.1f),
            RouteSpec("pf_sandturm", "Sandturm", "3+", 1, "Flache Verschneidung mit griffigen Seitengriffen.", 10.0f, 2, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.GULLY, 0.22f, 1.2f, -0.45f, -0.46f),
            RouteSpec("pf_buchensteig", "Buchensteig", "4-", 1, "Leicht diagonale Genusslinie durch warmen Sandstein.", 8.9f, 4, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.DIAGONAL, 0.32f, 1.0f, 0.65f, 0.50f),
            RouteSpec("pf_kammweg", "Kammweg", "4-", 1, "Abwechslungsreiche Schlinge mit einem kurzen Steilzug.", 10.8f, 6, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.CURVED, 0.72f, 1.3f, 0f, -0.45f),
            RouteSpec("pf_roter_pfeiler", "Roter Pfeiler", "4", 2, "Schöne Turm-Kante mit satten Tritten und Seiten-Exen.", 11.4f, 8, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.STRAIGHT, 0.18f, 1.1f, 0f, 0.52f),
            RouteSpec("pf_gipfelsprung", "Gipfelsprung", "4", 2, "Kurviges Finale hoch zum Sauschwanz-Umlenker.", 9.8f, 8, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.CURVED, -0.68f, 1.25f)
        )
    )

    private fun elbsandsteinCrag() = buildCrag(
        cragId = "elbsandstein",
        cragName = "Elbsandsteingebirge",
        gradeRange = "3+ – 4+",
        description = "Freistehende Sandsteintürme, waagerechte Erosionsbänder, tiefe Spalten und Einsteiger-Kamine.",
        height = 11.8f,
        specs = listOf(
            RouteSpec("es_talblick", "Talblick", "3+", 1, "Ruhige Linie auf breiten Bändern über den Wipfeln.", 9.8f, 0, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.STRAIGHT),
            RouteSpec("es_nebelkamin", "Nebelkamin", "3+", 1, "Breiter, sicherer Kamin mit guten Spreiztritten.", 9.9f, 2, LaneHoldStyle.BEGINNER_JUGS, RouteStyleTag.CHIMNEY, 0.25f, 1.5f),
            RouteSpec("es_falkenband", "Falkenband", "4-", 1, "Geschwungener Quergang über verwitterte Schichten.", 9.9f, 4, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.CURVED, 0.68f, 1.15f, 0f, 0.48f),
            RouteSpec("es_nadelspalt", "Nadelspalt", "4-", 1, "Gerade Risslinie zwischen klaren Blockkanten.", 10.0f, 4, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.CRACK, -0.22f, 1.4f),
            RouteSpec("es_elbschlinge", "Elbschlinge", "4", 2, "Weit geschwungene S-Kurve mit seitlichen Exen.", 10.0f, 6, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.CURVED, 0.78f, 1.2f, 0.3f, -0.52f),
            RouteSpec("es_sandspalte", "Sandspalte", "4", 2, "Tief eingeschnittene Schlucht mit soliden Henkeln.", 10.1f, 6, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.GULLY, 0.30f, 1.5f),
            RouteSpec("es_turmkante", "Turmkante", "4", 2, "Luftige Außenkante mit versetzten Bohrhaken.", 10.1f, 8, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.DIAGONAL, 0.24f, 0.9f, -0.62f, 0.50f),
            RouteSpec("es_basteiweg", "Basteiweg", "4+", 2, "Feine Platten- & Bandkombination bis in die Sonne.", 10.2f, 8, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CURVED, -0.65f, 1.1f),
            RouteSpec("es_gipfelriss", "Gipfelriss", "4+", 2, "Scharfer Vertikalriss mit kleinem Steilaufschwung.", 10.2f, 10, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CRACK, 0.26f, 1.6f, 0f, 0.48f),
            RouteSpec("es_waechter", "Der Wächter", "4+", 2, "Abwechslungsreicher Kamin-Ausstieg auf den Turmkopf.", 10.3f, 10, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CHIMNEY, 0.45f, 1.35f, 0.38f, -0.46f)
        )
    )

    private fun mittelmeerCrag() = buildCrag(
        cragId = "mittelmeer",
        cragName = "Mittelmeerküste",
        gradeRange = "4 – 5",
        description = "Helle Kalk-Kliffs über türkisem Wasser mit scharfen Leisten, Lochfels und salziger Brise.",
        height = 11.8f,
        specs = listOf(
            RouteSpec("mm_salzluft", "Salzluft", "4", 2, "Helle Kalkplatte direkt über der Spritzwasserzone.", 9.8f, 4, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.STRAIGHT),
            RouteSpec("mm_azurband", "Azurband", "4", 2, "Elegante Querung über griffige Sinterwellen.", 9.9f, 6, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.DIAGONAL, 0.32f, 1.0f, 0.72f, 0.50f),
            RouteSpec("mm_zypressenriss", "Zypressenriss", "4", 2, "Gut strukturierter Kalkriss mit festen Rasttritten.", 10.0f, 6, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.CRACK, 0.22f, 1.5f),
            RouteSpec("mm_lochkante", "Lochkante", "4+", 2, "Löchriger Küstenkalk mit feinen Seitgriffen.", 10.1f, 10, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CURVED, -0.68f, 1.2f, 0f, -0.50f),
            RouteSpec("mm_moewenflug", "Möwenflug", "4+", 2, "Ausgesetzte Linie mit weiten Bogen-Zügen.", 10.1f, 10, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CURVED, 0.76f, 1.15f, 0.25f, 0.52f),
            RouteSpec("mm_brandung", "Brandungsschlucht", "4+", 2, "Tiefe Felskerbe mit kühler Gischt und Spreizstellen.", 10.2f, 12, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.GULLY, 0.34f, 1.45f),
            RouteSpec("mm_kalkpfeiler", "Kalkpfeiler", "5-", 2, "Scharfkantiger Pfeiler mit seitlich gesetzten Exen.", 10.2f, 14, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.STRAIGHT, 0.20f, 1.0f, 0f, 0.58f),
            RouteSpec("mm_tufabogen", "Tufabogen", "5-", 2, "Geschwungene Sinterrippe bis zum Meeresblick.", 10.3f, 16, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CURVED, 0.72f, 1.3f, -0.3f, -0.50f),
            RouteSpec("mm_sonnenkliff", "Sonnenkliff", "5", 3, "Athletische Kalkwand mit kleinen Leisten oben.", 10.3f, 18, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.DIAGONAL, 0.26f, 1.1f, 0.60f, 0.55f),
            RouteSpec("mm_kap_mare", "Kap Mare", "5", 3, "Kraftvolle Kante mit schmalen Tritten und Seiten-Exen.", 10.4f, 20, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CURVED, -0.74f, 1.25f, 0f, 0.52f)
        )
    )

    private fun goaCrag() = buildCrag(
        cragId = "goa",
        cragName = "Indien · Goa",
        gradeRange = "4+ – 5+",
        description = "Eisenroter, poröser Laterit und warmer Küstengranit zwischen Palmen und tropischer Brandung.",
        height = 12.0f,
        specs = listOf(
            RouteSpec("go_palmenpfad", "Palmenpfad", "4+", 2, "Warmer Laterit mit vielen runden Löchern und Griffen.", 10.0f, 8, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.STRAIGHT),
            RouteSpec("go_monsunband", "Monsunband", "4+", 2, "Sanfte Querung über feucht schimmernde Absätze.", 10.0f, 10, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.DIAGONAL, 0.30f, 1.0f, 0.68f, 0.52f),
            RouteSpec("go_lateritriss", "Lateritriss", "5-", 2, "Rau-poröser Vertikalriss mit kräftigen Seitgriffen.", 10.1f, 12, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CRACK, -0.26f, 1.55f),
            RouteSpec("go_bucht_ost", "Ostbucht", "5-", 2, "Geschwungene Grotte mit kühlen Tropfstellen.", 10.2f, 14, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CURVED, 0.72f, 1.2f, 0f, -0.52f),
            RouteSpec("go_rostkante", "Rostkante", "5", 3, "Markante rote Bruchkante mit seitlicher Absicherung.", 10.2f, 16, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.STRAIGHT, 0.16f, 1.0f, 0f, 0.56f),
            RouteSpec("go_dschungelspalt", "Dschungelspalt", "5", 3, "Enge Spalte zwischen porösen Küstenblöcken.", 10.3f, 18, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CHIMNEY, 0.32f, 1.4f),
            RouteSpec("go_gewuerzweg", "Gewürzweg", "5", 3, "Weite S-Linie durch abwechslungsreiche Zonen.", 10.3f, 18, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CURVED, -0.78f, 1.25f, 0.35f, 0.50f),
            RouteSpec("go_indik_bogen", "Indik-Bogen", "5+", 3, "Leicht überhängender Laterit-Bogen mit guten Leisten.", 10.4f, 22, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.DIAGONAL, 0.30f, 1.1f, -0.65f, -0.54f),
            RouteSpec("go_lava_nase", "Rote Nase", "5+", 3, "Steiler Aufschwung über raue Löcher und Zangen.", 10.4f, 24, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CURVED, 0.68f, 1.3f, 0f, 0.55f),
            RouteSpec("go_goa_finale", "Sunset Reef", "5+", 3, "Anspruchsvolle Küstenkante mit starkem Ausstieg.", 11.4f, 26, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.GULLY, 0.42f, 1.4f, 0.3f, 0.56f)
        )
    )

    private fun ardecheCrag() = buildCrag(
        cragId = "ardeche",
        cragName = "Ardèche · Pont d'Arc",
        gradeRange = "5- – 6-",
        description = "Monumentaler Urgon-Kalkbogen über dem smaragdgrünen Fluss mit Kiesstrand, Nischen und Schluchtwänden.",
        height = 14.2f,
        specs = listOf(
            RouteSpec("ad_kiesbank", "Kiesbank-Start", "5-", 2, "Helle Kalkplatte direkt über dem ruhigen Kiesstrand.", 9.5f, 6, LaneHoldStyle.FLOWING_MIX, RouteStyleTag.STRAIGHT),
            RouteSpec("ad_sickerband", "Sickerstreifen", "5-", 2, "Strukturierte Leisten entlang dunkler Wasserstreifen.", 10.8f, 10, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.DIAGONAL, 0.28f, 1.0f, 0.65f, 0.50f),
            RouteSpec("ad_falkenband", "Falkenband", "5", 3, "Geschwungene Linie durch die obere Ruhezone.", 12.2f, 14, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CURVED, 0.78f, 1.2f, 0f, -0.52f),
            RouteSpec("ad_bogenkante", "Bogenkante", "5", 3, "Luftiger Aufschwung nahe dem Naturbogen.", 13.0f, 18, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.STRAIGHT, 0.20f, 1.0f, 0f, 0.58f),
            RouteSpec("ad_grottenriss", "Grottenriss", "5", 3, "Steiler Kalkriss über der linken Ufergrotte.", 10.2f, 14, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.CRACK, -0.26f, 1.55f),
            RouteSpec("ad_chauvet_spalt", "Chauvet-Spalt", "5+", 3, "Schattige Schlucht-Spalte mit feinen Seitgriffen.", 12.6f, 20, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.GULLY, 0.34f, 1.45f),
            RouteSpec("ad_smaragd_quer", "Smaragd-Querung", "5+", 3, "Weite Traverse mit Blick auf den grünen Fluss.", 11.4f, 18, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.DIAGONAL, 0.30f, 1.1f, -0.72f, 0.56f),
            RouteSpec("ad_stein_eiche", "Steineichen-Grat", "5+", 3, "Kantige Rippe hoch zu den oberen Büschen.", 13.4f, 22, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CURVED, -0.74f, 1.25f, 0f, -0.54f),
            RouteSpec("ad_hoehlen_dach", "Höhlen-Dach", "6-", 3, "Leicht überhängender Zug neben der Felsnische.", 11.8f, 26, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CURVED, 0.72f, 1.3f, 0.35f, 0.58f),
            RouteSpec("ad_pont_krone", "Pont d'Arc Krone", "6-", 3, "Beeindruckendes Finale hoch auf dem Kalkbogen.", 13.8f, 28, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CHIMNEY, 0.32f, 1.45f, 0.25f, 0.60f)
        )
    )

    private fun arizonaCrag() = buildCrag(
        cragId = "arizona",
        cragName = "Arizona",
        gradeRange = "5 – 6-",
        description = "Geschichtete rote Navajo-Canyons mit scharfen Abbruch-Leisten und tiefen Wüstenschluchten.",
        height = 12.2f,
        specs = listOf(
            RouteSpec("az_canyonband", "Canyonband", "5", 3, "Terrassierte Schichten mit satten Quergriffen.", 10.1f, 10, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.STRAIGHT),
            RouteSpec("az_sediment", "Sediment-Linie", "5", 3, "Diagonale Schichten mit klaren Leisten und Tritten.", 10.2f, 12, LaneHoldStyle.TECHNICAL_EDGES, RouteStyleTag.DIAGONAL, 0.25f, 1.0f, 0.78f, 0.55f),
            RouteSpec("az_kaktusriss", "Kaktusriss", "5+", 3, "Trockener Canyon-Riss mit präzisen Fußwechseln.", 10.2f, 14, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CRACK, 0.28f, 1.6f),
            RouteSpec("az_rot_schlucht", "Rote Schlucht", "5+", 3, "Eingeschnittene Gully mit schattigen Gegenwänden.", 10.3f, 16, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.GULLY, -0.35f, 1.4f),
            RouteSpec("az_navajo_kurve", "Navajo-Kurve", "5+", 3, "Weit geschwungene Canyon-Schleife mit Seiten-Exen.", 10.3f, 18, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CURVED, 0.85f, 1.15f, 0f, -0.58f),
            RouteSpec("az_sonnengrat", "Sonnengrat", "6-", 3, "Ausgesetzte, kantige Pfeiler-Linie mit scharfen Zügen.", 10.4f, 22, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.STRAIGHT, 0.20f, 1.1f, 0f, 0.58f),
            RouteSpec("az_mesa_kamin", "Mesa-Kamin", "6-", 3, "Tiefer Fels-Kamin mit kräftiger Körperspannung.", 10.4f, 22, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CHIMNEY, 0.30f, 1.5f, 0.30f, -0.50f),
            RouteSpec("az_red_wave", "Red Wave", "6-", 3, "Fließende Traversen und steile Leisten-Passagen.", 10.5f, 24, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CURVED, -0.82f, 1.3f, -0.25f, 0.55f),
            RouteSpec("az_staubkante", "Staubkante", "6-", 3, "Präzise Kantenkletterei mit versetzten Exen.", 10.5f, 26, LaneHoldStyle.STEEP_POWER, RouteStyleTag.DIAGONAL, 0.30f, 1.1f, 0.65f, 0.60f),
            RouteSpec("az_adlerpass", "Adlerpass", "6-", 3, "Markante Gipfelnase hoch über dem Canyonboden.", 10.6f, 28, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CURVED, 0.72f, 1.35f, 0f, -0.56f)
        )
    )

    private fun russlandCrag() = buildCrag(
        cragId = "russland",
        cragName = "Russland",
        gradeRange = "5+ – 6+",
        description = "Dunkler Ural- und Kaukasus-Basalt mit messerscharfen Bruchkanten, Spalten und Verschneidungen.",
        height = 12.2f,
        specs = listOf(
            RouteSpec("ru_birkenkante", "Birkenkante", "5+", 3, "Kantige Basaltsäule mit trockenen Seitgriffen.", 10.1f, 16, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.STRAIGHT),
            RouteSpec("ru_taigariss", "Taigariss", "5+", 3, "Schnurgerader Schieferriss mit klaren Zügen.", 10.2f, 18, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.CRACK, -0.22f, 1.5f),
            RouteSpec("ru_eiskerbe", "Eiskerbe", "6-", 3, "Tiefe Verschneidung mit exakten Gegendruck-Zügen.", 10.3f, 20, LaneHoldStyle.CRIMP_TEST, RouteStyleTag.GULLY, 0.36f, 1.4f, 0f, 0.56f),
            RouteSpec("ru_basaltbogen", "Basaltbogen", "6-", 3, "Geschwungene Wandquerung durch dunkle Blöcke.", 10.3f, 22, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CURVED, 0.80f, 1.2f, 0.3f, -0.58f),
            RouteSpec("ru_schiefergrat", "Schiefergrat", "6", 4, "Athletische Diagonale entlang scharfer Plattenkanten.", 10.4f, 24, LaneHoldStyle.STEEP_POWER, RouteStyleTag.DIAGONAL, 0.28f, 1.0f, -0.72f, 0.60f),
            RouteSpec("ru_nordspalt", "Nordspalt", "6", 4, "Langer Kamin-Abschnitt mit steilem Ausstieg.", 10.4f, 26, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CHIMNEY, 0.32f, 1.55f),
            RouteSpec("ru_vulkanwand", "Vulkanwand", "6", 4, "Dunkler Steilaufschwung mit schmalen Leisten.", 10.5f, 28, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CURVED, -0.76f, 1.25f, 0f, 0.58f),
            RouteSpec("ru_ural_pfeiler", "Ural-Pfeiler", "6+", 4, "Zackiger Pfeiler mit weiten Zügen und Seiten-Exen.", 10.5f, 30, LaneHoldStyle.STEEP_POWER, RouteStyleTag.STRAIGHT, 0.22f, 1.1f, 0f, -0.60f),
            RouteSpec("ru_kaukasus_dach", "Kaukasus-Riss", "6+", 4, "Anspruchsvoller Riss über dunklen Überhang.", 10.6f, 32, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CRACK, 0.35f, 1.65f, 0.4f, 0.58f),
            RouteSpec("ru_frostkante", "Frostkante", "6+", 4, "Kompromisslose Kante im kühlen Taiga-Licht.", 10.6f, 34, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.84f, 1.3f, 0f, 0.62f)
        )
    )

    private fun utahCrag() = buildCrag(
        cragId = "utah",
        cragName = "Utah",
        gradeRange = "6 – 7",
        description = "Steile Moab-Sandsteintürme, parallele Hand- und Faustrisse sowie weit geschwungene Querungen.",
        height = 12.4f,
        specs = listOf(
            RouteSpec("ut_moab_riss", "Moab Splitter", "6", 4, "Paralleler Handriss im tiefroten Wingate-Sandstein.", 10.3f, 20, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CRACK, 0.20f, 1.5f),
            RouteSpec("ut_mesa_band", "Mesa-Band", "6", 4, "Lange diagonale Querung zwischen hohen Türmen.", 10.4f, 22, LaneHoldStyle.STEEP_POWER, RouteStyleTag.DIAGONAL, 0.30f, 1.0f, 0.82f, 0.60f),
            RouteSpec("ut_desert_varnish", "Desert Varnish", "6", 4, "Schwarze Wasserstreifen mit technischen Leisten.", 10.4f, 24, LaneHoldStyle.STEEP_POWER, RouteStyleTag.STRAIGHT),
            RouteSpec("ut_sand_kamin", "Sand-Kamin", "6+", 4, "Tiefer Turmkamin mit kraftvollen Stemm-Passagen.", 10.5f, 26, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CHIMNEY, 0.34f, 1.45f, 0f, -0.58f),
            RouteSpec("ut_canyon_sweep", "Canyon Sweep", "6+", 4, "Weit ausladende Kurve mit seitlichen Bohrhaken.", 10.5f, 28, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.88f, 1.2f, 0.25f, 0.62f),
            RouteSpec("ut_wingate_edge", "Wingate Edge", "6+", 4, "Scharfe Außenkante mit hoher Ausdauerforderung.", 10.6f, 30, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.24f, 1.1f, -0.75f, -0.60f),
            RouteSpec("ut_red_gully", "Red Gully", "7-", 4, "Markante Schlucht mit steilen Gegen-Leisten.", 10.6f, 32, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.GULLY, 0.38f, 1.5f),
            RouteSpec("ut_tower_crest", "Tower Crest", "7-", 4, "Athletische Pfeilerlinie über scharfe Schuppen.", 10.7f, 34, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.82f, 1.3f, 0f, 0.62f),
            RouteSpec("ut_indian_creek", "Creek Line", "7", 5, "Ausdauernder splitter-Riss durch kompakte Steilwand.", 10.7f, 36, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CRACK, -0.32f, 1.65f, 0f, -0.62f),
            RouteSpec("ut_crimson_roof", "Crimson Roof", "7", 5, "Brutale Dachkante hoch über den roten Mesas.", 13.2f, 40, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.90f, 1.25f, 0.35f, 0.64f)
        )
    )

    private fun dolomitenCrag() = buildCrag(
        cragId = "dolomiten",
        cragName = "Dolomiten",
        gradeRange = "6+ – 7+",
        description = "Bleiche, zackige Kalkzinnen über goldenen Lärchen und Schutthalden mit heimischen Steinböcken.",
        height = 14.8f,
        specs = listOf(
            RouteSpec("dl_zinnenband", "Zinnenband", "6+", 4, "Scharfe Dolomit-Leisten mit freiem Blick über die Scharten.", 10.8f, 22, LaneHoldStyle.STEEP_POWER, RouteStyleTag.STRAIGHT, 0.16f, 1.0f, 0f, 0.56f),
            RouteSpec("dl_laerchen_riss", "Lärchenriss", "6+", 4, "Steiler Riss im hellen, griffigen Hochgebirgskalk.", 12.0f, 24, LaneHoldStyle.STEEP_POWER, RouteStyleTag.CRACK, -0.24f, 1.5f),
            RouteSpec("dl_steinbock_quer", "Steinbock-Band", "7-", 4, "Elegante Querung entlang natürlicher Gamsbänder.", 11.4f, 26, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.28f, 1.0f, 0.80f, -0.58f),
            RouteSpec("dl_edelweiss", "Edelweiß-Kante", "7-", 4, "Ausgesetzte Außenkante mit feinen Kristalltritten.", 13.2f, 28, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.78f, 1.2f, 0f, 0.60f),
            RouteSpec("dl_nord_kamin", "Nordkamin", "7-", 4, "Kühler, tiefer Dolomit-Kamin mit Spreizstellen.", 13.8f, 30, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CHIMNEY, 0.34f, 1.45f),
            RouteSpec("dl_scharte_west", "Westscharte", "7", 5, "Geschwungene Linie durch steilen, festen Fels.", 12.4f, 32, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.84f, 1.3f, 0.25f, 0.62f),
            RouteSpec("dl_adler_horst", "Adlerhorst", "7", 5, "Anspruchsvoller Pfeiler in der Steinadler-Ruhezone.", 14.0f, 34, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.GULLY, 0.36f, 1.5f),
            RouteSpec("dl_alpengluehen", "Alpenglühen", "7", 5, "Athletische Diagonale mit weiten Seiten-Exen.", 11.8f, 36, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.28f, 1.05f, -0.75f, 0.64f),
            RouteSpec("dl_pale_prow", "Pale Prow", "7+", 5, "Steile Dolomit-Nase mit kleinen scharfen Leisten.", 13.6f, 38, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.86f, 1.3f, 0f, -0.62f),
            RouteSpec("dl_cime_finale", "Tre Cime Finale", "7+", 5, "Hohe Gipfelfahrt hoch über den Wolken der Südalpen.", 14.4f, 42, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.STRAIGHT, 0.20f, 1.1f, 0f, 0.64f)
        )
    )

    private fun rushmoreCrag() = buildCrag(
        cragId = "rushmore",
        cragName = "Mount Rushmore",
        gradeRange = "7- – 8-",
        description = "Grobkörniger Black-Hills-Granit mit markanten Schuppen, scharfen Graten und kleinen Kristalltritten.",
        height = 12.6f,
        specs = listOf(
            RouteSpec("mr_granit_flake", "Granit-Schuppe", "7-", 4, "Kleine scharfe Quarzleisten in fester Steilwand.", 10.4f, 28, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.STRAIGHT, 0.18f, 1.0f, 0f, 0.60f),
            RouteSpec("mr_black_hills", "Black Hills", "7-", 4, "Dynamische Diagonale über raue Feldspat-Kanten.", 10.5f, 30, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.32f, 1.0f, 0.80f, -0.62f),
            RouteSpec("mr_needle_crack", "Needle Crack", "7", 5, "Feiner Fingerriss mit maximalem Körperspannungs-Anspruch.", 10.5f, 32, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CRACK, 0.25f, 1.6f),
            RouteSpec("mr_ponderosa", "Ponderosa", "7", 5, "Weit geschwungener Pfeiler mit seitlich gesetzten Exen.", 10.6f, 34, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.86f, 1.25f, 0f, 0.64f),
            RouteSpec("mr_crystal_edge", "Crystal Edge", "7", 5, "Luftige Kristallkante mit kleinsten Fußtritten.", 10.6f, 36, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.STRAIGHT, 0.15f, 1.0f, 0f, -0.60f),
            RouteSpec("mr_high_chimney", "High Chimney", "7+", 5, "Ausgesetzter Hochkamin mit glatten Seitenwänden.", 10.7f, 36, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CHIMNEY, 0.36f, 1.45f),
            RouteSpec("mr_rush_curve", "Ridge Wave", "7+", 5, "Kraftintensive Kurve über geneigte Granitschuppen.", 10.7f, 38, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.90f, 1.3f, 0.3f, 0.64f),
            RouteSpec("mr_iron_gully", "Iron Gully", "7+", 5, "Steile Schlucht mit kräftigen Zangen und Überhang.", 10.8f, 40, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.GULLY, -0.38f, 1.5f, -0.35f, -0.62f),
            RouteSpec("mr_granite_prow", "Granite Prow", "8-", 5, "Ausladender Bug mit langen dynamischen Zügen.", 10.8f, 44, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.92f, 1.35f, 0f, 0.65f),
            RouteSpec("mr_summit_seam", "Summit Seam", "8-", 5, "Messerscharfe Haar-Spalte bis zum Sauschwanz.", 10.9f, 46, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CRACK, 0.28f, 1.7f, 0.3f, 0.62f)
        )
    )

    private fun kanadaCrag() = buildCrag(
        cragId = "kanada",
        cragName = "Kanada",
        gradeRange = "7+ – 8+",
        description = "Monumentale Squamish-Granitpfeiler mit tiefen Schluchten, Gletschersee-Panorama und Steilüberhängen.",
        height = 12.8f,
        specs = listOf(
            RouteSpec("ka_squamish", "Squamish Wall", "7+", 5, "Langer steiler Granitpfeiler über dem Gletschersee.", 10.6f, 32, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.STRAIGHT, 0.18f, 1.0f, 0f, 0.62f),
            RouteSpec("ka_glacier_arc", "Glacier Arc", "7+", 5, "Geschwungene Traverse mit weiten Seitwärts-Exen.", 10.7f, 36, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.92f, 1.2f, 0.35f, -0.65f),
            RouteSpec("ka_fir_crack", "Cedar Crack", "8-", 5, "Markanter Riss mit pumpigem Überhang-Finale.", 10.7f, 38, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CRACK, 0.26f, 1.6f),
            RouteSpec("ka_bugaboo", "Bugaboo Spire", "8-", 5, "Scharfkantige Granitnase mit winzigen Leisten.", 10.8f, 40, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.32f, 1.1f, -0.78f, 0.64f),
            RouteSpec("ka_falls_gully", "Mist Gully", "8-", 5, "Kühle Schlucht direkt neben dem Wasserfall.", 10.8f, 42, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.GULLY, -0.35f, 1.45f),
            RouteSpec("ka_north_prow", "North Prow", "8", 5, "Ausdauernder Überhang über scharfe Biotit-Kanten.", 10.9f, 44, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.94f, 1.3f, 0f, 0.66f),
            RouteSpec("ka_ice_chimney", "Ice Chimney", "8", 5, "Tiefer, rauer Kamin mit explosiven Steilzügen.", 10.9f, 44, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CHIMNEY, 0.36f, 1.55f, 0.25f, -0.64f),
            RouteSpec("ka_chief_edge", "Chief Edge", "8", 5, "Ausgesetzte Außenkante mit versetzten Exen.", 11.0f, 46, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.28f, 1.1f, 0.72f, 0.66f),
            RouteSpec("ka_white_granite", "White Granite", "8+", 5, "Kompromisslose Leistenwand im alpinen Gegenlicht.", 11.0f, 48, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.90f, 1.35f, 0f, -0.66f),
            RouteSpec("ka_crown_roof", "Crown Roof", "8+", 5, "Atemberaubendes Dach hoch über den Tannen.", 11.1f, 52, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.92f, 1.25f, 0.40f, 0.68f)
        )
    )

    private fun rockiesCrag() = buildCrag(
        cragId = "rockies",
        cragName = "Rocky Mountains",
        gradeRange = "8 – 9",
        description = "Hochalpine Gneis- und Granitwände mit mächtigen Überhang-Dächern, Hochkaminen und Gipfelwind.",
        height = 13.0f,
        specs = listOf(
            RouteSpec("rm_alpine_start", "Alpine Edge", "8", 5, "Steile Einstiegs-Kante in rauer Höhenluft.", 10.8f, 40, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.STRAIGHT, 0.20f, 1.0f, 0f, 0.64f),
            RouteSpec("rm_gneiss_wave", "Gneiss Wave", "8", 5, "Gebänderter Gneis mit weit geschwungenen Querungen.", 10.9f, 42, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 0.96f, 1.25f, 0.3f, -0.66f),
            RouteSpec("rm_couloir", "High Couloir", "8+", 5, "Steile Hochgebirgs-Schlucht mit frostigen Leisten.", 10.9f, 44, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.GULLY, 0.40f, 1.5f),
            RouteSpec("rm_quartz_band", "Quartz Vein", "8+", 5, "Messerscharfes Quarzband als athletische Diagonale.", 11.0f, 46, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.30f, 1.05f, 0.85f, 0.68f),
            RouteSpec("rm_thin_air", "Thin Air", "8+", 5, "Langer, steiler Riss mit kaum Rastmöglichkeiten.", 11.0f, 48, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CRACK, -0.34f, 1.65f, 0f, -0.66f),
            RouteSpec("rm_summit_chimney", "Summit Chimney", "9-", 5, "Ausgesetzter Hochkamin unter kleinem Überhang.", 11.1f, 50, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CHIMNEY, 0.38f, 1.55f),
            RouteSpec("rm_condor_roof", "Condor Roof", "9-", 5, "Steiles Dach mit weiten Zügen und Seiten-Exen.", 11.1f, 52, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.96f, 1.3f, -0.35f, 0.68f),
            RouteSpec("rm_iron_spire", "Iron Spire", "9-", 5, "Brutale Kante über dunklen alpinen Gneis.", 11.2f, 54, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.DIAGONAL, 0.28f, 1.1f, -0.80f, -0.68f),
            RouteSpec("rm_storm_wall", "Storm Wall", "9", 5, "Maximale Ausdauer & Kraft in fast waagerechtem Dach.", 11.2f, 58, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, 1.00f, 1.35f, 0f, 0.70f),
            RouteSpec("rm_apex_line", "Apex Line", "9", 5, "Die ultimative Gipfellinie der Rocky Mountains.", 11.3f, 62, LaneHoldStyle.OVERHANG_PRO, RouteStyleTag.CURVED, -0.98f, 1.3f, 0.45f, 0.72f)
        )
    )

    private enum class LaneHoldStyle {
        BEGINNER_JUGS,
        FLOWING_MIX,
        TECHNICAL_EDGES,
        CRIMP_TEST,
        STEEP_POWER,
        OVERHANG_PRO
    }

    private fun buildCurvedRoute(
        id: String,
        name: String,
        grade: String,
        difficultyLevel: Int,
        cragId: String,
        cragName: String,
        cragGradeRange: String,
        description: String,
        width: Float,
        height: Float,
        laneX: Float,
        anchorY: Float,
        overhangPercent: Int,
        zones: List<WallZone>,
        holdStyle: LaneHoldStyle,
        routeStyle: RouteStyleTag,
        curveAmp: Float,
        curveFreq: Float,
        diagDrift: Float,
        sideBoltBias: Float
    ): ClimbingRoute {
        val holds = mutableListOf<RockHold>()
        val seed = (id.hashCode() and 0x7FFF).toFloat()

        fun spineXAt(y: Float): Float {
            val t = ((y - 0.8f) / (anchorY - 0.8f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            val sCurve = sin((t * Math.PI * curveFreq + seed * 0.017).toDouble()).toFloat() * curveAmp
            val drift = (t - 0.5f) * diagDrift
            return (laneX + sCurve + drift).coerceIn(1.6f, width - 1.6f)
        }

        val cxStart = spineXAt(1.0f)
        val startLF = "${id}_s_lf"
        val startRF = "${id}_s_rf"
        val startLH = "${id}_s_lh"
        val startRH = "${id}_s_rh"

        holds += RockHold(startLF, cxStart - 0.34f, 0.90f, 0.52f, 0.28f, HoldType.LEDGE, isStart = true)
        holds += RockHold(startRF, cxStart + 0.34f, 0.96f, 0.52f, 0.28f, HoldType.LEDGE, isStart = true)
        holds += RockHold(startLH, cxStart - 0.42f, 1.88f, 0.48f, 0.30f, HoldType.JUG, isStart = true)
        holds += RockHold(startRH, cxStart + 0.42f, 2.02f, 0.48f, 0.30f, HoldType.JUG, isStart = true)

        val steps = when (holdStyle) {
            LaneHoldStyle.BEGINNER_JUGS -> 18
            LaneHoldStyle.FLOWING_MIX -> 17
            LaneHoldStyle.TECHNICAL_EDGES -> 16
            LaneHoldStyle.CRIMP_TEST -> 15
            LaneHoldStyle.STEEP_POWER -> 15
            LaneHoldStyle.OVERHANG_PRO -> 14
        }
        val spanY = anchorY - 2.3f
        for (i in 1..steps) {
            val frac = i.toFloat() / steps
            val y = 2.25f + frac * spanY
            val cx = spineXAt(y)
            val wobble = sin((i * 1.45 + seed * 0.03)).toFloat() * 0.48f
            val hType = pickHoldType(holdStyle, i, frac)
            val isFoot = i % 3 == 0
            val side = if (i % 2 == 0) -0.42f else 0.42f
            val hx = (cx + side + wobble * 0.42f).coerceIn(1.2f, width - 1.2f)
            val hw = if (isFoot) 0.40f else when (hType) {
                HoldType.JUG, HoldType.LEDGE -> 0.44f
                HoldType.PINCH -> 0.32f
                HoldType.CRIMP -> 0.28f
                else -> 0.34f
            }
            val hh = if (isFoot) 0.24f else when (hType) {
                HoldType.JUG, HoldType.LEDGE -> 0.28f
                HoldType.CRIMP -> 0.16f
                else -> 0.24f
            }
            holds += RockHold(
                id = "${id}_h$i",
                x = hx,
                y = y,
                width = hw,
                height = hh,
                type = if (isFoot) HoldType.FOOTHOLD else hType,
                rotationDeg = sin((i * 2.1 + seed)).toFloat() * 20f,
                chalkLevel = 0.55f + 0.30f * ((i % 3) / 2f)
            )
            // Add an extra supportive stance hold on the opposite side of the curved spine
            if (i % 2 == 0) {
                holds += RockHold(
                    id = "${id}_x$i",
                    x = (cx - side * 0.92f).coerceIn(1.2f, width - 1.2f),
                    y = (y - 0.18f).coerceAtLeast(1.1f),
                    width = 0.34f,
                    height = 0.22f,
                    type = if (frac < 0.55f || holdStyle == LaneHoldStyle.BEGINNER_JUGS) HoldType.LEDGE else HoldType.FOOTHOLD,
                    chalkLevel = 0.45f
                )
            }
        }

        // Top anchor stance holds directly below the Sauschwanz lower-off anchor
        val ax = spineXAt(anchorY)
        holds += RockHold("${id}_top_lh", (ax - 0.38f).coerceIn(1.2f, width - 1.2f), anchorY - 0.42f, 0.44f, 0.26f, HoldType.JUG)
        holds += RockHold("${id}_top_rh", (ax + 0.38f).coerceIn(1.2f, width - 1.2f), anchorY - 0.42f, 0.44f, 0.26f, HoldType.JUG)

        // Quickdraw bolts following the curve WITH authentic side-reached offsets!
        val bolts = mutableListOf<QuickdrawBolt>()
        val sideOffsets = mutableListOf<Float>()
        val numQuickdraws = 5
        for (b in 1..numQuickdraws) {
            val frac = b.toFloat() / (numQuickdraws + 1)
            val by = 2.0f + frac * (anchorY - 2.3f)
            val altSide = if (b % 2 == 0) 1f else -1f
            val sideOff = if (sideBoltBias != 0f) {
                sideBoltBias * (0.65f + 0.35f * altSide)
            } else {
                altSide * (if (routeStyle == RouteStyleTag.CURVED || routeStyle == RouteStyleTag.DIAGONAL) 0.52f else 0.28f)
            }
            val bx = (spineXAt(by) + sideOff).coerceIn(1.3f, width - 1.3f)
            bolts += QuickdrawBolt("${id}_b$b", bx, by, isAnchor = false)
            sideOffsets += sideOff
        }
        bolts += QuickdrawBolt("${id}_anchor", ax, anchorY, isAnchor = true)
        sideOffsets += 0f

        val recSkill = when (difficultyLevel) {
            1 -> 12
            2 -> 28
            3 -> 48
            4 -> 68
            else -> 86
        }

        return ClimbingRoute(
            id = id,
            name = name,
            grade = grade,
            difficultyLevel = difficultyLevel,
            cragArea = cragName,
            description = description,
            heightMeters = height,
            overhangPercent = overhangPercent,
            widthMeters = width,
            zones = zones,
            holds = holds,
            bolts = bolts,
            startLeftHand = startLH,
            startRightHand = startRH,
            startLeftFoot = startLF,
            startRightFoot = startRF,
            cragId = cragId,
            cragName = cragName,
            cragGradeRange = cragGradeRange,
            laneCenterX = laneX,
            recommendedSkill = recSkill,
            styleTag = routeStyle,
            sideBoltOffsets = sideOffsets
        )
    }

    private fun pickHoldType(style: LaneHoldStyle, idx: Int, frac: Float): HoldType = when (style) {
        LaneHoldStyle.BEGINNER_JUGS -> if (idx % 4 == 0) HoldType.LEDGE else HoldType.JUG
        LaneHoldStyle.FLOWING_MIX -> when (idx % 4) {
            0 -> HoldType.LEDGE
            1 -> HoldType.JUG
            2 -> HoldType.PINCH
            else -> if (frac > 0.65f) HoldType.CRIMP else HoldType.JUG
        }
        LaneHoldStyle.TECHNICAL_EDGES -> when (idx % 4) {
            0 -> HoldType.CRIMP
            1 -> HoldType.PINCH
            2 -> HoldType.LEDGE
            else -> HoldType.SLOPER
        }
        LaneHoldStyle.CRIMP_TEST -> when (idx % 3) {
            0 -> HoldType.CRIMP
            1 -> HoldType.SLOPER
            else -> HoldType.PINCH
        }
        LaneHoldStyle.STEEP_POWER -> when (idx % 4) {
            0 -> HoldType.OVERHANG_HOLD
            1 -> HoldType.CRIMP
            2 -> HoldType.PINCH
            else -> HoldType.SLOPER
        }
        LaneHoldStyle.OVERHANG_PRO -> when (idx % 3) {
            0 -> HoldType.OVERHANG_HOLD
            1 -> HoldType.CRIMP
            else -> HoldType.SLOPER
        }
    }

    private fun attachCompanionLines(routes: List<ClimbingRoute>): List<ClimbingRoute> =
        routes.mapIndexed { idx, route ->
            val otherHolds = mutableListOf<RockHold>()
            val otherBolts = mutableListOf<QuickdrawBolt>()
            for ((j, other) in routes.withIndex()) {
                if (j == idx) continue
                otherHolds.addAll(other.holds)
                otherBolts.addAll(other.bolts)
            }
            route.copy(companionHolds = otherHolds, companionBolts = otherBolts)
        }
}
