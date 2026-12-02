package com.example.studio.model

import android.net.Uri
import androidx.annotation.FontRes
import com.example.R

enum class FontCategory(val label: String, val shortLabel: String) {
    ARABIC_DISPLAY("Arabic Display & Bold", "AR Bold"),
    ARABIC_EDITORIAL("Arabic Editorial & Classic", "AR Classic"),
    ENGLISH_CINEMA("English Cinema & Editorial", "EN Cinema")
}

enum class KineticFont(
    val displayName: String,
    val aePostScriptName: String,
    @FontRes val fontRes: Int,
    val supportsArabic: Boolean,
    val category: FontCategory,
    val samplePreview: String
) {
    // Arabic Display & Bold
    CAIRO("Cairo", "Cairo-Bold", R.font.cairo, true, FontCategory.ARABIC_DISPLAY, "حركة سريعة"),
    ALEXANDRIA("Alexandria", "Alexandria-Bold", R.font.alexandria, true, FontCategory.ARABIC_DISPLAY, "تصميم حديث"),
    TAJAWAL("Tajawal", "Tajawal-Bold", R.font.tajawal, true, FontCategory.ARABIC_DISPLAY, "عنوان جريء"),
    CHANGA("Changa", "Changa-Bold", R.font.changa, true, FontCategory.ARABIC_DISPLAY, "إيقاع قوي"),
    LALEZAR("Lalezar", "Lalezar-Regular", R.font.lalezar, true, FontCategory.ARABIC_DISPLAY, "صدمة بصرية"),
    READEX_PRO("Readex Pro", "ReadexPro-Bold", R.font.readex_pro, true, FontCategory.ARABIC_DISPLAY, "وضوح فائق"),
    IBM_PLEX_SANS_ARABIC("IBM Plex Arabic", "IBMPlexSansArabic-Bold", R.font.ibm_plex_sans_arabic, true, FontCategory.ARABIC_DISPLAY, "وثائقي تقني"),
    RUBIK("Rubik", "Rubik-Bold", R.font.rubik, true, FontCategory.ARABIC_DISPLAY, "أسلوب ريلز"),

    // Arabic Editorial & Classic
    AMIRI("Amiri", "Amiri-Bold", R.font.amiri, true, FontCategory.ARABIC_EDITORIAL, "أصالة وجمال"),
    REEM_KUFI("Reem Kufi", "ReemKufi-Bold", R.font.reem_kufi, true, FontCategory.ARABIC_EDITORIAL, "خط كوفي"),
    AREF_RUQAA("Aref Ruqaa", "ArefRuqaa-Bold", R.font.aref_ruqaa, true, FontCategory.ARABIC_EDITORIAL, "فن الرقعة"),
    MARKAZI_TEXT("Markazi Text", "MarkaziText-Bold", R.font.markazi_text, true, FontCategory.ARABIC_EDITORIAL, "مجلة فنية"),

    // English Cinema, Editorial & Bold
    MONTSERRAT("Montserrat", "Montserrat-Bold", R.font.montserrat, false, FontCategory.ENGLISH_CINEMA, "KINETIC"),
    ANTON("Anton", "Anton-Regular", R.font.anton, false, FontCategory.ENGLISH_CINEMA, "IMPACT"),
    BEBAS_NEUE("Bebas Neue", "BebasNeue-Regular", R.font.bebas_neue, false, FontCategory.ENGLISH_CINEMA, "CINEMA"),
    OSWALD("Oswald", "Oswald-Bold", R.font.oswald, false, FontCategory.ENGLISH_CINEMA, "HEADLINE"),
    CINZEL("Cinzel", "Cinzel-Bold", R.font.cinzel, false, FontCategory.ENGLISH_CINEMA, "EPIC FILM"),
    PLAYFAIR_DISPLAY("Playfair Display", "PlayfairDisplay-Bold", R.font.playfair_display, false, FontCategory.ENGLISH_CINEMA, "Editorial"),
    SPACE_GROTESK("Space Grotesk", "SpaceGrotesk-Bold", R.font.space_grotesk, false, FontCategory.ENGLISH_CINEMA, "FUTURE"),
    SYNE("Syne", "Syne-Bold", R.font.syne, false, FontCategory.ENGLISH_CINEMA, "AVANT"),
    INTER("Inter", "Inter-Bold", R.font.inter, false, FontCategory.ENGLISH_CINEMA, "Clean Sub")
}

data class CustomFontEntry(
    val id: String,
    val familyName: String,
    val aePostScriptName: String,
    val fileName: String,
    val localPath: String
)

// --- Module 2: Rich Text Appearance & Reusable Text Styling ---

enum class TextFillMode(val label: String) {
    SOLID("Solid"),
    LINEAR_GRADIENT("Linear Grad"),
    RADIAL_GRADIENT("Radial Grad"),
    METALLIC_TEXTURE("Metallic"),
    PAPER_TEXTURE("Paper Ink")
}

data class TextStyleConfig(
    val fillMode: TextFillMode = TextFillMode.SOLID,
    val fillOpacity: Float = 1f,
    val gradientStartHex: Int = 0xFFFFFFFF.toInt(),
    val gradientMidHex: Int? = null,
    val gradientEndHex: Int = 0xFF00E5FF.toInt(),
    val gradientAngleDeg: Float = 35f,
    val gradientOffset: Float = 0f,
    val gradientAngleKeyframes: List<ScalarKeyframe> = emptyList(),
    val gradientOffsetKeyframes: List<ScalarKeyframe> = emptyList(),
    // Outline / Stroke
    val strokeEnabled: Boolean = false,
    val strokeWidth: Float = 4f,
    val strokeColorHex: Int = 0xFF000000.toInt(),
    // Soft Drop Shadow
    val shadowEnabled: Boolean = false,
    val shadowOffsetX: Float = 4f,
    val shadowOffsetY: Float = 8f,
    val shadowBlur: Float = 14f,
    val shadowColorHex: Int = 0xB8000000.toInt(),
    // Hard Retro Offset Shadow
    val hardShadowEnabled: Boolean = false,
    val hardShadowOffsetX: Float = 8f,
    val hardShadowOffsetY: Float = 8f,
    val hardShadowColorHex: Int = 0xFFFF5252.toInt(),
    // Multi-Pass Neon / Cinematic Glow
    val glowEnabled: Boolean = false,
    val glowRadius: Float = 22f,
    val glowIntensity: Float = 0.78f,
    val glowColorHex: Int? = null,
    // Highlight / Badge Box
    val badgeEnabled: Boolean = false,
    val badgeColorHex: Int = 0xFFFFB300.toInt(),
    val badgeOpacity: Float = 0.94f,
    val badgePaddingX: Float = 26f,
    val badgePaddingY: Float = 12f,
    val badgeCornerRadius: Float = 10f,
    val badgeWipeWidth: Float = 1f,
    val badgeWipeKeyframes: List<ScalarKeyframe> = emptyList(),
    val appliedPresetId: String? = null
)

// --- Module 3: Dynamic Stage Background Studio (100% Deterministic) ---

enum class StageBackgroundType(val label: String) {
    SOLID("Solid"),
    SPOTLIGHT_STAGE("Spotlight"),
    GRADIENT_AURA("Aura Mesh"),
    MOTION_GRID("Motion Grid"),
    CUSTOM_IMAGE("Image")
}

enum class MotionGridPattern(val label: String) {
    BLUEPRINT("Blueprint"),
    DOT_MATRIX("Dot Matrix"),
    PERSPECTIVE("Perspective"),
    KINETIC_LINES("Kinetic Lines")
}

enum class ImageScaleMode(val label: String) {
    COVER("Cover"),
    CONTAIN("Fit"),
    FILL("Stretch")
}

data class SpotlightKeyframe(
    val id: String,
    val timeSec: Float,
    val posX: Float = 0.5f,
    val posY: Float = -0.05f,
    val angleDeg: Float = 90f,
    val spreadDeg: Float = 44f,
    val intensity: Float = 0.72f
)

data class StageBackgroundConfig(
    val type: StageBackgroundType = StageBackgroundType.SPOTLIGHT_STAGE,
    val seed: Int = 1337,
    val baseColorHex: Int = 0xFF0A0D14.toInt(),
    // Cinematic Spotlight Stage
    val spotlightColorHex: Int = 0xFF8BE9FD.toInt(),
    val spotlightPosX: Float = 0.5f,
    val spotlightPosY: Float = -0.08f,
    val spotlightAngleDeg: Float = 90f,
    val spotlightSpreadDeg: Float = 46f,
    val spotlightIntensity: Float = 0.56f,
    val spotlightDustEnabled: Boolean = true,
    val spotlightDustDensity: Float = 0.48f,
    val spotlightKeyframes: List<SpotlightKeyframe> = emptyList(),
    // Animated Gradient Mesh / Aura (3-4 drifting orbs)
    val auraColor1Hex: Int = 0xFF00E5FF.toInt(),
    val auraColor2Hex: Int = 0xFF7C4DFF.toInt(),
    val auraColor3Hex: Int = 0xFFFF5252.toInt(),
    val auraColor4Hex: Int? = 0xFFFFB300.toInt(),
    val auraSpeed: Float = 0.45f,
    val auraIntensity: Float = 0.58f,
    // Editorial & Motion Grids
    val gridPattern: MotionGridPattern = MotionGridPattern.BLUEPRINT,
    val gridColorHex: Int = 0xFF00E5FF.toInt(),
    val gridSpacing: Float = 72f,
    val gridOpacity: Float = 0.20f,
    val gridPanSpeed: Float = 16f,
    val gridOverlayEnabled: Boolean = false,
    // Custom Image Background
    val imageLocalPath: String? = null,
    val imageDisplayName: String? = null,
    val imageScaleMode: ImageScaleMode = ImageScaleMode.COVER,
    val imageBlurRadius: Float = 0f,
    val imageTintColorHex: Int = 0xFF000000.toInt(),
    val imageDarkenOpacity: Float = 0.42f,
    val imageKenBurnsEnabled: Boolean = true,
    val imageKenBurnsSpeed: Float = 0.14f,
    // Global Finishing Overlay (100% deterministic from t + seed)
    val filmGrainIntensity: Float = 0.08f,
    val vignetteIntensity: Float = 0.36f
)

enum class ExportBackgroundOverride(val label: String) {
    USE_STAGE("Stage Background"),
    TRANSPARENT_ALPHA("Transparent Alpha"),
    CHROMA_GREEN("Chroma Green"),
    SOLID_COLOR("Solid Color")
}

// --- Transform Tracks & Keyframes ---

enum class TransformTrack(val shortcutKey: String, val label: String) {
    POSITION("P", "Position"),
    SCALE("S", "Scale"),
    ROTATION("R", "Rotation"),
    OPACITY("T", "Opacity")
}

data class ScalarKeyframe(
    val id: String,
    val timeSec: Float,
    val value: Float
)

data class CubicBezierSpec(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val label: String = "Custom"
)

data class SelectedKeyframeRef(
    val blockId: String,
    val track: TransformTrack,
    val keyframeId: String
)

enum class LinkRelation(val label: String, val shortBadge: String) {
    ORIGIN("Origin Anchor", "ROOT"),
    NEXT_TO("Next To Prev", "NEXT"),
    BELOW("Below Prev", "BELOW"),
    ABOVE("Above Prev", "ABOVE"),
    ROTATED_90_SIDE("Rotated 90° Side", "90° SIDE"),
    REPLACE_PUSH("Replace / Push Out", "PUSH"),
    FREE_CANVAS("Free / Layout", "FREE")
}

enum class EnterAnimation(val label: String) {
    MASK_REVEAL_UP("Mask Wipe Up"),
    MASK_REVEAL_DOWN("Mask Wipe Down"),
    MASK_REVEAL_LEFT("Mask Wipe Left"),
    MASK_REVEAL_RIGHT("Mask Wipe Right"),
    HEAVY_SLAM("Heavy Slam"),
    KINETIC_PUSH("Kinetic Push")
}

enum class BreakExitAnimation(val label: String) {
    NONE("Stay Visible"),
    SLICE_HORIZONTAL("Slice Split (Horiz)"),
    SLICE_DIAGONAL("Slice Split (Diag)"),
    SHATTER_BREAK("Shatter / Break"),
    PUSH_OUT("Push Out"),
    MASK_WIPE_OUT("Mask Wipe Out")
}

// --- Destruction, Cracks & Breaking FX Suite (100% Deterministic, Manual, Keyframeable) ---

enum class LiquidDistortionMode(val label: String) {
    WAVE_RIPPLE("Wave Ripple"),
    VERTICAL_MELT("Vertical Melt")
}

enum class DestructionParam(val label: String) {
    // 1. Voronoi Shatter + Pre-Break Surface Cracks
    SHATTER_PROGRESS("Shatter Progress"),
    CRACK_SPREAD("Crack Spread"),
    CRACK_WIDTH("Crack Width"),
    SHATTER_FORCE("Explosion Force"),
    SHATTER_GRAVITY("Gravity"),
    SHATTER_SPIN("Spin / Torque"),
    SHATTER_Z_SCATTER("Z-Scatter Scale"),
    SHATTER_SHOCKWAVE_RADIUS("Shockwave Falloff"),
    // 2. Multi-Slice / Strips Cut
    SLICE_ANGLE("Cut Angle"),
    SLICE_GAP("Split Gap"),
    SLICE_ALTERNATE_SLIDE("Alternate Slide"),
    SLICE_STAGGER_SKEW("Stagger Skew"),
    SLICE_OPACITY_FALLOFF("Opacity Falloff"),
    // 3. Dust / Ash Particle Disintegration
    DUST_PROGRESS("Dissolve Progress"),
    DUST_WIPE_ANGLE("Wipe Angle"),
    DUST_EDGE_SOFTNESS("Edge Softness"),
    DUST_WIND_FORCE("Wind Force"),
    DUST_TURBULENCE("Turbulence"),
    DUST_PARTICLE_SIZE("Particle Size"),
    DUST_GRAVITY("Gravity"),
    // 4. Pro Glitch, RGB Split & Scanline Tear
    GLITCH_RGB_X("RGB Offset X"),
    GLITCH_RGB_Y("RGB Offset Y"),
    GLITCH_TEAR_INTENSITY("Scanline Tear"),
    GLITCH_BLOCK_DISPLACEMENT("Block Displace"),
    // 5. Liquid / Wave / Melt Distortion
    LIQUID_AMPLITUDE("Amplitude"),
    LIQUID_FREQUENCY("Frequency"),
    LIQUID_PHASE("Phase"),
    LIQUID_DRIP_PROGRESS("Drip Progress")
}

data class VoronoiShatterConfig(
    val enabled: Boolean = false,
    val seed: Int = 42,
    val shardCount: Int = 24,
    val impactX: Float = 0f,
    val impactY: Float = 0f,
    val crackSpread: Float = 0f,
    val crackWidth: Float = 2.6f,
    val crackColorHex: Int = 0xFF00E5FF.toInt(),
    val crackGlowEnabled: Boolean = true,
    val shatterProgress: Float = 0f,
    val explosionForce: Float = 420f,
    val gravity: Float = 760f,
    val spinTorque: Float = 240f,
    val zScatterScale: Float = 0.55f,
    val shockwaveRadius: Float = 0.75f,
    val keyframes: Map<DestructionParam, List<ScalarKeyframe>> = emptyMap()
)

data class MultiSliceConfig(
    val enabled: Boolean = false,
    val stripCount: Int = 6,
    val cutAngleDeg: Float = 0f,
    val splitGap: Float = 0f,
    val alternateSlide: Float = 0f,
    val staggerSkew: Float = 0f,
    val opacityFalloff: Float = 0f,
    val keyframes: Map<DestructionParam, List<ScalarKeyframe>> = emptyMap()
)

data class DustDisintegrationConfig(
    val enabled: Boolean = false,
    val seed: Int = 77,
    val dissolveProgress: Float = 0f,
    val wipeAngleDeg: Float = 0f,
    val edgeSoftness: Float = 0.28f,
    val windForce: Float = 180f,
    val turbulence: Float = 48f,
    val particleSize: Float = 3.2f,
    val gravity: Float = -60f,
    val keyframes: Map<DestructionParam, List<ScalarKeyframe>> = emptyMap()
)

data class ProGlitchConfig(
    val enabled: Boolean = false,
    val seed: Int = 108,
    val rgbOffsetX: Float = 0f,
    val rgbOffsetY: Float = 0f,
    val tearIntensity: Float = 0f,
    val glitchFps: Int = 12,
    val blockDisplacement: Float = 0f,
    val keyframes: Map<DestructionParam, List<ScalarKeyframe>> = emptyMap()
)

data class LiquidDistortionConfig(
    val enabled: Boolean = false,
    val seed: Int = 303,
    val mode: LiquidDistortionMode = LiquidDistortionMode.WAVE_RIPPLE,
    val amplitude: Float = 0f,
    val frequency: Float = 2.4f,
    val phase: Float = 0f,
    val dripProgress: Float = 0f,
    val keyframes: Map<DestructionParam, List<ScalarKeyframe>> = emptyMap()
)

data class DestructionFxConfig(
    val shatter: VoronoiShatterConfig = VoronoiShatterConfig(),
    val multiSlice: MultiSliceConfig = MultiSliceConfig(),
    val dust: DustDisintegrationConfig = DustDisintegrationConfig(),
    val glitch: ProGlitchConfig = ProGlitchConfig(),
    val liquid: LiquidDistortionConfig = LiquidDistortionConfig()
) {
    fun hasAnyActiveEffect(): Boolean =
        shatter.enabled || multiSlice.enabled || dust.enabled || glitch.enabled || liquid.enabled

    fun activeCount(): Int =
        (if (shatter.enabled) 1 else 0) +
            (if (multiSlice.enabled) 1 else 0) +
            (if (dust.enabled) 1 else 0) +
            (if (glitch.enabled) 1 else 0) +
            (if (liquid.enabled) 1 else 0)

    fun keyframesFor(param: DestructionParam): List<ScalarKeyframe> = when (param) {
        DestructionParam.SHATTER_PROGRESS,
        DestructionParam.CRACK_SPREAD,
        DestructionParam.CRACK_WIDTH,
        DestructionParam.SHATTER_FORCE,
        DestructionParam.SHATTER_GRAVITY,
        DestructionParam.SHATTER_SPIN,
        DestructionParam.SHATTER_Z_SCATTER,
        DestructionParam.SHATTER_SHOCKWAVE_RADIUS -> shatter.keyframes[param].orEmpty()

        DestructionParam.SLICE_ANGLE,
        DestructionParam.SLICE_GAP,
        DestructionParam.SLICE_ALTERNATE_SLIDE,
        DestructionParam.SLICE_STAGGER_SKEW,
        DestructionParam.SLICE_OPACITY_FALLOFF -> multiSlice.keyframes[param].orEmpty()

        DestructionParam.DUST_PROGRESS,
        DestructionParam.DUST_WIPE_ANGLE,
        DestructionParam.DUST_EDGE_SOFTNESS,
        DestructionParam.DUST_WIND_FORCE,
        DestructionParam.DUST_TURBULENCE,
        DestructionParam.DUST_PARTICLE_SIZE,
        DestructionParam.DUST_GRAVITY -> dust.keyframes[param].orEmpty()

        DestructionParam.GLITCH_RGB_X,
        DestructionParam.GLITCH_RGB_Y,
        DestructionParam.GLITCH_TEAR_INTENSITY,
        DestructionParam.GLITCH_BLOCK_DISPLACEMENT -> glitch.keyframes[param].orEmpty()

        DestructionParam.LIQUID_AMPLITUDE,
        DestructionParam.LIQUID_FREQUENCY,
        DestructionParam.LIQUID_PHASE,
        DestructionParam.LIQUID_DRIP_PROGRESS -> liquid.keyframes[param].orEmpty()
    }

    fun baseValueFor(param: DestructionParam): Float = when (param) {
        DestructionParam.SHATTER_PROGRESS -> shatter.shatterProgress
        DestructionParam.CRACK_SPREAD -> shatter.crackSpread
        DestructionParam.CRACK_WIDTH -> shatter.crackWidth
        DestructionParam.SHATTER_FORCE -> shatter.explosionForce
        DestructionParam.SHATTER_GRAVITY -> shatter.gravity
        DestructionParam.SHATTER_SPIN -> shatter.spinTorque
        DestructionParam.SHATTER_Z_SCATTER -> shatter.zScatterScale
        DestructionParam.SHATTER_SHOCKWAVE_RADIUS -> shatter.shockwaveRadius
        DestructionParam.SLICE_ANGLE -> multiSlice.cutAngleDeg
        DestructionParam.SLICE_GAP -> multiSlice.splitGap
        DestructionParam.SLICE_ALTERNATE_SLIDE -> multiSlice.alternateSlide
        DestructionParam.SLICE_STAGGER_SKEW -> multiSlice.staggerSkew
        DestructionParam.SLICE_OPACITY_FALLOFF -> multiSlice.opacityFalloff
        DestructionParam.DUST_PROGRESS -> dust.dissolveProgress
        DestructionParam.DUST_WIPE_ANGLE -> dust.wipeAngleDeg
        DestructionParam.DUST_EDGE_SOFTNESS -> dust.edgeSoftness
        DestructionParam.DUST_WIND_FORCE -> dust.windForce
        DestructionParam.DUST_TURBULENCE -> dust.turbulence
        DestructionParam.DUST_PARTICLE_SIZE -> dust.particleSize
        DestructionParam.DUST_GRAVITY -> dust.gravity
        DestructionParam.GLITCH_RGB_X -> glitch.rgbOffsetX
        DestructionParam.GLITCH_RGB_Y -> glitch.rgbOffsetY
        DestructionParam.GLITCH_TEAR_INTENSITY -> glitch.tearIntensity
        DestructionParam.GLITCH_BLOCK_DISPLACEMENT -> glitch.blockDisplacement
        DestructionParam.LIQUID_AMPLITUDE -> liquid.amplitude
        DestructionParam.LIQUID_FREQUENCY -> liquid.frequency
        DestructionParam.LIQUID_PHASE -> liquid.phase
        DestructionParam.LIQUID_DRIP_PROGRESS -> liquid.dripProgress
    }

    fun withBaseValue(param: DestructionParam, value: Float): DestructionFxConfig = when (param) {
        DestructionParam.SHATTER_PROGRESS -> copy(shatter = shatter.copy(shatterProgress = value))
        DestructionParam.CRACK_SPREAD -> copy(shatter = shatter.copy(crackSpread = value))
        DestructionParam.CRACK_WIDTH -> copy(shatter = shatter.copy(crackWidth = value))
        DestructionParam.SHATTER_FORCE -> copy(shatter = shatter.copy(explosionForce = value))
        DestructionParam.SHATTER_GRAVITY -> copy(shatter = shatter.copy(gravity = value))
        DestructionParam.SHATTER_SPIN -> copy(shatter = shatter.copy(spinTorque = value))
        DestructionParam.SHATTER_Z_SCATTER -> copy(shatter = shatter.copy(zScatterScale = value))
        DestructionParam.SHATTER_SHOCKWAVE_RADIUS -> copy(shatter = shatter.copy(shockwaveRadius = value))
        DestructionParam.SLICE_ANGLE -> copy(multiSlice = multiSlice.copy(cutAngleDeg = value))
        DestructionParam.SLICE_GAP -> copy(multiSlice = multiSlice.copy(splitGap = value))
        DestructionParam.SLICE_ALTERNATE_SLIDE -> copy(multiSlice = multiSlice.copy(alternateSlide = value))
        DestructionParam.SLICE_STAGGER_SKEW -> copy(multiSlice = multiSlice.copy(staggerSkew = value))
        DestructionParam.SLICE_OPACITY_FALLOFF -> copy(multiSlice = multiSlice.copy(opacityFalloff = value))
        DestructionParam.DUST_PROGRESS -> copy(dust = dust.copy(dissolveProgress = value))
        DestructionParam.DUST_WIPE_ANGLE -> copy(dust = dust.copy(wipeAngleDeg = value))
        DestructionParam.DUST_EDGE_SOFTNESS -> copy(dust = dust.copy(edgeSoftness = value))
        DestructionParam.DUST_WIND_FORCE -> copy(dust = dust.copy(windForce = value))
        DestructionParam.DUST_TURBULENCE -> copy(dust = dust.copy(turbulence = value))
        DestructionParam.DUST_PARTICLE_SIZE -> copy(dust = dust.copy(particleSize = value))
        DestructionParam.DUST_GRAVITY -> copy(dust = dust.copy(gravity = value))
        DestructionParam.GLITCH_RGB_X -> copy(glitch = glitch.copy(rgbOffsetX = value))
        DestructionParam.GLITCH_RGB_Y -> copy(glitch = glitch.copy(rgbOffsetY = value))
        DestructionParam.GLITCH_TEAR_INTENSITY -> copy(glitch = glitch.copy(tearIntensity = value))
        DestructionParam.GLITCH_BLOCK_DISPLACEMENT -> copy(glitch = glitch.copy(blockDisplacement = value))
        DestructionParam.LIQUID_AMPLITUDE -> copy(liquid = liquid.copy(amplitude = value))
        DestructionParam.LIQUID_FREQUENCY -> copy(liquid = liquid.copy(frequency = value))
        DestructionParam.LIQUID_PHASE -> copy(liquid = liquid.copy(phase = value))
        DestructionParam.LIQUID_DRIP_PROGRESS -> copy(liquid = liquid.copy(dripProgress = value))
    }

    fun withKeyframes(param: DestructionParam, list: List<ScalarKeyframe>): DestructionFxConfig {
        fun updateMap(m: Map<DestructionParam, List<ScalarKeyframe>>): Map<DestructionParam, List<ScalarKeyframe>> =
            if (list.isEmpty()) m - param else m + (param to list)

        return when (param) {
            DestructionParam.SHATTER_PROGRESS,
            DestructionParam.CRACK_SPREAD,
            DestructionParam.CRACK_WIDTH,
            DestructionParam.SHATTER_FORCE,
            DestructionParam.SHATTER_GRAVITY,
            DestructionParam.SHATTER_SPIN,
            DestructionParam.SHATTER_Z_SCATTER,
            DestructionParam.SHATTER_SHOCKWAVE_RADIUS -> copy(shatter = shatter.copy(keyframes = updateMap(shatter.keyframes)))

            DestructionParam.SLICE_ANGLE,
            DestructionParam.SLICE_GAP,
            DestructionParam.SLICE_ALTERNATE_SLIDE,
            DestructionParam.SLICE_STAGGER_SKEW,
            DestructionParam.SLICE_OPACITY_FALLOFF -> copy(multiSlice = multiSlice.copy(keyframes = updateMap(multiSlice.keyframes)))

            DestructionParam.DUST_PROGRESS,
            DestructionParam.DUST_WIPE_ANGLE,
            DestructionParam.DUST_EDGE_SOFTNESS,
            DestructionParam.DUST_WIND_FORCE,
            DestructionParam.DUST_TURBULENCE,
            DestructionParam.DUST_PARTICLE_SIZE,
            DestructionParam.DUST_GRAVITY -> copy(dust = dust.copy(keyframes = updateMap(dust.keyframes)))

            DestructionParam.GLITCH_RGB_X,
            DestructionParam.GLITCH_RGB_Y,
            DestructionParam.GLITCH_TEAR_INTENSITY,
            DestructionParam.GLITCH_BLOCK_DISPLACEMENT -> copy(glitch = glitch.copy(keyframes = updateMap(glitch.keyframes)))

            DestructionParam.LIQUID_AMPLITUDE,
            DestructionParam.LIQUID_FREQUENCY,
            DestructionParam.LIQUID_PHASE,
            DestructionParam.LIQUID_DRIP_PROGRESS -> copy(liquid = liquid.copy(keyframes = updateMap(liquid.keyframes)))
        }
    }

    fun allKeyframeTimes(): List<Float> = buildList {
        shatter.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        multiSlice.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        dust.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        glitch.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        liquid.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
    }

    fun shiftKeyframes(deltaSec: Float): DestructionFxConfig {
        fun shiftMap(m: Map<DestructionParam, List<ScalarKeyframe>>): Map<DestructionParam, List<ScalarKeyframe>> =
            if (m.isEmpty()) m else m.mapValues { (_, list) ->
                list.map { it.copy(timeSec = (it.timeSec + deltaSec).coerceAtLeast(0f)) }
            }
        return copy(
            shatter = shatter.copy(keyframes = shiftMap(shatter.keyframes)),
            multiSlice = multiSlice.copy(keyframes = shiftMap(multiSlice.keyframes)),
            dust = dust.copy(keyframes = shiftMap(dust.keyframes)),
            glitch = glitch.copy(keyframes = shiftMap(glitch.keyframes)),
            liquid = liquid.copy(keyframes = shiftMap(liquid.keyframes))
        )
    }
}

// --- Pro Motion, 2.5D Perspective & Kinetic Physics Suite (100% Deterministic, Manual, Keyframeable) ---

enum class RangeUnitMode(val label: String) {
    WORDS("Words"),
    LINES("Lines"),
    CHARACTERS("Chars (EN)")
}

enum class PushAxisMode(val label: String) {
    X("X Axis"),
    Y("Y Axis"),
    BOTH("X + Y")
}

enum class RevealContentMode(val label: String) {
    NORMAL("Standard"),
    TYPEWRITER("Typewriter"),
    NUMBER_COUNTER("Counter")
}

enum class TypewriterCursorStyle(val label: String) {
    LINE("Line |"),
    BLOCK("Block ▌"),
    NONE("No Cursor")
}

enum class ProMotionParam(val label: String) {
    // 1. 2.5D Perspective, Skew & 3D Extrusion
    SKEW_X("Skew X"),
    SKEW_Y("Skew Y"),
    TILT_X("Tilt X (3D Flip V)"),
    TILT_Y("Tilt Y (3D Flip H)"),
    PERSPECTIVE_STRENGTH("Perspective"),
    EXTRUDE_DEPTH("3D Extrude Depth"),
    EXTRUDE_ANGLE("Extrude Angle"),
    // 2. AE-Style Range Text Animator
    RANGE_START("Range Start"),
    RANGE_END("Range End"),
    RANGE_OFFSET("Range Offset"),
    RANGE_SMOOTHNESS("Smoothness"),
    RANGE_OFFSET_X("Unit Offset X"),
    RANGE_OFFSET_Y("Unit Offset Y"),
    RANGE_SCALE("Unit Scale"),
    RANGE_ROTATION("Unit Rotation"),
    RANGE_OPACITY("Unit Opacity"),
    RANGE_BLUR("Unit Blur"),
    // 3. Kinetic Echo / Ghost Trails
    ECHO_COPIES("Echo Copies"),
    ECHO_FRAME_DELAY("Frame Delay"),
    ECHO_OPACITY_DECAY("Opacity Decay"),
    // 4. Reveal Modes & Text on Arc
    TYPEWRITER_PROGRESS("Reveal Progress"),
    COUNTER_VALUE("Counter Value"),
    ARC_RADIUS("Curve Radius"),
    ARC_OFFSET("Path Offset")
}

data class Perspective3DConfig(
    val enabled: Boolean = false,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val perspectiveStrength: Float = 58f,
    val extrudeEnabled: Boolean = false,
    val extrudeDepth: Float = 16f,
    val extrudeAngleDeg: Float = 135f,
    val extrudeColorHex: Int = 0xFF1D2C4F.toInt(),
    val extrudeShadingGradient: Boolean = true,
    val keyframes: Map<ProMotionParam, List<ScalarKeyframe>> = emptyMap()
)

data class RangeAnimatorConfig(
    val enabled: Boolean = false,
    val unitMode: RangeUnitMode = RangeUnitMode.WORDS,
    val rangeStart: Float = 0f,
    val rangeEnd: Float = 100f,
    val rangeOffset: Float = 0f,
    val smoothness: Float = 38f,
    val offsetX: Float = 0f,
    val offsetY: Float = 56f,
    val scalePct: Float = 74f,
    val rotationDeg: Float = 0f,
    val opacityPct: Float = 0f,
    val blurPx: Float = 0f,
    val keyframes: Map<ProMotionParam, List<ScalarKeyframe>> = emptyMap()
)

data class SpringSolverConfig(
    val enabled: Boolean = false,
    val stiffness: Float = 180f,
    val damping: Float = 14f
)

data class AutoPushConfig(
    val enabled: Boolean = false,
    val targetBlockId: String? = null,
    val paddingPx: Float = 26f,
    val axis: PushAxisMode = PushAxisMode.X
)

data class EchoTrailConfig(
    val enabled: Boolean = false,
    val copies: Float = 5f,
    val frameDelay: Float = 2.0f,
    val opacityDecay: Float = 0.65f,
    val tintEnabled: Boolean = false,
    val tintColorHex: Int = 0xFF00E5FF.toInt(),
    val keyframes: Map<ProMotionParam, List<ScalarKeyframe>> = emptyMap()
)

data class RevealAndArcConfig(
    val revealMode: RevealContentMode = RevealContentMode.NORMAL,
    val typewriterProgress: Float = 100f,
    val cursorEnabled: Boolean = true,
    val cursorStyle: TypewriterCursorStyle = TypewriterCursorStyle.LINE,
    val counterValue: Float = 1000f,
    val counterPrefix: String = "",
    val counterSuffix: String = "+",
    val counterDecimals: Int = 0,
    val counterUseCommas: Boolean = true,
    val arcEnabled: Boolean = false,
    val arcRadius: Float = 340f,
    val arcOffsetDeg: Float = 0f,
    val keyframes: Map<ProMotionParam, List<ScalarKeyframe>> = emptyMap()
)

data class ProMotionConfig(
    val perspective: Perspective3DConfig = Perspective3DConfig(),
    val rangeAnimator: RangeAnimatorConfig = RangeAnimatorConfig(),
    val spring: SpringSolverConfig = SpringSolverConfig(),
    val autoPush: AutoPushConfig = AutoPushConfig(),
    val echo: EchoTrailConfig = EchoTrailConfig(),
    val revealAndArc: RevealAndArcConfig = RevealAndArcConfig()
) {
    fun activeCount(): Int =
        (if (perspective.enabled || perspective.extrudeEnabled) 1 else 0) +
            (if (rangeAnimator.enabled || spring.enabled) 1 else 0) +
            (if (autoPush.enabled || echo.enabled) 1 else 0) +
            (if (revealAndArc.revealMode != RevealContentMode.NORMAL || revealAndArc.arcEnabled) 1 else 0)

    fun hasCustomRasterPipeline(): Boolean =
        perspective.extrudeEnabled ||
            rangeAnimator.enabled ||
            revealAndArc.revealMode != RevealContentMode.NORMAL ||
            revealAndArc.arcEnabled

    fun keyframesFor(param: ProMotionParam): List<ScalarKeyframe> = when (param) {
        ProMotionParam.SKEW_X,
        ProMotionParam.SKEW_Y,
        ProMotionParam.TILT_X,
        ProMotionParam.TILT_Y,
        ProMotionParam.PERSPECTIVE_STRENGTH,
        ProMotionParam.EXTRUDE_DEPTH,
        ProMotionParam.EXTRUDE_ANGLE -> perspective.keyframes[param].orEmpty()

        ProMotionParam.RANGE_START,
        ProMotionParam.RANGE_END,
        ProMotionParam.RANGE_OFFSET,
        ProMotionParam.RANGE_SMOOTHNESS,
        ProMotionParam.RANGE_OFFSET_X,
        ProMotionParam.RANGE_OFFSET_Y,
        ProMotionParam.RANGE_SCALE,
        ProMotionParam.RANGE_ROTATION,
        ProMotionParam.RANGE_OPACITY,
        ProMotionParam.RANGE_BLUR -> rangeAnimator.keyframes[param].orEmpty()

        ProMotionParam.ECHO_COPIES,
        ProMotionParam.ECHO_FRAME_DELAY,
        ProMotionParam.ECHO_OPACITY_DECAY -> echo.keyframes[param].orEmpty()

        ProMotionParam.TYPEWRITER_PROGRESS,
        ProMotionParam.COUNTER_VALUE,
        ProMotionParam.ARC_RADIUS,
        ProMotionParam.ARC_OFFSET -> revealAndArc.keyframes[param].orEmpty()
    }

    fun baseValueFor(param: ProMotionParam): Float = when (param) {
        ProMotionParam.SKEW_X -> perspective.skewX
        ProMotionParam.SKEW_Y -> perspective.skewY
        ProMotionParam.TILT_X -> perspective.tiltX
        ProMotionParam.TILT_Y -> perspective.tiltY
        ProMotionParam.PERSPECTIVE_STRENGTH -> perspective.perspectiveStrength
        ProMotionParam.EXTRUDE_DEPTH -> perspective.extrudeDepth
        ProMotionParam.EXTRUDE_ANGLE -> perspective.extrudeAngleDeg
        ProMotionParam.RANGE_START -> rangeAnimator.rangeStart
        ProMotionParam.RANGE_END -> rangeAnimator.rangeEnd
        ProMotionParam.RANGE_OFFSET -> rangeAnimator.rangeOffset
        ProMotionParam.RANGE_SMOOTHNESS -> rangeAnimator.smoothness
        ProMotionParam.RANGE_OFFSET_X -> rangeAnimator.offsetX
        ProMotionParam.RANGE_OFFSET_Y -> rangeAnimator.offsetY
        ProMotionParam.RANGE_SCALE -> rangeAnimator.scalePct
        ProMotionParam.RANGE_ROTATION -> rangeAnimator.rotationDeg
        ProMotionParam.RANGE_OPACITY -> rangeAnimator.opacityPct
        ProMotionParam.RANGE_BLUR -> rangeAnimator.blurPx
        ProMotionParam.ECHO_COPIES -> echo.copies
        ProMotionParam.ECHO_FRAME_DELAY -> echo.frameDelay
        ProMotionParam.ECHO_OPACITY_DECAY -> echo.opacityDecay
        ProMotionParam.TYPEWRITER_PROGRESS -> revealAndArc.typewriterProgress
        ProMotionParam.COUNTER_VALUE -> revealAndArc.counterValue
        ProMotionParam.ARC_RADIUS -> revealAndArc.arcRadius
        ProMotionParam.ARC_OFFSET -> revealAndArc.arcOffsetDeg
    }

    fun withBaseValue(param: ProMotionParam, value: Float): ProMotionConfig = when (param) {
        ProMotionParam.SKEW_X -> copy(perspective = perspective.copy(skewX = value))
        ProMotionParam.SKEW_Y -> copy(perspective = perspective.copy(skewY = value))
        ProMotionParam.TILT_X -> copy(perspective = perspective.copy(tiltX = value))
        ProMotionParam.TILT_Y -> copy(perspective = perspective.copy(tiltY = value))
        ProMotionParam.PERSPECTIVE_STRENGTH -> copy(perspective = perspective.copy(perspectiveStrength = value))
        ProMotionParam.EXTRUDE_DEPTH -> copy(perspective = perspective.copy(extrudeDepth = value))
        ProMotionParam.EXTRUDE_ANGLE -> copy(perspective = perspective.copy(extrudeAngleDeg = value))
        ProMotionParam.RANGE_START -> copy(rangeAnimator = rangeAnimator.copy(rangeStart = value))
        ProMotionParam.RANGE_END -> copy(rangeAnimator = rangeAnimator.copy(rangeEnd = value))
        ProMotionParam.RANGE_OFFSET -> copy(rangeAnimator = rangeAnimator.copy(rangeOffset = value))
        ProMotionParam.RANGE_SMOOTHNESS -> copy(rangeAnimator = rangeAnimator.copy(smoothness = value))
        ProMotionParam.RANGE_OFFSET_X -> copy(rangeAnimator = rangeAnimator.copy(offsetX = value))
        ProMotionParam.RANGE_OFFSET_Y -> copy(rangeAnimator = rangeAnimator.copy(offsetY = value))
        ProMotionParam.RANGE_SCALE -> copy(rangeAnimator = rangeAnimator.copy(scalePct = value))
        ProMotionParam.RANGE_ROTATION -> copy(rangeAnimator = rangeAnimator.copy(rotationDeg = value))
        ProMotionParam.RANGE_OPACITY -> copy(rangeAnimator = rangeAnimator.copy(opacityPct = value))
        ProMotionParam.RANGE_BLUR -> copy(rangeAnimator = rangeAnimator.copy(blurPx = value))
        ProMotionParam.ECHO_COPIES -> copy(echo = echo.copy(copies = value))
        ProMotionParam.ECHO_FRAME_DELAY -> copy(echo = echo.copy(frameDelay = value))
        ProMotionParam.ECHO_OPACITY_DECAY -> copy(echo = echo.copy(opacityDecay = value))
        ProMotionParam.TYPEWRITER_PROGRESS -> copy(revealAndArc = revealAndArc.copy(typewriterProgress = value))
        ProMotionParam.COUNTER_VALUE -> copy(revealAndArc = revealAndArc.copy(counterValue = value))
        ProMotionParam.ARC_RADIUS -> copy(revealAndArc = revealAndArc.copy(arcRadius = value))
        ProMotionParam.ARC_OFFSET -> copy(revealAndArc = revealAndArc.copy(arcOffsetDeg = value))
    }

    fun withKeyframes(param: ProMotionParam, list: List<ScalarKeyframe>): ProMotionConfig {
        fun updateMap(m: Map<ProMotionParam, List<ScalarKeyframe>>): Map<ProMotionParam, List<ScalarKeyframe>> =
            if (list.isEmpty()) m - param else m + (param to list)

        return when (param) {
            ProMotionParam.SKEW_X,
            ProMotionParam.SKEW_Y,
            ProMotionParam.TILT_X,
            ProMotionParam.TILT_Y,
            ProMotionParam.PERSPECTIVE_STRENGTH,
            ProMotionParam.EXTRUDE_DEPTH,
            ProMotionParam.EXTRUDE_ANGLE -> copy(perspective = perspective.copy(keyframes = updateMap(perspective.keyframes)))

            ProMotionParam.RANGE_START,
            ProMotionParam.RANGE_END,
            ProMotionParam.RANGE_OFFSET,
            ProMotionParam.RANGE_SMOOTHNESS,
            ProMotionParam.RANGE_OFFSET_X,
            ProMotionParam.RANGE_OFFSET_Y,
            ProMotionParam.RANGE_SCALE,
            ProMotionParam.RANGE_ROTATION,
            ProMotionParam.RANGE_OPACITY,
            ProMotionParam.RANGE_BLUR -> copy(rangeAnimator = rangeAnimator.copy(keyframes = updateMap(rangeAnimator.keyframes)))

            ProMotionParam.ECHO_COPIES,
            ProMotionParam.ECHO_FRAME_DELAY,
            ProMotionParam.ECHO_OPACITY_DECAY -> copy(echo = echo.copy(keyframes = updateMap(echo.keyframes)))

            ProMotionParam.TYPEWRITER_PROGRESS,
            ProMotionParam.COUNTER_VALUE,
            ProMotionParam.ARC_RADIUS,
            ProMotionParam.ARC_OFFSET -> copy(revealAndArc = revealAndArc.copy(keyframes = updateMap(revealAndArc.keyframes)))
        }
    }

    fun allKeyframeTimes(): List<Float> = buildList {
        perspective.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        rangeAnimator.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        echo.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        revealAndArc.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
    }

    fun shiftKeyframes(deltaSec: Float): ProMotionConfig {
        fun shiftMap(m: Map<ProMotionParam, List<ScalarKeyframe>>): Map<ProMotionParam, List<ScalarKeyframe>> =
            if (m.isEmpty()) m else m.mapValues { (_, list) ->
                list.map { it.copy(timeSec = (it.timeSec + deltaSec).coerceAtLeast(0f)) }
            }
        return copy(
            perspective = perspective.copy(keyframes = shiftMap(perspective.keyframes)),
            rangeAnimator = rangeAnimator.copy(keyframes = shiftMap(rangeAnimator.keyframes)),
            echo = echo.copy(keyframes = shiftMap(echo.keyframes)),
            revealAndArc = revealAndArc.copy(keyframes = shiftMap(revealAndArc.keyframes))
        )
    }
}

// =========================================================================
// CINEMATIC LIGHTING, BLEND MODES, CAMERA SHAKE, LENS BLUR & TRIM PATHS
// =========================================================================

enum class LayerBlendMode(val label: String, val aeEnum: String) {
    NORMAL("Normal", "BlendingMode.NORMAL"),
    SCREEN("Screen", "BlendingMode.SCREEN"),
    ADD("Add / Lighter", "BlendingMode.ADD"),
    MULTIPLY("Multiply", "BlendingMode.MULTIPLY"),
    OVERLAY("Overlay", "BlendingMode.OVERLAY"),
    HARD_LIGHT("Hard Light", "BlendingMode.HARD_LIGHT"),
    DIFFERENCE("Difference", "BlendingMode.DIFFERENCE"),
    EXCLUSION("Exclusion", "BlendingMode.EXCLUSION")
}

enum class DirectionalBlurMode(val label: String) {
    LINEAR("Linear"),
    ZOOM("Zoom")
}

enum class TrimPathShape(val label: String) {
    UNDERLINE("Underline"),
    DOUBLE_LINE("Double Line"),
    FRAME_BOX("Frame Box"),
    CORNER_BRACKETS("Brackets"),
    CIRCLE_HALO("Circle Halo"),
    CROSS_SLASH("Cross Slash")
}

enum class TrimLineCap(val label: String) {
    ROUND("Round"),
    BUTT("Flat"),
    SQUARE("Square")
}

enum class CinematicParam(val label: String) {
    // 1. Cinematic Light Sweep (CC Light Sweep style)
    SWEEP_POSITION("Sweep Position"),
    SWEEP_ANGLE("Sweep Angle"),
    SWEEP_WIDTH("Sweep Width"),
    SWEEP_SOFTNESS("Sweep Softness"),
    SWEEP_INTENSITY("Sweep Intensity"),
    // 2. Deterministic Camera / Layer Shake (Impact / Handheld)
    SHAKE_AMP_X("Amplitude X"),
    SHAKE_AMP_Y("Amplitude Y"),
    SHAKE_FREQUENCY("Frequency"),
    SHAKE_ROTATION("Rotation Shake"),
    // 3. Optical Lens Blur (Focus Pull & Directional / Radial Zoom)
    GAUSSIAN_BLUR("Gaussian Blur"),
    DIR_BLUR_AMOUNT("Dir / Zoom Blur"),
    DIR_BLUR_ANGLE("Blur Angle"),
    // 4. Vector Trim Paths
    TRIM_START("Trim Start"),
    TRIM_END("Trim End"),
    TRIM_OFFSET("Trim Offset"),
    TRIM_STROKE_WIDTH("Stroke Width"),
    TRIM_PADDING("Frame Padding")
}

data class LightSweepConfig(
    val enabled: Boolean = false,
    val positionPct: Float = 45f,
    val angleDeg: Float = 28f,
    val widthPct: Float = 24f,
    val softnessPct: Float = 46f,
    val intensityPct: Float = 92f,
    val colorHex: Int = 0xFFFFFFFF.toInt(),
    val keyframes: Map<CinematicParam, List<ScalarKeyframe>> = emptyMap()
)

data class DeterministicShakeConfig(
    val enabled: Boolean = false,
    val seed: Int = 42,
    val amplitudeX: Float = 18f,
    val amplitudeY: Float = 14f,
    val frequencyHz: Float = 8.5f,
    val rotationDeg: Float = 2.4f,
    val keyframes: Map<CinematicParam, List<ScalarKeyframe>> = emptyMap()
) {
    fun keyframesFor(param: CinematicParam): List<ScalarKeyframe> = keyframes[param].orEmpty()

    fun baseValueFor(param: CinematicParam): Float = when (param) {
        CinematicParam.SHAKE_AMP_X -> amplitudeX
        CinematicParam.SHAKE_AMP_Y -> amplitudeY
        CinematicParam.SHAKE_FREQUENCY -> frequencyHz
        CinematicParam.SHAKE_ROTATION -> rotationDeg
        else -> 0f
    }

    fun withBaseValue(param: CinematicParam, value: Float): DeterministicShakeConfig = when (param) {
        CinematicParam.SHAKE_AMP_X -> copy(amplitudeX = value)
        CinematicParam.SHAKE_AMP_Y -> copy(amplitudeY = value)
        CinematicParam.SHAKE_FREQUENCY -> copy(frequencyHz = value)
        CinematicParam.SHAKE_ROTATION -> copy(rotationDeg = value)
        else -> this
    }

    fun withKeyframes(param: CinematicParam, list: List<ScalarKeyframe>): DeterministicShakeConfig {
        val next = if (list.isEmpty()) keyframes - param else keyframes + (param to list)
        return copy(keyframes = next)
    }

    fun allKeyframeTimes(): List<Float> = keyframes.values.flatten().map { it.timeSec }

    fun shiftKeyframes(deltaSec: Float): DeterministicShakeConfig {
        if (keyframes.isEmpty()) return this
        return copy(
            keyframes = keyframes.mapValues { (_, list) ->
                list.map { it.copy(timeSec = (it.timeSec + deltaSec).coerceAtLeast(0f)) }
            }
        )
    }
}

data class LensBlurConfig(
    val enabled: Boolean = false,
    val gaussianRadius: Float = 0f,
    val directionalMode: DirectionalBlurMode = DirectionalBlurMode.LINEAR,
    val directionalAmount: Float = 0f,
    val directionalAngleDeg: Float = 0f,
    val keyframes: Map<CinematicParam, List<ScalarKeyframe>> = emptyMap()
)

data class TrimPathConfig(
    val enabled: Boolean = false,
    val shape: TrimPathShape = TrimPathShape.UNDERLINE,
    val trimStartPct: Float = 0f,
    val trimEndPct: Float = 100f,
    val trimOffsetDeg: Float = 0f,
    val strokeWidth: Float = 6f,
    val paddingPx: Float = 18f,
    val colorHex: Int = 0xFF00E5FF.toInt(),
    val lineCap: TrimLineCap = TrimLineCap.ROUND,
    val dashed: Boolean = false,
    val glowEnabled: Boolean = true,
    val behindText: Boolean = false,
    val keyframes: Map<CinematicParam, List<ScalarKeyframe>> = emptyMap()
)

data class CinematicFxConfig(
    val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    val lightSweep: LightSweepConfig = LightSweepConfig(),
    val shake: DeterministicShakeConfig = DeterministicShakeConfig(),
    val lensBlur: LensBlurConfig = LensBlurConfig(),
    val trimPath: TrimPathConfig = TrimPathConfig()
) {
    fun activeCount(): Int =
        (if (lightSweep.enabled || blendMode != LayerBlendMode.NORMAL) 1 else 0) +
            (if (shake.enabled) 1 else 0) +
            (if (lensBlur.enabled) 1 else 0) +
            (if (trimPath.enabled) 1 else 0)

    fun hasRasterFx(): Boolean = lightSweep.enabled || lensBlur.enabled

    fun keyframesFor(param: CinematicParam): List<ScalarKeyframe> = when (param) {
        CinematicParam.SWEEP_POSITION,
        CinematicParam.SWEEP_ANGLE,
        CinematicParam.SWEEP_WIDTH,
        CinematicParam.SWEEP_SOFTNESS,
        CinematicParam.SWEEP_INTENSITY -> lightSweep.keyframes[param].orEmpty()

        CinematicParam.SHAKE_AMP_X,
        CinematicParam.SHAKE_AMP_Y,
        CinematicParam.SHAKE_FREQUENCY,
        CinematicParam.SHAKE_ROTATION -> shake.keyframes[param].orEmpty()

        CinematicParam.GAUSSIAN_BLUR,
        CinematicParam.DIR_BLUR_AMOUNT,
        CinematicParam.DIR_BLUR_ANGLE -> lensBlur.keyframes[param].orEmpty()

        CinematicParam.TRIM_START,
        CinematicParam.TRIM_END,
        CinematicParam.TRIM_OFFSET,
        CinematicParam.TRIM_STROKE_WIDTH,
        CinematicParam.TRIM_PADDING -> trimPath.keyframes[param].orEmpty()
    }

    fun baseValueFor(param: CinematicParam): Float = when (param) {
        CinematicParam.SWEEP_POSITION -> lightSweep.positionPct
        CinematicParam.SWEEP_ANGLE -> lightSweep.angleDeg
        CinematicParam.SWEEP_WIDTH -> lightSweep.widthPct
        CinematicParam.SWEEP_SOFTNESS -> lightSweep.softnessPct
        CinematicParam.SWEEP_INTENSITY -> lightSweep.intensityPct
        CinematicParam.SHAKE_AMP_X -> shake.amplitudeX
        CinematicParam.SHAKE_AMP_Y -> shake.amplitudeY
        CinematicParam.SHAKE_FREQUENCY -> shake.frequencyHz
        CinematicParam.SHAKE_ROTATION -> shake.rotationDeg
        CinematicParam.GAUSSIAN_BLUR -> lensBlur.gaussianRadius
        CinematicParam.DIR_BLUR_AMOUNT -> lensBlur.directionalAmount
        CinematicParam.DIR_BLUR_ANGLE -> lensBlur.directionalAngleDeg
        CinematicParam.TRIM_START -> trimPath.trimStartPct
        CinematicParam.TRIM_END -> trimPath.trimEndPct
        CinematicParam.TRIM_OFFSET -> trimPath.trimOffsetDeg
        CinematicParam.TRIM_STROKE_WIDTH -> trimPath.strokeWidth
        CinematicParam.TRIM_PADDING -> trimPath.paddingPx
    }

    fun withBaseValue(param: CinematicParam, value: Float): CinematicFxConfig = when (param) {
        CinematicParam.SWEEP_POSITION -> copy(lightSweep = lightSweep.copy(positionPct = value))
        CinematicParam.SWEEP_ANGLE -> copy(lightSweep = lightSweep.copy(angleDeg = value))
        CinematicParam.SWEEP_WIDTH -> copy(lightSweep = lightSweep.copy(widthPct = value))
        CinematicParam.SWEEP_SOFTNESS -> copy(lightSweep = lightSweep.copy(softnessPct = value))
        CinematicParam.SWEEP_INTENSITY -> copy(lightSweep = lightSweep.copy(intensityPct = value))
        CinematicParam.SHAKE_AMP_X,
        CinematicParam.SHAKE_AMP_Y,
        CinematicParam.SHAKE_FREQUENCY,
        CinematicParam.SHAKE_ROTATION -> copy(shake = shake.withBaseValue(param, value))
        CinematicParam.GAUSSIAN_BLUR -> copy(lensBlur = lensBlur.copy(gaussianRadius = value))
        CinematicParam.DIR_BLUR_AMOUNT -> copy(lensBlur = lensBlur.copy(directionalAmount = value))
        CinematicParam.DIR_BLUR_ANGLE -> copy(lensBlur = lensBlur.copy(directionalAngleDeg = value))
        CinematicParam.TRIM_START -> copy(trimPath = trimPath.copy(trimStartPct = value))
        CinematicParam.TRIM_END -> copy(trimPath = trimPath.copy(trimEndPct = value))
        CinematicParam.TRIM_OFFSET -> copy(trimPath = trimPath.copy(trimOffsetDeg = value))
        CinematicParam.TRIM_STROKE_WIDTH -> copy(trimPath = trimPath.copy(strokeWidth = value))
        CinematicParam.TRIM_PADDING -> copy(trimPath = trimPath.copy(paddingPx = value))
    }

    fun withKeyframes(param: CinematicParam, list: List<ScalarKeyframe>): CinematicFxConfig {
        fun updateMap(m: Map<CinematicParam, List<ScalarKeyframe>>): Map<CinematicParam, List<ScalarKeyframe>> =
            if (list.isEmpty()) m - param else m + (param to list)

        return when (param) {
            CinematicParam.SWEEP_POSITION,
            CinematicParam.SWEEP_ANGLE,
            CinematicParam.SWEEP_WIDTH,
            CinematicParam.SWEEP_SOFTNESS,
            CinematicParam.SWEEP_INTENSITY -> copy(lightSweep = lightSweep.copy(keyframes = updateMap(lightSweep.keyframes)))

            CinematicParam.SHAKE_AMP_X,
            CinematicParam.SHAKE_AMP_Y,
            CinematicParam.SHAKE_FREQUENCY,
            CinematicParam.SHAKE_ROTATION -> copy(shake = shake.withKeyframes(param, list))

            CinematicParam.GAUSSIAN_BLUR,
            CinematicParam.DIR_BLUR_AMOUNT,
            CinematicParam.DIR_BLUR_ANGLE -> copy(lensBlur = lensBlur.copy(keyframes = updateMap(lensBlur.keyframes)))

            CinematicParam.TRIM_START,
            CinematicParam.TRIM_END,
            CinematicParam.TRIM_OFFSET,
            CinematicParam.TRIM_STROKE_WIDTH,
            CinematicParam.TRIM_PADDING -> copy(trimPath = trimPath.copy(keyframes = updateMap(trimPath.keyframes)))
        }
    }

    fun allKeyframeTimes(): List<Float> = buildList {
        lightSweep.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        addAll(shake.allKeyframeTimes())
        lensBlur.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
        trimPath.keyframes.values.forEach { list -> list.forEach { add(it.timeSec) } }
    }

    fun shiftKeyframes(deltaSec: Float): CinematicFxConfig {
        fun shiftMap(m: Map<CinematicParam, List<ScalarKeyframe>>): Map<CinematicParam, List<ScalarKeyframe>> =
            if (m.isEmpty()) m else m.mapValues { (_, list) ->
                list.map { it.copy(timeSec = (it.timeSec + deltaSec).coerceAtLeast(0f)) }
            }
        return copy(
            lightSweep = lightSweep.copy(keyframes = shiftMap(lightSweep.keyframes)),
            shake = shake.shiftKeyframes(deltaSec),
            lensBlur = lensBlur.copy(keyframes = shiftMap(lensBlur.keyframes)),
            trimPath = trimPath.copy(keyframes = shiftMap(trimPath.keyframes))
        )
    }
}

enum class EasingType(
    val label: String,
    val shortSpec: String,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
) {
    SNAPPY_EXPO("Snappy Expo", "0.85, 0, 0.15, 1", 0.85f, 0.00f, 0.15f, 1.00f),
    CINEMATIC_QUINT("Cinematic Quint", "0.22, 1, 0.36, 1", 0.22f, 1.00f, 0.36f, 1.00f),
    HEAVY_SLAM("Heavy Slam", "0.70, 0, 0.10, 1", 0.70f, 0.00f, 0.10f, 1.00f),
    SMOOTH_DECEL("Smooth Decel", "0.16, 1, 0.30, 1", 0.16f, 1.00f, 0.30f, 1.00f),
    ELASTIC_SNAP("Elastic Snap", "0.34, 1.42, 0.64, 1", 0.34f, 1.42f, 0.64f, 1.00f),
    WHIP_PEAK("Whip Peak", "0.92, 0, 0.08, 1", 0.92f, 0.00f, 0.08f, 1.00f)
}

// --- Typography Layout Organizer, Motion Presets & Multi-Layer Stagger Enums ---

enum class AlignReferenceMode(val label: String) {
    SELECTION("Selection"),
    CANVAS("Canvas")
}

enum class AlignAction(val label: String) {
    LEFT("Align Left"),
    CENTER_H("Center H"),
    RIGHT("Align Right"),
    TOP("Align Top"),
    MIDDLE_V("Middle V"),
    BOTTOM("Align Bottom"),
    DISTRIBUTE_H("Distribute H"),
    DISTRIBUTE_V("Distribute V"),
    MATCH_WIDTH("Match W"),
    MATCH_HEIGHT("Match H")
}

enum class TypographyBlueprint(val label: String, val subtitle: String) {
    JUSTIFIED_POSTER("Justified Poster", "Auto-fits each row to identical horizontal width"),
    KINETIC_90_LOCKUP("90° Kinetic Lockup", "Snaps rotated side word cleanly to hero edge"),
    EDITORIAL_MAGAZINE("Editorial Magazine", "Large hero word with tight corner secondary words"),
    DIAGONAL_STAIRCASE("Diagonal Staircase", "Stepped diagonal cascade (RTL/LTR aware)"),
    CLEAN_HORIZONTAL_ROW("Horizontal Row", "Single baseline row in native reading order")
}

enum class MotionPresetCategory(val label: String) {
    ENTRANCE("Entrance"),
    EMPHASIS("Emphasis"),
    EXIT("Exit"),
    CAMERA("Camera")
}

enum class MotionDirection(val label: String, val shortArrow: String) {
    UP("Up", "↑"),
    DOWN("Down", "↓"),
    LEFT("Left", "←"),
    RIGHT("Right", "→")
}

enum class StaggerOrder(val label: String) {
    FORWARD("Forward"),
    REVERSE("Reverse"),
    CENTER_OUT("Center-Out")
}

data class CameraKeyframe(
    val id: String,
    val timeSec: Float,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zoomMultiplier: Float = 1f,
    val rotationDeg: Float = 0f,
    val easing: EasingType = EasingType.SNAPPY_EXPO
)

data class KeyframeClipboard(
    val summary: String,
    val easingOnly: Boolean = false,
    val easing: EasingType = EasingType.SNAPPY_EXPO,
    val customBezier: CubicBezierSpec? = null,
    val positionKeyframes: List<MotionPathKeyframe> = emptyList(),
    val scaleKeyframes: List<ScalarKeyframe> = emptyList(),
    val rotationKeyframes: List<ScalarKeyframe> = emptyList(),
    val opacityKeyframes: List<ScalarKeyframe> = emptyList(),
    val trackingKeyframes: List<ScalarKeyframe> = emptyList(),
    val badgeWipeKeyframes: List<ScalarKeyframe> = emptyList(),
    val maskKeyframes: List<MaskKeyframe> = emptyList()
)

// --- Tool 1: Interactive Clip / Reveal Masks & Track Mattes ---

enum class MatteMode(val label: String) {
    NONE("No Matte"),
    MASK_BOX_ADD("Mask Box Reveal"),
    MASK_BOX_INVERTED("Mask Box Hide"),
    SHAPE_ALPHA("Shape Alpha Matte"),
    SHAPE_ALPHA_INVERTED("Shape Alpha Inverted")
}

enum class ShapeLayerType(val label: String) {
    RECTANGLE("Rect Matte"),
    ANGLED_BAR("Angled Wipe"),
    ELLIPSE("Circle Matte")
}

data class MaskKeyframe(
    val id: String,
    val timeSec: Float,
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 380f,
    val height: Float = 170f,
    val rotationDeg: Float = 0f
)

data class ShapeLayer(
    val id: String,
    val name: String,
    val type: ShapeLayerType = ShapeLayerType.RECTANGLE,
    val visibleAsLayer: Boolean = false,
    val colorHex: Int = 0xFF00E5FF.toInt(),
    val keyframes: List<MaskKeyframe> = listOf(
        MaskKeyframe(id = "sk_0", timeSec = 0f, x = 0f, y = 0f, width = 460f, height = 210f, rotationDeg = 0f)
    )
)

// --- Tool 2: Visual Spatial Motion Paths with Bezier Handles ---

data class MotionPathKeyframe(
    val id: String,
    val timeSec: Float,
    val offsetX: Float,
    val offsetY: Float,
    val handleInX: Float = -60f,
    val handleInY: Float = 0f,
    val handleOutX: Float = 60f,
    val handleOutY: Float = 0f
)

enum class MotionHandleKind {
    ANCHOR,
    HANDLE_IN,
    HANDLE_OUT
}

// --- Tool 3: Manual Audio Track & Beat Markers ---

data class TimelineMarker(
    val id: String,
    val timeSec: Float,
    val label: String = "Beat",
    val colorHex: Int = 0xFFFFB300.toInt()
)

data class AudioTrackData(
    val uriString: String,
    val displayName: String,
    val durationSec: Float,
    val waveformPeaks: List<Float>,
    val isMuted: Boolean = false
)

enum class AspectRatioPreset(
    val label: String,
    val ratio: Float,
    val hdWidth: Int,
    val hdHeight: Int,
    val fullHdWidth: Int,
    val fullHdHeight: Int,
    val uhd4kWidth: Int,
    val uhd4kHeight: Int
) {
    LANDSCAPE_16_9("16:9", 16f / 9f, 1280, 720, 1920, 1080, 3840, 2160),
    PORTRAIT_9_16("9:16", 9f / 16f, 720, 1280, 1080, 1920, 2160, 3840),
    SQUARE_1_1("1:1", 1f, 720, 720, 1080, 1080, 2160, 2160);

    fun dimensionsFor(resolution: ExportResolution): Pair<Int, Int> = when (resolution) {
        ExportResolution.HD_720P -> hdWidth to hdHeight
        ExportResolution.FULL_HD_1080P -> fullHdWidth to fullHdHeight
        ExportResolution.UHD_4K -> uhd4kWidth to uhd4kHeight
    }
}

enum class BackgroundMode(val label: String) {
    DARK_STUDIO("Stage Studio"),
    CUSTOM_SOLID("Solid Color"),
    CHROMA_GREEN("Chroma Green"),
    TRANSPARENT_ALPHA("Transparent")
}

enum class ExportResolution(val label: String) {
    HD_720P("720p"),
    FULL_HD_1080P("1080p"),
    UHD_4K("4K UHD")
}

enum class MotionBlurSamples(val label: String, val sampleCount: Int) {
    OFF("Off", 1),
    SAMPLES_4X("4x Shutter", 4),
    SAMPLES_8X("8x Cinema", 8)
}

enum class ExportRangeMode(val label: String) {
    FULL_DURATION("Full Timeline"),
    WORK_AREA("Work Area")
}

enum class ExportFormat(val label: String, val subtitle: String) {
    PNG_ALPHA_ZIP(
        "PNG Sequence (.zip)",
        "Offline numbered RGBA PNGs (frame_00001.png) with multi-sample motion blur for Premiere & AE"
    ),
    MP4_H264(
        "Fast Preview Video (.mp4)",
        "Quick H.264 review video with uploaded audio track mixed in"
    )
}

data class CameraSettings(
    val smoothness: Float = 0.72f,
    val zoomIntensity: Float = 1.06f,
    val impactShake: Float = 0.52f,
    val autoRotateOn90Link: Boolean = true,
    val showSafeGuides: Boolean = true,
    val keyframes: List<CameraKeyframe> = emptyList(),
    val shake: DeterministicShakeConfig = DeterministicShakeConfig()
)

data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.FULL_HD_1080P,
    val fps: Int = 60,
    val format: ExportFormat = ExportFormat.PNG_ALPHA_ZIP,
    val motionBlur: MotionBlurSamples = MotionBlurSamples.SAMPLES_4X,
    val rangeMode: ExportRangeMode = ExportRangeMode.FULL_DURATION,
    val workAreaStartSec: Float = 0f,
    val workAreaEndSec: Float = 3.5f,
    val includeAudioInPreview: Boolean = true,
    val backgroundOverride: ExportBackgroundOverride = ExportBackgroundOverride.USE_STAGE
)

data class KineticBlock(
    val id: String,
    val text: String,
    val colorHex: Int = 0xFFFFFFFF.toInt(),
    val font: KineticFont = KineticFont.CAIRO,
    val customFontFamily: String? = null,
    val fontSize: Float = 96f,
    val fontWeight: Int = 800,
    val enterAnimation: EnterAnimation = EnterAnimation.MASK_REVEAL_UP,
    val breakExitAnimation: BreakExitAnimation = BreakExitAnimation.NONE,
    val linkRelation: LinkRelation = LinkRelation.NEXT_TO,
    val parentBlockId: String? = null,
    val manualOffsetX: Float = 0f,
    val manualOffsetY: Float = 0f,
    val manualRotationDeg: Float = 0f,
    val followDelaySec: Float = 0f,
    val startTime: Float = 0f,
    val duration: Float = 1.6f,
    val easing: EasingType = EasingType.SNAPPY_EXPO,
    val customBezier: CubicBezierSpec? = null,
    val gapSpacing: Float = 28f,
    val hasGlow: Boolean = false,
    val style: TextStyleConfig = TextStyleConfig(),
    val trackingStart: Float = 0f,
    val trackingEnd: Float = 0f,
    val trackingKeyframes: List<ScalarKeyframe> = emptyList(),
    val matteMode: MatteMode = MatteMode.NONE,
    val trackMatteShapeId: String? = null,
    val maskKeyframes: List<MaskKeyframe> = emptyList(),
    val positionKeyframes: List<MotionPathKeyframe> = emptyList(),
    val scaleKeyframes: List<ScalarKeyframe> = emptyList(),
    val rotationKeyframes: List<ScalarKeyframe> = emptyList(),
    val opacityKeyframes: List<ScalarKeyframe> = emptyList(),
    val destructionFx: DestructionFxConfig = DestructionFxConfig(),
    val proMotion: ProMotionConfig = ProMotionConfig(),
    val cinematicFx: CinematicFxConfig = CinematicFxConfig()
) {
    val endTime: Float get() = startTime + duration

    fun effectiveBezierSpec(): CubicBezierSpec = customBezier ?: CubicBezierSpec(
        x1 = easing.x1,
        y1 = easing.y1,
        x2 = easing.x2,
        y2 = easing.y2,
        label = easing.label
    )

    fun allKeyframeTimes(): List<Float> {
        val list = mutableListOf<Float>()
        positionKeyframes.forEach { list.add(it.timeSec) }
        scaleKeyframes.forEach { list.add(it.timeSec) }
        rotationKeyframes.forEach { list.add(it.timeSec) }
        opacityKeyframes.forEach { list.add(it.timeSec) }
        trackingKeyframes.forEach { list.add(it.timeSec) }
        maskKeyframes.forEach { list.add(it.timeSec) }
        style.gradientAngleKeyframes.forEach { list.add(it.timeSec) }
        style.gradientOffsetKeyframes.forEach { list.add(it.timeSec) }
        style.badgeWipeKeyframes.forEach { list.add(it.timeSec) }
        list.addAll(destructionFx.allKeyframeTimes())
        list.addAll(proMotion.allKeyframeTimes())
        list.addAll(cinematicFx.allKeyframeTimes())
        return list.sorted()
    }
}

data class KineticProject(
    val id: String,
    val name: String,
    val isRtl: Boolean,
    val scriptText: String,
    val blocks: List<KineticBlock>,
    val shapeLayers: List<ShapeLayer> = emptyList(),
    val markers: List<TimelineMarker> = emptyList(),
    val audioTrack: AudioTrackData? = null,
    val audioRelinkName: String? = null,
    val customFonts: List<CustomFontEntry> = emptyList(),
    val snapToMarkers: Boolean = true,
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.LANDSCAPE_16_9,
    val backgroundMode: BackgroundMode = BackgroundMode.DARK_STUDIO,
    val customBgColor: Int = 0xFF121024.toInt(),
    val stageBackground: StageBackgroundConfig = StageBackgroundConfig(),
    val activePaletteId: String? = null,
    val camera: CameraSettings = CameraSettings(),
    val exportSettings: ExportSettings = ExportSettings()
) {
    val totalDuration: Float
        get() {
            val blockEnd = if (blocks.isEmpty()) 3f else blocks.maxOf { block ->
                val exitTail = if (block.breakExitAnimation != BreakExitAnimation.NONE) 0.58f else 0.35f
                block.endTime + exitTail
            }
            val markerEnd = markers.maxOfOrNull { it.timeSec + 0.5f } ?: 0f
            return maxOf(blockEnd, markerEnd, 2.0f)
        }

    fun resolvedExportRange(): Pair<Float, Float> {
        val total = totalDuration
        if (exportSettings.rangeMode == ExportRangeMode.FULL_DURATION) {
            return 0f to total
        }
        val start = exportSettings.workAreaStartSec.coerceIn(0f, (total - 0.25f).coerceAtLeast(0f))
        val end = exportSettings.workAreaEndSec.coerceIn(start + 0.25f, total)
        return start to end
    }
}

sealed class ExportState {
    data object Idle : ExportState()
    data class Exporting(
        val currentFrame: Int,
        val totalFrames: Int,
        val statusLabel: String,
        val etaSeconds: Float? = null
    ) : ExportState() {
        val progress: Float
            get() = if (totalFrames <= 0) 0f else (currentFrame.toFloat() / totalFrames).coerceIn(0f, 1f)
    }

    data class Completed(
        val fileName: String,
        val displayLocation: String,
        val shareUri: Uri,
        val mimeType: String,
        val fileSizeKb: Long,
        val badge: String = "EXPORT READY"
    ) : ExportState()

    data class Failed(val message: String) : ExportState()
}

fun containsArabic(text: String): Boolean {
    return text.any { ch ->
        val code = ch.code
        (code in 0x0600..0x06FF) || (code in 0x0750..0x077F) || (code in 0x08A0..0x08FF)
    }
}
