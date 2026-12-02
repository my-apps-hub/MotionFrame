package com.example.studio.data

import com.example.studio.model.KineticFont
import com.example.studio.model.MotionGridPattern
import com.example.studio.model.StageBackgroundConfig
import com.example.studio.model.StageBackgroundType
import com.example.studio.model.TextFillMode
import com.example.studio.model.TextStyleConfig

data class FontPairingPreset(
    val id: String,
    val name: String,
    val tagline: String,
    val isArabic: Boolean,
    val titleFont: KineticFont,
    val titleWeight: Int,
    val titleSize: Float,
    val subFont: KineticFont,
    val subWeight: Int,
    val subSize: Float
)

data class TextStylePreset(
    val id: String,
    val name: String,
    val badgeTag: String,
    val primaryColorHex: Int,
    val previewBgHex: Int,
    val style: TextStyleConfig
)

data class StudioColorPalette(
    val id: String,
    val name: String,
    val moodTag: String,
    val bgHex: Int,
    val primaryTextHex: Int,
    val accentTextHex: Int,
    val shapeHighlightHex: Int,
    val stageBackground: StageBackgroundConfig
)

/**
 * Curated library of Font Pairings, Rich Text Style Presets, and Designer Stage & Color Palettes.
 * Every single preset applies clean, manually editable values that serialize into `.kine.json`
 * and integrate seamlessly with Undo/Redo.
 */
object VisualPresetsLibrary {

    val fontPairings: List<FontPairingPreset> = listOf(
        FontPairingPreset(
            id = "pair_cinema_title",
            name = "Cinema Title + Clean Sub",
            tagline = "Cinzel Bold · Inter Light",
            isArabic = false,
            titleFont = KineticFont.CINZEL,
            titleWeight = 800,
            titleSize = 112f,
            subFont = KineticFont.INTER,
            subWeight = 500,
            subSize = 64f
        ),
        FontPairingPreset(
            id = "pair_arabic_editorial",
            name = "Arabic Editorial Magazine",
            tagline = "Amiri Classic · IBM Plex Arabic",
            isArabic = true,
            titleFont = KineticFont.AMIRI,
            titleWeight = 800,
            titleSize = 114f,
            subFont = KineticFont.IBM_PLEX_SANS_ARABIC,
            subWeight = 600,
            subSize = 68f
        ),
        FontPairingPreset(
            id = "pair_reels_bold",
            name = "Aggressive Reels Bold",
            tagline = "Anton Heavy · Montserrat",
            isArabic = false,
            titleFont = KineticFont.ANTON,
            titleWeight = 900,
            titleSize = 122f,
            subFont = KineticFont.MONTSERRAT,
            subWeight = 700,
            subSize = 68f
        ),
        FontPairingPreset(
            id = "pair_arabic_reels",
            name = "Arabic Impact Reels",
            tagline = "Lalezar Punch · Cairo Bold",
            isArabic = true,
            titleFont = KineticFont.LALEZAR,
            titleWeight = 900,
            titleSize = 120f,
            subFont = KineticFont.CAIRO,
            subWeight = 700,
            subSize = 72f
        ),
        FontPairingPreset(
            id = "pair_tech_doc",
            name = "Modern Tech Documentary",
            tagline = "Space Grotesk · Inter",
            isArabic = false,
            titleFont = KineticFont.SPACE_GROTESK,
            titleWeight = 800,
            titleSize = 104f,
            subFont = KineticFont.INTER,
            subWeight = 500,
            subSize = 62f
        ),
        FontPairingPreset(
            id = "pair_arabic_kufi",
            name = "Arabic Luxury Kufi",
            tagline = "Reem Kufi · Readex Pro",
            isArabic = true,
            titleFont = KineticFont.REEM_KUFI,
            titleWeight = 800,
            titleSize = 108f,
            subFont = KineticFont.READEX_PRO,
            subWeight = 600,
            subSize = 66f
        ),
        FontPairingPreset(
            id = "pair_fashion_serif",
            name = "Editorial Vogue Serif",
            tagline = "Playfair Display · Oswald",
            isArabic = false,
            titleFont = KineticFont.PLAYFAIR_DISPLAY,
            titleWeight = 800,
            titleSize = 110f,
            subFont = KineticFont.OSWALD,
            subWeight = 600,
            subSize = 64f
        )
    )

    val textStylePresets: List<TextStylePreset> = listOf(
        TextStylePreset(
            id = "style_sculpted_silver",
            name = "Sculpted Silver",
            badgeTag = "METALLIC",
            primaryColorHex = 0xFFE8EEF5.toInt(),
            previewBgHex = 0xFF10141C.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.METALLIC_TEXTURE,
                fillOpacity = 1f,
                gradientStartHex = 0xFFFFFFFF.toInt(),
                gradientMidHex = 0xFFB8C4D4.toInt(),
                gradientEndHex = 0xFF6B778C.toInt(),
                gradientAngleDeg = 82f,
                strokeEnabled = true,
                strokeWidth = 2.2f,
                strokeColorHex = 0xFF2B3240.toInt(),
                shadowEnabled = true,
                shadowOffsetX = 0f,
                shadowOffsetY = 10f,
                shadowBlur = 18f,
                shadowColorHex = 0xCC000000.toInt(),
                appliedPresetId = "style_sculpted_silver"
            )
        ),
        TextStylePreset(
            id = "style_editorial_ink",
            name = "Editorial Ink",
            badgeTag = "MINIMAL",
            primaryColorHex = 0xFF1A1B1E.toInt(),
            previewBgHex = 0xFFF3EFE6.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 1f,
                strokeEnabled = false,
                shadowEnabled = false,
                hardShadowEnabled = false,
                glowEnabled = false,
                badgeEnabled = false,
                appliedPresetId = "style_editorial_ink"
            )
        ),
        TextStylePreset(
            id = "style_gold_cinema",
            name = "Gold Cinema",
            badgeTag = "LUXURY",
            primaryColorHex = 0xFFFFD670.toInt(),
            previewBgHex = 0xFF0E0B07.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.LINEAR_GRADIENT,
                fillOpacity = 1f,
                gradientStartHex = 0xFFFFF4C2.toInt(),
                gradientMidHex = 0xFFE5B342.toInt(),
                gradientEndHex = 0xFF9E6B18.toInt(),
                gradientAngleDeg = 75f,
                strokeEnabled = true,
                strokeWidth = 1.8f,
                strokeColorHex = 0xFF4F3308.toInt(),
                shadowEnabled = true,
                shadowOffsetX = 0f,
                shadowOffsetY = 8f,
                shadowBlur = 16f,
                shadowColorHex = 0xD0000000.toInt(),
                glowEnabled = true,
                glowRadius = 24f,
                glowIntensity = 0.55f,
                glowColorHex = 0xFFFFC145.toInt(),
                appliedPresetId = "style_gold_cinema"
            )
        ),
        TextStylePreset(
            id = "style_hollow_neon",
            name = "Hollow Neon",
            badgeTag = "OUTLINE",
            primaryColorHex = 0xFF00E5FF.toInt(),
            previewBgHex = 0xFF070B14.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 0f,
                strokeEnabled = true,
                strokeWidth = 5.5f,
                strokeColorHex = 0xFF00E5FF.toInt(),
                glowEnabled = true,
                glowRadius = 28f,
                glowIntensity = 0.92f,
                glowColorHex = 0xFF00E5FF.toInt(),
                appliedPresetId = "style_hollow_neon"
            )
        ),
        TextStylePreset(
            id = "style_doc_highlight",
            name = "Doc Highlight Bar",
            badgeTag = "BADGE",
            primaryColorHex = 0xFF0B0E14.toInt(),
            previewBgHex = 0xFF161A22.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 1f,
                badgeEnabled = true,
                badgeColorHex = 0xFFFFB300.toInt(),
                badgeOpacity = 0.96f,
                badgePaddingX = 28f,
                badgePaddingY = 12f,
                badgeCornerRadius = 6f,
                badgeWipeWidth = 1f,
                appliedPresetId = "style_doc_highlight"
            )
        ),
        TextStylePreset(
            id = "style_brutalist_shadow",
            name = "Brutalist Shadow",
            badgeTag = "RETRO",
            primaryColorHex = 0xFFFFFFFF.toInt(),
            previewBgHex = 0xFF14111A.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 1f,
                strokeEnabled = true,
                strokeWidth = 4.5f,
                strokeColorHex = 0xFF0B0D12.toInt(),
                hardShadowEnabled = true,
                hardShadowOffsetX = 9f,
                hardShadowOffsetY = 9f,
                hardShadowColorHex = 0xFFFF4D6D.toInt(),
                appliedPresetId = "style_brutalist_shadow"
            )
        ),
        TextStylePreset(
            id = "style_soft_glass",
            name = "Soft Glass",
            badgeTag = "FROST",
            primaryColorHex = 0xFFFFFFFF.toInt(),
            previewBgHex = 0xFF182236.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 0.92f,
                strokeEnabled = true,
                strokeWidth = 1.6f,
                strokeColorHex = 0xAAFFFFFF.toInt(),
                badgeEnabled = true,
                badgeColorHex = 0xFF283A5E.toInt(),
                badgeOpacity = 0.54f,
                badgePaddingX = 32f,
                badgePaddingY = 16f,
                badgeCornerRadius = 22f,
                glowEnabled = true,
                glowRadius = 18f,
                glowIntensity = 0.42f,
                glowColorHex = 0xFF8BE9FD.toInt(),
                appliedPresetId = "style_soft_glass"
            )
        ),
        TextStylePreset(
            id = "style_reels_punch",
            name = "High-Contrast Reels",
            badgeTag = "REELS",
            primaryColorHex = 0xFFFFE135.toInt(),
            previewBgHex = 0xFF121212.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 1f,
                strokeEnabled = true,
                strokeWidth = 7f,
                strokeColorHex = 0xFF000000.toInt(),
                shadowEnabled = true,
                shadowOffsetX = 0f,
                shadowOffsetY = 9f,
                shadowBlur = 12f,
                shadowColorHex = 0xE6000000.toInt(),
                appliedPresetId = "style_reels_punch"
            )
        ),
        TextStylePreset(
            id = "style_paper_print",
            name = "Paper Press Print",
            badgeTag = "TEXTURE",
            primaryColorHex = 0xFFF5EBD6.toInt(),
            previewBgHex = 0xFF1C1713.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.PAPER_TEXTURE,
                fillOpacity = 1f,
                gradientStartHex = 0xFFF8F0DD.toInt(),
                gradientMidHex = 0xFFE2D3B5.toInt(),
                gradientEndHex = 0xFFC5B18B.toInt(),
                shadowEnabled = true,
                shadowOffsetX = 4f,
                shadowOffsetY = 6f,
                shadowBlur = 10f,
                shadowColorHex = 0xAA000000.toInt(),
                appliedPresetId = "style_paper_print"
            )
        ),
        TextStylePreset(
            id = "style_cyber_acid",
            name = "Cyber Acid Chrome",
            badgeTag = "NEON",
            primaryColorHex = 0xFFC8FF00.toInt(),
            previewBgHex = 0xFF080A12.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.LINEAR_GRADIENT,
                fillOpacity = 1f,
                gradientStartHex = 0xFFD9FF00.toInt(),
                gradientMidHex = 0xFF00F5A0.toInt(),
                gradientEndHex = 0xFF00D9F5.toInt(),
                gradientAngleDeg = 22f,
                strokeEnabled = true,
                strokeWidth = 3f,
                strokeColorHex = 0xFF0A0F14.toInt(),
                glowEnabled = true,
                glowRadius = 24f,
                glowIntensity = 0.72f,
                glowColorHex = 0xFF00F5A0.toInt(),
                appliedPresetId = "style_cyber_acid"
            )
        ),
        TextStylePreset(
            id = "style_crimson_broadcast",
            name = "Crimson Broadcast",
            badgeTag = "NEWS",
            primaryColorHex = 0xFFFFFFFF.toInt(),
            previewBgHex = 0xFF14090C.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 1f,
                badgeEnabled = true,
                badgeColorHex = 0xFFD90429.toInt(),
                badgeOpacity = 0.96f,
                badgePaddingX = 30f,
                badgePaddingY = 12f,
                badgeCornerRadius = 4f,
                shadowEnabled = true,
                shadowOffsetX = 2f,
                shadowOffsetY = 4f,
                shadowBlur = 8f,
                shadowColorHex = 0x99000000.toInt(),
                appliedPresetId = "style_crimson_broadcast"
            )
        ),
        TextStylePreset(
            id = "style_obsidian_ghost",
            name = "Obsidian Ghost",
            badgeTag = "HOLLOW",
            primaryColorHex = 0xFFFFFFFF.toInt(),
            previewBgHex = 0xFF0B0D12.toInt(),
            style = TextStyleConfig(
                fillMode = TextFillMode.SOLID,
                fillOpacity = 0.18f,
                strokeEnabled = true,
                strokeWidth = 4.2f,
                strokeColorHex = 0xFFE2E8F0.toInt(),
                glowEnabled = true,
                glowRadius = 18f,
                glowIntensity = 0.45f,
                glowColorHex = 0xFFFFFFFF.toInt(),
                appliedPresetId = "style_obsidian_ghost"
            )
        )
    )

    val colorPalettes: List<StudioColorPalette> = listOf(
        StudioColorPalette(
            id = "pal_noir_spotlight",
            name = "Noir Spotlight",
            moodTag = "CINEMATIC",
            bgHex = 0xFF090B10.toInt(),
            primaryTextHex = 0xFFF5F3EE.toInt(),
            accentTextHex = 0xFFFFB74D.toInt(),
            shapeHighlightHex = 0xFF2C2418.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.SPOTLIGHT_STAGE,
                seed = 1042,
                baseColorHex = 0xFF090B10.toInt(),
                spotlightColorHex = 0xFFFFDCA8.toInt(),
                spotlightPosX = 0.50f,
                spotlightPosY = -0.10f,
                spotlightAngleDeg = 90f,
                spotlightSpreadDeg = 44f,
                spotlightIntensity = 0.72f,
                spotlightDustEnabled = true,
                spotlightDustDensity = 0.62f,
                filmGrainIntensity = 0.16f,
                vignetteIntensity = 0.56f
            )
        ),
        StudioColorPalette(
            id = "pal_warm_documentary",
            name = "Warm Documentary",
            moodTag = "DOCU",
            bgHex = 0xFF17120E.toInt(),
            primaryTextHex = 0xFFF4EBD9.toInt(),
            accentTextHex = 0xFFE07A5F.toInt(),
            shapeHighlightHex = 0xFFD9822B.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.SPOTLIGHT_STAGE,
                seed = 2088,
                baseColorHex = 0xFF17120E.toInt(),
                spotlightColorHex = 0xFFE8B478.toInt(),
                spotlightPosX = 0.28f,
                spotlightPosY = -0.05f,
                spotlightAngleDeg = 74f,
                spotlightSpreadDeg = 54f,
                spotlightIntensity = 0.58f,
                spotlightDustEnabled = true,
                spotlightDustDensity = 0.45f,
                gridPattern = MotionGridPattern.KINETIC_LINES,
                gridColorHex = 0xFFE07A5F.toInt(),
                gridOpacity = 0.10f,
                gridOverlayEnabled = true,
                filmGrainIntensity = 0.24f,
                vignetteIntensity = 0.52f
            )
        ),
        StudioColorPalette(
            id = "pal_swiss_cream",
            name = "Swiss Editorial Cream",
            moodTag = "EDITORIAL",
            bgHex = 0xFFF3EFE6.toInt(),
            primaryTextHex = 0xFF18191C.toInt(),
            accentTextHex = 0xFFD92B2B.toInt(),
            shapeHighlightHex = 0xFFE53935.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.MOTION_GRID,
                seed = 3091,
                baseColorHex = 0xFFF3EFE6.toInt(),
                gridPattern = MotionGridPattern.BLUEPRINT,
                gridColorHex = 0xFF2B2D35.toInt(),
                gridSpacing = 78f,
                gridOpacity = 0.11f,
                gridPanSpeed = 8f,
                filmGrainIntensity = 0.12f,
                vignetteIntensity = 0.14f
            )
        ),
        StudioColorPalette(
            id = "pal_cyber_acid",
            name = "Cyber Acid",
            moodTag = "NEON",
            bgHex = 0xFF070811.toInt(),
            primaryTextHex = 0xFFD9FF00.toInt(),
            accentTextHex = 0xFF00E5FF.toInt(),
            shapeHighlightHex = 0xFF7C4DFF.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.GRADIENT_AURA,
                seed = 4019,
                baseColorHex = 0xFF070811.toInt(),
                auraColor1Hex = 0xFF00E5FF.toInt(),
                auraColor2Hex = 0xFF7C4DFF.toInt(),
                auraColor3Hex = 0xFFC6FF00.toInt(),
                auraColor4Hex = 0xFFFF2A85.toInt(),
                auraSpeed = 0.65f,
                auraIntensity = 0.55f,
                gridPattern = MotionGridPattern.DOT_MATRIX,
                gridColorHex = 0xFF00E5FF.toInt(),
                gridOpacity = 0.18f,
                gridOverlayEnabled = true,
                filmGrainIntensity = 0.08f,
                vignetteIntensity = 0.44f
            )
        ),
        StudioColorPalette(
            id = "pal_deep_ocean",
            name = "Deep Ocean",
            moodTag = "ATMOSPHERIC",
            bgHex = 0xFF05131F.toInt(),
            primaryTextHex = 0xFFE6F7FF.toInt(),
            accentTextHex = 0xFF2EE6D6.toInt(),
            shapeHighlightHex = 0xFF0D4F6B.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.GRADIENT_AURA,
                seed = 5102,
                baseColorHex = 0xFF05131F.toInt(),
                auraColor1Hex = 0xFF0077B6.toInt(),
                auraColor2Hex = 0xFF00B4D8.toInt(),
                auraColor3Hex = 0xFF023E8A.toInt(),
                auraColor4Hex = 0xFF2EE6D6.toInt(),
                auraSpeed = 0.35f,
                auraIntensity = 0.64f,
                filmGrainIntensity = 0.10f,
                vignetteIntensity = 0.42f
            )
        ),
        StudioColorPalette(
            id = "pal_obsidian_gold",
            name = "Obsidian & Gold",
            moodTag = "LUXURY",
            bgHex = 0xFF080706.toInt(),
            primaryTextHex = 0xFFFFD670.toInt(),
            accentTextHex = 0xFFFDF7E7.toInt(),
            shapeHighlightHex = 0xFFB8862D.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.SPOTLIGHT_STAGE,
                seed = 6204,
                baseColorHex = 0xFF080706.toInt(),
                spotlightColorHex = 0xFFFFCC5C.toInt(),
                spotlightPosX = 0.52f,
                spotlightPosY = -0.12f,
                spotlightAngleDeg = 92f,
                spotlightSpreadDeg = 38f,
                spotlightIntensity = 0.68f,
                spotlightDustEnabled = true,
                spotlightDustDensity = 0.72f,
                filmGrainIntensity = 0.14f,
                vignetteIntensity = 0.58f
            )
        ),
        StudioColorPalette(
            id = "pal_crimson_impact",
            name = "Crimson Impact",
            moodTag = "BOLD REELS",
            bgHex = 0xFF100608.toInt(),
            primaryTextHex = 0xFFFFFFFF.toInt(),
            accentTextHex = 0xFFFF2E4C.toInt(),
            shapeHighlightHex = 0xFFD90429.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.MOTION_GRID,
                seed = 7315,
                baseColorHex = 0xFF100608.toInt(),
                gridPattern = MotionGridPattern.PERSPECTIVE,
                gridColorHex = 0xFFFF2E4C.toInt(),
                gridSpacing = 66f,
                gridOpacity = 0.28f,
                gridPanSpeed = 28f,
                filmGrainIntensity = 0.14f,
                vignetteIntensity = 0.48f
            )
        ),
        StudioColorPalette(
            id = "pal_clean_minimal",
            name = "Clean Minimal",
            moodTag = "MINIMAL",
            bgHex = 0xFFEEF2F7.toInt(),
            primaryTextHex = 0xFF111827.toInt(),
            accentTextHex = 0xFF2563EB.toInt(),
            shapeHighlightHex = 0xFFDBEAFE.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.MOTION_GRID,
                seed = 8420,
                baseColorHex = 0xFFEEF2F7.toInt(),
                gridPattern = MotionGridPattern.DOT_MATRIX,
                gridColorHex = 0xFF64748B.toInt(),
                gridSpacing = 54f,
                gridOpacity = 0.22f,
                gridPanSpeed = 6f,
                filmGrainIntensity = 0.03f,
                vignetteIntensity = 0.08f
            )
        ),
        StudioColorPalette(
            id = "pal_sunset_vapor",
            name = "Sunset Vapor",
            moodTag = "VIBRANT",
            bgHex = 0xFF140B24.toInt(),
            primaryTextHex = 0xFFFFF1E6.toInt(),
            accentTextHex = 0xFFFF6B6B.toInt(),
            shapeHighlightHex = 0xFFFF9F1C.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.GRADIENT_AURA,
                seed = 9533,
                baseColorHex = 0xFF140B24.toInt(),
                auraColor1Hex = 0xFFFF5E7E.toInt(),
                auraColor2Hex = 0xFF9B5DE5.toInt(),
                auraColor3Hex = 0xFFFF9F1C.toInt(),
                auraColor4Hex = 0xFF00BBF9.toInt(),
                auraSpeed = 0.52f,
                auraIntensity = 0.66f,
                filmGrainIntensity = 0.12f,
                vignetteIntensity = 0.36f
            )
        ),
        StudioColorPalette(
            id = "pal_emerald_broadcast",
            name = "Emerald Broadcast",
            moodTag = "TECH",
            bgHex = 0xFF061410.toInt(),
            primaryTextHex = 0xFFF2FFF9.toInt(),
            accentTextHex = 0xFF10F5A2.toInt(),
            shapeHighlightHex = 0xFF0B6E4F.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.MOTION_GRID,
                seed = 10644,
                baseColorHex = 0xFF061410.toInt(),
                gridPattern = MotionGridPattern.KINETIC_LINES,
                gridColorHex = 0xFF10F5A2.toInt(),
                gridSpacing = 62f,
                gridOpacity = 0.22f,
                gridPanSpeed = 24f,
                filmGrainIntensity = 0.09f,
                vignetteIntensity = 0.42f
            )
        ),
        StudioColorPalette(
            id = "pal_desert_arabic",
            name = "Desert Sand Heritage",
            moodTag = "ARABIC LUXE",
            bgHex = 0xFF1A140F.toInt(),
            primaryTextHex = 0xFFF6ECD9.toInt(),
            accentTextHex = 0xFFDAA54B.toInt(),
            shapeHighlightHex = 0xFF8C5A2B.toInt(),
            stageBackground = StageBackgroundConfig(
                type = StageBackgroundType.SPOTLIGHT_STAGE,
                seed = 11755,
                baseColorHex = 0xFF1A140F.toInt(),
                spotlightColorHex = 0xFFF2C97D.toInt(),
                spotlightPosX = 0.72f,
                spotlightPosY = -0.06f,
                spotlightAngleDeg = 112f,
                spotlightSpreadDeg = 52f,
                spotlightIntensity = 0.62f,
                spotlightDustEnabled = true,
                spotlightDustDensity = 0.58f,
                filmGrainIntensity = 0.18f,
                vignetteIntensity = 0.48f
            )
        )
    )
}
