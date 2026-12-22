package com.example.engine3d

import com.example.R

/**
 * Maps all 10 worldwide climate-zone climbing crags directly onto their freshly generated
 * seamless 1024×1024 PBR rock textures — zero 2×2 tiling, zero harsh baked shadows!
 */
data class RockPhotoStyle(
    val primaryResId: Int,
    val secondaryResId: Int,
    val tileScale: Float,
    val bumpStrength: Float,
    val wetBaseHeight: Float,
    val wetness: Float,
    val tintR: Float = 1.0f,
    val tintG: Float = 1.0f,
    val tintB: Float = 1.0f
)

object RockPhotoStyles {
    fun forRouteId(routeId: String): RockPhotoStyle = when {
        // 1. Pfalz (Buntsandstein, UIAA 3–4)
        routeId.startsWith("pf_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_pfalz_sandstone,
            secondaryResId = R.drawable.rock_elbsandstein,
            tileScale = 0.25f,
            bumpStrength = 4.0f,
            wetBaseHeight = 0f,
            wetness = 0.04f,
            tintR = 1.02f, tintG = 0.99f, tintB = 0.96f
        )

        // 2. Elbsandsteingebirge (Sandsteintürme, UIAA 3+–4+)
        routeId.startsWith("es_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_elbsandstein,
            secondaryResId = R.drawable.rock_pfalz_sandstone,
            tileScale = 0.25f,
            bumpStrength = 4.2f,
            wetBaseHeight = 0f,
            wetness = 0.06f,
            tintR = 1.01f, tintG = 1.01f, tintB = 0.99f
        )

        // 3. Mittelmeerküste (Kalkkliffs, UIAA 4–5)
        routeId.startsWith("mm_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_med_limestone,
            secondaryResId = R.drawable.rock_rushmore_granite,
            tileScale = 0.26f,
            bumpStrength = 4.4f,
            wetBaseHeight = 1.9f,
            wetness = 0.24f,
            tintR = 1.03f, tintG = 1.02f, tintB = 1.00f
        )

        // 4. Indien · Goa (Laterit & Küstengranit, UIAA 4+–5+)
        routeId.startsWith("go_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_goa_laterite,
            secondaryResId = R.drawable.rock_arizona_canyon,
            tileScale = 0.28f,
            bumpStrength = 4.6f,
            wetBaseHeight = 2.0f,
            wetness = 0.28f,
            tintR = 1.04f, tintG = 0.99f, tintB = 0.96f
        )

        // 5. Ardèche · Pont d'Arc (Urgon-Kalk mit Sickerstreifen, UIAA 5-–6-)
        routeId.startsWith("ad_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_ardeche_limestone,
            secondaryResId = R.drawable.rock_med_limestone,
            tileScale = 0.23f,
            bumpStrength = 4.5f,
            wetBaseHeight = 1.5f,
            wetness = 0.14f,
            tintR = 1.02f, tintG = 1.01f, tintB = 0.98f
        )

        // 5. Arizona (Rote Canyon-Wände, UIAA 5–6-)
        routeId.startsWith("az_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_arizona_canyon,
            secondaryResId = R.drawable.rock_utah_moab,
            tileScale = 0.24f,
            bumpStrength = 4.3f,
            wetBaseHeight = 0f,
            wetness = 0.03f,
            tintR = 1.04f, tintG = 0.98f, tintB = 0.94f
        )

        // 6. Russland (Basalt & Schiefer, UIAA 5+–6+)
        routeId.startsWith("ru_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_russia_basalt,
            secondaryResId = R.drawable.rock_rockies_gneiss,
            tileScale = 0.27f,
            bumpStrength = 4.8f,
            wetBaseHeight = 0f,
            wetness = 0.14f,
            tintR = 1.06f, tintG = 1.07f, tintB = 1.10f
        )

        // 7. Utah (Moab-Risse & Wüsten-Türme, UIAA 6–7)
        routeId.startsWith("ut_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_utah_moab,
            secondaryResId = R.drawable.rock_arizona_canyon,
            tileScale = 0.24f,
            bumpStrength = 4.4f,
            wetBaseHeight = 0f,
            wetness = 0.03f,
            tintR = 1.05f, tintG = 0.99f, tintB = 0.95f
        )

        // 8. Dolomiten (bleiche zackige Kalkzinnen, UIAA 6+–7+)
        routeId.startsWith("dl_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_dolomiten_pale,
            secondaryResId = R.drawable.rock_med_limestone,
            tileScale = 0.24f,
            bumpStrength = 4.9f,
            wetBaseHeight = 0f,
            wetness = 0.06f,
            tintR = 1.03f, tintG = 1.02f, tintB = 1.00f
        )

        // 8. Mount Rushmore (Black Hills Granit, UIAA 7-–8-)
        routeId.startsWith("mr_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_rushmore_granite,
            secondaryResId = R.drawable.rock_canada_squamish,
            tileScale = 0.26f,
            bumpStrength = 4.5f,
            wetBaseHeight = 0f,
            wetness = 0.06f,
            tintR = 1.02f, tintG = 1.01f, tintB = 0.99f
        )

        // 9. Kanada (Squamish / Bugaboos Granitpfeiler, UIAA 7+–8+)
        routeId.startsWith("ka_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_canada_squamish,
            secondaryResId = R.drawable.rock_rushmore_granite,
            tileScale = 0.25f,
            bumpStrength = 4.6f,
            wetBaseHeight = 1.4f,
            wetness = 0.12f,
            tintR = 1.02f, tintG = 1.03f, tintB = 1.05f
        )

        // 10. Rocky Mountains (Hochalpiner Gneis & Granit, UIAA 8–9)
        routeId.startsWith("rm_") -> RockPhotoStyle(
            primaryResId = R.drawable.rock_rockies_gneiss,
            secondaryResId = R.drawable.rock_canada_squamish,
            tileScale = 0.26f,
            bumpStrength = 4.9f,
            wetBaseHeight = 0f,
            wetness = 0.10f,
            tintR = 1.04f, tintG = 1.05f, tintB = 1.08f
        )

        else -> RockPhotoStyle(
            primaryResId = R.drawable.rock_pfalz_sandstone,
            secondaryResId = R.drawable.rock_elbsandstein,
            tileScale = 0.25f,
            bumpStrength = 4.0f,
            wetBaseHeight = 0f,
            wetness = 0.04f
        )
    }

    val allResIds: List<Int> = listOf(
        R.drawable.rock_pfalz_sandstone,
        R.drawable.rock_elbsandstein,
        R.drawable.rock_med_limestone,
        R.drawable.rock_goa_laterite,
        R.drawable.rock_ardeche_limestone,
        R.drawable.rock_arizona_canyon,
        R.drawable.rock_russia_basalt,
        R.drawable.rock_utah_moab,
        R.drawable.rock_dolomiten_pale,
        R.drawable.rock_rushmore_granite,
        R.drawable.rock_canada_squamish,
        R.drawable.rock_rockies_gneiss
    )
}
