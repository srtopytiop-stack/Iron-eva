package com.example.data

import com.example.model.StageId

data class StageVisuals(
    val id: StageId,
    val zenithRgb: Triple<Float, Float, Float>,
    val midSkyRgb: Triple<Float, Float, Float>,
    val horizonRgb: Triple<Float, Float, Float>,
    val floorBaseRgb: Triple<Float, Float, Float>,
    val gridRgb: Triple<Float, Float, Float>,
    val primaryLightRgb: Triple<Float, Float, Float>,
    val secondaryLightRgb: Triple<Float, Float, Float>,
    val accentHex: Long,
    val weatherMode: Int, // 0=rain, 1=petals, 2=embers, 3=sand
    val themeIndex: Int
)

object StageLibrary {
    val all: List<StageVisuals> = listOf(
        StageVisuals(
            id = StageId.ROOFTOP_STORM,
            zenithRgb = Triple(0.03f, 0.048f, 0.092f),
            midSkyRgb = Triple(0.08f, 0.115f, 0.195f),
            horizonRgb = Triple(0.28f, 0.12f, 0.16f),
            floorBaseRgb = Triple(0.068f, 0.085f, 0.125f),
            gridRgb = Triple(0.18f, 0.28f, 0.40f),
            primaryLightRgb = Triple(0.18f, 0.85f, 1.0f),
            secondaryLightRgb = Triple(1.0f, 0.30f, 0.56f),
            accentHex = 0xFF22D3EE,
            weatherMode = 0,
            themeIndex = 0
        ),
        StageVisuals(
            id = StageId.SUNSET_DOJO,
            zenithRgb = Triple(0.14f, 0.08f, 0.18f),
            midSkyRgb = Triple(0.46f, 0.19f, 0.18f),
            horizonRgb = Triple(0.95f, 0.50f, 0.20f),
            floorBaseRgb = Triple(0.20f, 0.12f, 0.08f),
            gridRgb = Triple(0.36f, 0.22f, 0.13f),
            primaryLightRgb = Triple(1.0f, 0.68f, 0.30f),
            secondaryLightRgb = Triple(1.0f, 0.45f, 0.52f),
            accentHex = 0xFFFF8A3D,
            weatherMode = 1,
            themeIndex = 1
        ),
        StageVisuals(
            id = StageId.MAGMA_FOUNDRY,
            zenithRgb = Triple(0.06f, 0.03f, 0.04f),
            midSkyRgb = Triple(0.19f, 0.06f, 0.05f),
            horizonRgb = Triple(0.75f, 0.18f, 0.06f),
            floorBaseRgb = Triple(0.085f, 0.068f, 0.072f),
            gridRgb = Triple(0.85f, 0.28f, 0.08f),
            primaryLightRgb = Triple(1.0f, 0.38f, 0.12f),
            secondaryLightRgb = Triple(1.0f, 0.72f, 0.18f),
            accentHex = 0xFFFF5722,
            weatherMode = 2,
            themeIndex = 2
        ),
        StageVisuals(
            id = StageId.DESERT_RUINS,
            zenithRgb = Triple(0.03f, 0.055f, 0.11f),
            midSkyRgb = Triple(0.09f, 0.14f, 0.22f),
            horizonRgb = Triple(0.45f, 0.32f, 0.20f),
            floorBaseRgb = Triple(0.20f, 0.16f, 0.115f),
            gridRgb = Triple(0.34f, 0.27f, 0.19f),
            primaryLightRgb = Triple(0.78f, 0.90f, 1.0f),
            secondaryLightRgb = Triple(1.0f, 0.64f, 0.22f),
            accentHex = 0xFFF5B700,
            weatherMode = 3,
            themeIndex = 3
        )
    )

    fun byId(id: StageId): StageVisuals = all.firstOrNull { it.id == id } ?: all.first()
}
