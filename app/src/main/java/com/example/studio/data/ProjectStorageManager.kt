package com.example.studio.data

import android.content.Context
import android.net.Uri
import com.example.studio.model.AspectRatioPreset
import com.example.studio.model.BackgroundMode
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.CameraKeyframe
import com.example.studio.model.CameraSettings
import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.CustomFontEntry
import com.example.studio.model.DestructionFxConfig
import com.example.studio.model.DestructionParam
import com.example.studio.model.DustDisintegrationConfig
import com.example.studio.model.EasingType
import com.example.studio.model.EnterAnimation
import com.example.studio.model.ExportBackgroundOverride
import com.example.studio.model.ExportFormat
import com.example.studio.model.ExportRangeMode
import com.example.studio.model.ExportResolution
import com.example.studio.model.ExportSettings
import com.example.studio.model.ImageScaleMode
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.KineticProject
import com.example.studio.model.LinkRelation
import com.example.studio.model.LiquidDistortionConfig
import com.example.studio.model.LiquidDistortionMode
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionBlurSamples
import com.example.studio.model.MotionGridPattern
import com.example.studio.model.MotionPathKeyframe
import com.example.studio.model.AutoPushConfig
import com.example.studio.model.CinematicFxConfig
import com.example.studio.model.CinematicParam
import com.example.studio.model.DeterministicShakeConfig
import com.example.studio.model.DirectionalBlurMode
import com.example.studio.model.EchoTrailConfig
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.LensBlurConfig
import com.example.studio.model.LightSweepConfig
import com.example.studio.model.MultiSliceConfig
import com.example.studio.model.Perspective3DConfig
import com.example.studio.model.ProGlitchConfig
import com.example.studio.model.ProMotionConfig
import com.example.studio.model.ProMotionParam
import com.example.studio.model.PushAxisMode
import com.example.studio.model.RangeAnimatorConfig
import com.example.studio.model.RangeUnitMode
import com.example.studio.model.RevealAndArcConfig
import com.example.studio.model.RevealContentMode
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.ShapeLayer
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.SpotlightKeyframe
import com.example.studio.model.SpringSolverConfig
import com.example.studio.model.StageBackgroundConfig
import com.example.studio.model.StageBackgroundType
import com.example.studio.model.TextFillMode
import com.example.studio.model.TextStyleConfig
import com.example.studio.model.TimelineMarker
import com.example.studio.model.TrimLineCap
import com.example.studio.model.TrimPathConfig
import com.example.studio.model.TrimPathShape
import com.example.studio.model.TypewriterCursorStyle
import com.example.studio.model.VoronoiShatterConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Handles `.mframe.json` (and legacy `.kine.json`) project serialization/deserialization (schema v7)
 * and quota-safe atomic local Auto-Save with automatic session migration from Kinetic Studio.
 * Persists all typography, rich TextStyleConfig, deterministic StageBackgroundConfig (including seed & spotlight keyframes),
 * active palette, masks, Bezier motion paths, markers, Destruction/ProMotion/Cinematic FX, and custom font metadata —
 * while strictly excluding heavy raw audio binaries.
 */
class ProjectStorageManager(private val context: Context) {

    private val autoSaveFile: File
        get() = File(context.filesDir, "motionframe_autosave.mframe.json")

    private val legacyAutoSaveFile: File
        get() = File(context.filesDir, "kinetic_studio_autosave.kine.json")

    suspend fun saveAutoSave(project: KineticProject) = withContext(Dispatchers.IO) {
        runCatching {
            val payload = serializeProject(project)
            val tmp = File(context.filesDir, "motionframe_autosave.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            tmp.renameTo(autoSaveFile)
        }
    }

    suspend fun loadAutoSave(availableFonts: List<CustomFontEntry>): KineticProject? = withContext(Dispatchers.IO) {
        val currentFile = autoSaveFile
        val legacyFile = legacyAutoSaveFile

        // Seamless one-time migration from legacy Kinetic Studio auto-save to MotionFrame auto-save
        if ((!currentFile.exists() || currentFile.length() < 20L) && legacyFile.exists() && legacyFile.length() >= 20L) {
            runCatching {
                val legacyJson = legacyFile.readText(Charsets.UTF_8)
                val tmp = File(context.filesDir, "motionframe_autosave.tmp")
                tmp.writeText(legacyJson, Charsets.UTF_8)
                if (tmp.renameTo(currentFile)) {
                    legacyFile.delete()
                }
            }
        }

        val targetFile = when {
            currentFile.exists() && currentFile.length() >= 20L -> currentFile
            legacyFile.exists() && legacyFile.length() >= 20L -> legacyFile
            else -> return@withContext null
        }

        runCatching {
            val json = targetFile.readText(Charsets.UTF_8)
            deserializeProject(json, availableFonts)
        }.getOrNull()
    }

    suspend fun writeProjectToUri(uri: Uri, project: KineticProject): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = serializeProject(project)
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Unable to write to selected file.")
        }
    }

    suspend fun readProjectFromUri(
        uri: Uri,
        availableFonts: List<CustomFontEntry>
    ): Result<KineticProject> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: throw IllegalStateException("Unable to open selected project file.")
            deserializeProject(raw, availableFonts)
        }
    }

    fun serializeProject(project: KineticProject): String {
        val root = JSONObject()
        root.put("format", "motionframe-project")
        root.put("schemaVersion", 7)
        root.put("savedAtEpochMs", System.currentTimeMillis())

        root.put("id", project.id)
        root.put("name", project.name)
        root.put("isRtl", project.isRtl)
        root.put("scriptText", project.scriptText)
        root.put("snapToMarkers", project.snapToMarkers)
        root.put("aspectRatio", project.aspectRatio.name)
        root.put("backgroundMode", project.backgroundMode.name)
        root.put("customBgColor", project.customBgColor)
        if (!project.activePaletteId.isNullOrBlank()) {
            root.put("activePaletteId", project.activePaletteId)
        }
        root.put("stageBackground", serializeStageBackground(project.stageBackground))

        // Lightweight audio reference ONLY (excludes heavy audio binary & waveform peaks)
        val audioName = project.audioTrack?.displayName ?: project.audioRelinkName
        if (!audioName.isNullOrBlank()) {
            val audioRef = JSONObject().apply {
                put("displayName", audioName)
                put("durationSec", project.audioTrack?.durationSec?.toDouble() ?: 0.0)
            }
            root.put("audioReference", audioRef)
        }

        // Camera (including Master Camera keyframes)
        root.put("camera", JSONObject().apply {
            put("smoothness", project.camera.smoothness.toDouble())
            put("zoomIntensity", project.camera.zoomIntensity.toDouble())
            put("impactShake", project.camera.impactShake.toDouble())
            put("autoRotateOn90Link", project.camera.autoRotateOn90Link)
            put("showSafeGuides", project.camera.showSafeGuides)
            val camKfsArr = JSONArray()
            project.camera.keyframes.forEach { ck ->
                camKfsArr.put(JSONObject().apply {
                    put("id", ck.id)
                    put("timeSec", ck.timeSec.toDouble())
                    put("offsetX", ck.offsetX.toDouble())
                    put("offsetY", ck.offsetY.toDouble())
                    put("zoomMultiplier", ck.zoomMultiplier.toDouble())
                    put("rotationDeg", ck.rotationDeg.toDouble())
                    put("easing", ck.easing.name)
                })
            }
            put("keyframes", camKfsArr)
            put("shake", serializeShake(project.camera.shake))
        })

        // Export Settings
        val es = project.exportSettings
        root.put("exportSettings", JSONObject().apply {
            put("resolution", es.resolution.name)
            put("fps", es.fps)
            put("format", es.format.name)
            put("motionBlur", es.motionBlur.name)
            put("rangeMode", es.rangeMode.name)
            put("workAreaStartSec", es.workAreaStartSec.toDouble())
            put("workAreaEndSec", es.workAreaEndSec.toDouble())
            put("includeAudioInPreview", es.includeAudioInPreview)
            put("backgroundOverride", es.backgroundOverride.name)
        })

        // Custom Fonts metadata
        val fontsArr = JSONArray()
        project.customFonts.forEach { f ->
            fontsArr.put(JSONObject().apply {
                put("id", f.id)
                put("familyName", f.familyName)
                put("aePostScriptName", f.aePostScriptName)
                put("fileName", f.fileName)
            })
        }
        root.put("customFonts", fontsArr)

        // Blocks
        val blocksArr = JSONArray()
        project.blocks.forEach { b ->
            blocksArr.put(JSONObject().apply {
                put("id", b.id)
                put("text", b.text)
                put("colorHex", b.colorHex)
                put("font", b.font.name)
                if (!b.customFontFamily.isNullOrBlank()) {
                    put("customFontFamily", b.customFontFamily)
                }
                put("fontSize", b.fontSize.toDouble())
                put("fontWeight", b.fontWeight)
                put("enterAnimation", b.enterAnimation.name)
                put("breakExitAnimation", b.breakExitAnimation.name)
                put("linkRelation", b.linkRelation.name)
                if (!b.parentBlockId.isNullOrBlank()) put("parentBlockId", b.parentBlockId)
                put("manualOffsetX", b.manualOffsetX.toDouble())
                put("manualOffsetY", b.manualOffsetY.toDouble())
                put("manualRotationDeg", b.manualRotationDeg.toDouble())
                put("followDelaySec", b.followDelaySec.toDouble())
                put("startTime", b.startTime.toDouble())
                put("duration", b.duration.toDouble())
                put("easing", b.easing.name)
                b.customBezier?.let { cb ->
                    put("customBezier", JSONObject().apply {
                        put("x1", cb.x1.toDouble())
                        put("y1", cb.y1.toDouble())
                        put("x2", cb.x2.toDouble())
                        put("y2", cb.y2.toDouble())
                        put("label", cb.label)
                    })
                }
                put("gapSpacing", b.gapSpacing.toDouble())
                put("hasGlow", b.hasGlow)
                put("style", serializeTextStyle(b.style))
                put("trackingStart", b.trackingStart.toDouble())
                put("trackingEnd", b.trackingEnd.toDouble())
                put("trackingKeyframes", serializeScalarKeyframes(b.trackingKeyframes))
                put("matteMode", b.matteMode.name)
                if (b.trackMatteShapeId != null) put("trackMatteShapeId", b.trackMatteShapeId)
                put("maskKeyframes", serializeMaskKeyframes(b.maskKeyframes))
                put("positionKeyframes", serializeMotionKeyframes(b.positionKeyframes))
                put("scaleKeyframes", serializeScalarKeyframes(b.scaleKeyframes))
                put("rotationKeyframes", serializeScalarKeyframes(b.rotationKeyframes))
                put("opacityKeyframes", serializeScalarKeyframes(b.opacityKeyframes))
                put("destructionFx", serializeDestructionFx(b.destructionFx))
                put("proMotion", serializeProMotion(b.proMotion))
                put("cinematicFx", serializeCinematicFx(b.cinematicFx))
            })
        }
        root.put("blocks", blocksArr)

        // Shape Layers
        val shapesArr = JSONArray()
        project.shapeLayers.forEach { s ->
            shapesArr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("type", s.type.name)
                put("visibleAsLayer", s.visibleAsLayer)
                put("colorHex", s.colorHex)
                put("keyframes", serializeMaskKeyframes(s.keyframes))
            })
        }
        root.put("shapeLayers", shapesArr)

        // Beat Markers
        val markersArr = JSONArray()
        project.markers.forEach { m ->
            markersArr.put(JSONObject().apply {
                put("id", m.id)
                put("timeSec", m.timeSec.toDouble())
                put("label", m.label)
                put("colorHex", m.colorHex)
            })
        }
        root.put("markers", markersArr)

        return root.toString(2)
    }

    fun deserializeProject(
        jsonString: String,
        availableFonts: List<CustomFontEntry>
    ): KineticProject {
        val root = JSONObject(jsonString)

        val blocksArr = root.optJSONArray("blocks") ?: JSONArray()
        val blocks = mutableListOf<KineticBlock>()
        for (i in 0 until blocksArr.length()) {
            val obj = blocksArr.getJSONObject(i)
            val customFam = obj.optString("customFontFamily", "").takeIf { it.isNotBlank() }
            val hasGlow = obj.optBoolean("hasGlow", false)
            val styleObj = obj.optJSONObject("style")
            val style = if (styleObj != null) {
                deserializeTextStyle(styleObj)
            } else {
                TextStyleConfig(glowEnabled = hasGlow)
            }
            val cbObj = obj.optJSONObject("customBezier")
            val customBezier = cbObj?.let {
                CubicBezierSpec(
                    x1 = it.optDouble("x1", 0.85).toFloat(),
                    y1 = it.optDouble("y1", 0.0).toFloat(),
                    x2 = it.optDouble("x2", 0.15).toFloat(),
                    y2 = it.optDouble("y2", 1.0).toFloat(),
                    label = it.optString("label", "Custom")
                )
            }
            blocks.add(
                KineticBlock(
                    id = obj.optString("id").ifBlank { "blk_${UUID.randomUUID().toString().take(8)}" },
                    text = obj.optString("text", "TEXT"),
                    colorHex = obj.optInt("colorHex", 0xFFFFFFFF.toInt()),
                    font = enumOrDefault(obj.optString("font"), KineticFont.CAIRO),
                    customFontFamily = customFam,
                    fontSize = obj.optDouble("fontSize", 96.0).toFloat().coerceIn(32f, 220f),
                    fontWeight = obj.optInt("fontWeight", 800),
                    enterAnimation = enumOrDefault(obj.optString("enterAnimation"), EnterAnimation.MASK_REVEAL_UP),
                    breakExitAnimation = enumOrDefault(obj.optString("breakExitAnimation"), BreakExitAnimation.NONE),
                    linkRelation = enumOrDefault(obj.optString("linkRelation"), if (i == 0) LinkRelation.ORIGIN else LinkRelation.NEXT_TO),
                    parentBlockId = obj.optString("parentBlockId", "").takeIf { it.isNotBlank() },
                    manualOffsetX = obj.optDouble("manualOffsetX", 0.0).toFloat(),
                    manualOffsetY = obj.optDouble("manualOffsetY", 0.0).toFloat(),
                    manualRotationDeg = obj.optDouble("manualRotationDeg", 0.0).toFloat(),
                    followDelaySec = obj.optDouble("followDelaySec", 0.0).toFloat().coerceIn(0f, 1.5f),
                    startTime = obj.optDouble("startTime", i * 0.85).toFloat().coerceAtLeast(0f),
                    duration = obj.optDouble("duration", 1.6).toFloat().coerceIn(0.2f, 20f),
                    easing = enumOrDefault(obj.optString("easing"), EasingType.SNAPPY_EXPO),
                    customBezier = customBezier,
                    gapSpacing = obj.optDouble("gapSpacing", 28.0).toFloat().coerceIn(4f, 160f),
                    hasGlow = hasGlow || style.glowEnabled,
                    style = style,
                    trackingStart = obj.optDouble("trackingStart", 0.0).toFloat(),
                    trackingEnd = obj.optDouble("trackingEnd", 0.0).toFloat(),
                    trackingKeyframes = deserializeScalarKeyframes(obj.optJSONArray("trackingKeyframes")),
                    matteMode = enumOrDefault(obj.optString("matteMode"), MatteMode.NONE),
                    trackMatteShapeId = obj.optString("trackMatteShapeId", "").takeIf { it.isNotBlank() },
                    maskKeyframes = deserializeMaskKeyframes(obj.optJSONArray("maskKeyframes")),
                    positionKeyframes = deserializeMotionKeyframes(obj.optJSONArray("positionKeyframes")),
                    scaleKeyframes = deserializeScalarKeyframes(obj.optJSONArray("scaleKeyframes")),
                    rotationKeyframes = deserializeScalarKeyframes(obj.optJSONArray("rotationKeyframes")),
                    opacityKeyframes = deserializeScalarKeyframes(obj.optJSONArray("opacityKeyframes")),
                    destructionFx = obj.optJSONObject("destructionFx")?.let { deserializeDestructionFx(it) }
                        ?: DestructionFxConfig(),
                    proMotion = obj.optJSONObject("proMotion")?.let { deserializeProMotion(it) }
                        ?: ProMotionConfig(),
                    cinematicFx = obj.optJSONObject("cinematicFx")?.let { deserializeCinematicFx(it) }
                        ?: CinematicFxConfig()
                )
            )
        }
        if (blocks.isEmpty()) {
            throw IllegalArgumentException("Project file contains no kinetic blocks.")
        }

        val shapesArr = root.optJSONArray("shapeLayers") ?: JSONArray()
        val shapes = mutableListOf<ShapeLayer>()
        for (i in 0 until shapesArr.length()) {
            val s = shapesArr.getJSONObject(i)
            shapes.add(
                ShapeLayer(
                    id = s.optString("id").ifBlank { "shape_${UUID.randomUUID().toString().take(6)}" },
                    name = s.optString("name", "Shape ${i + 1}"),
                    type = enumOrDefault(s.optString("type"), ShapeLayerType.RECTANGLE),
                    visibleAsLayer = s.optBoolean("visibleAsLayer", false),
                    colorHex = s.optInt("colorHex", 0xFF00E5FF.toInt()),
                    keyframes = deserializeMaskKeyframes(s.optJSONArray("keyframes")).ifEmpty {
                        listOf(MaskKeyframe("sk_0", 0f, 0f, 0f, 440f, 200f, 0f))
                    }
                )
            )
        }

        val markersArr = root.optJSONArray("markers") ?: JSONArray()
        val markers = mutableListOf<TimelineMarker>()
        for (i in 0 until markersArr.length()) {
            val m = markersArr.getJSONObject(i)
            markers.add(
                TimelineMarker(
                    id = m.optString("id").ifBlank { "mk_${UUID.randomUUID().toString().take(8)}" },
                    timeSec = m.optDouble("timeSec", 0.0).toFloat().coerceAtLeast(0f),
                    label = m.optString("label", "Beat ${i + 1}"),
                    colorHex = m.optInt("colorHex", 0xFFFFB300.toInt())
                )
            )
        }

        val camObj = root.optJSONObject("camera")
        val camera = if (camObj != null) {
            val camKfsArr = camObj.optJSONArray("keyframes")
            val camKfs = mutableListOf<CameraKeyframe>()
            if (camKfsArr != null) {
                for (i in 0 until camKfsArr.length()) {
                    val ck = camKfsArr.getJSONObject(i)
                    camKfs.add(
                        CameraKeyframe(
                            id = ck.optString("id").ifBlank { "cam_${UUID.randomUUID().toString().take(6)}" },
                            timeSec = ck.optDouble("timeSec", 0.0).toFloat().coerceAtLeast(0f),
                            offsetX = ck.optDouble("offsetX", 0.0).toFloat(),
                            offsetY = ck.optDouble("offsetY", 0.0).toFloat(),
                            zoomMultiplier = ck.optDouble("zoomMultiplier", 1.0).toFloat().coerceIn(0.35f, 3.0f),
                            rotationDeg = ck.optDouble("rotationDeg", 0.0).toFloat(),
                            easing = enumOrDefault(ck.optString("easing"), EasingType.SNAPPY_EXPO)
                        )
                    )
                }
            }
            CameraSettings(
                smoothness = camObj.optDouble("smoothness", 0.72).toFloat().coerceIn(0.15f, 1.0f),
                zoomIntensity = camObj.optDouble("zoomIntensity", 1.06).toFloat().coerceIn(0.5f, 2.0f),
                impactShake = camObj.optDouble("impactShake", 0.52).toFloat().coerceIn(0f, 1.0f),
                autoRotateOn90Link = camObj.optBoolean("autoRotateOn90Link", true),
                showSafeGuides = camObj.optBoolean("showSafeGuides", true),
                keyframes = camKfs.sortedBy { it.timeSec },
                shake = camObj.optJSONObject("shake")?.let { deserializeShake(it) } ?: DeterministicShakeConfig()
            )
        } else CameraSettings()

        val esObj = root.optJSONObject("exportSettings")
        val exportSettings = if (esObj != null) {
            ExportSettings(
                resolution = enumOrDefault(esObj.optString("resolution"), ExportResolution.FULL_HD_1080P),
                fps = esObj.optInt("fps", 60).coerceIn(24, 60),
                format = enumOrDefault(esObj.optString("format"), ExportFormat.PNG_ALPHA_ZIP),
                motionBlur = enumOrDefault(esObj.optString("motionBlur"), MotionBlurSamples.SAMPLES_4X),
                rangeMode = enumOrDefault(esObj.optString("rangeMode"), ExportRangeMode.FULL_DURATION),
                workAreaStartSec = esObj.optDouble("workAreaStartSec", 0.0).toFloat().coerceAtLeast(0f),
                workAreaEndSec = esObj.optDouble("workAreaEndSec", 3.5).toFloat().coerceAtLeast(0.25f),
                includeAudioInPreview = esObj.optBoolean("includeAudioInPreview", true),
                backgroundOverride = enumOrDefault(esObj.optString("backgroundOverride"), ExportBackgroundOverride.USE_STAGE)
            )
        } else ExportSettings()

        val stageObj = root.optJSONObject("stageBackground")
        val stageBackground = if (stageObj != null) deserializeStageBackground(stageObj) else StageBackgroundConfig()

        val audioRefObj = root.optJSONObject("audioReference")
        val audioRelinkName = audioRefObj?.optString("displayName", "")?.takeIf { it.isNotBlank() }

        return KineticProject(
            id = root.optString("id").ifBlank { "proj_${UUID.randomUUID().toString().take(8)}" },
            name = root.optString("name", "Loaded Project"),
            isRtl = root.optBoolean("isRtl", false),
            scriptText = root.optString("scriptText", blocks.joinToString(" ") { it.text }),
            blocks = blocks,
            shapeLayers = shapes,
            markers = markers.sortedBy { it.timeSec },
            audioTrack = null,
            audioRelinkName = audioRelinkName,
            customFonts = availableFonts,
            snapToMarkers = root.optBoolean("snapToMarkers", true),
            aspectRatio = enumOrDefault(root.optString("aspectRatio"), AspectRatioPreset.LANDSCAPE_16_9),
            backgroundMode = enumOrDefault(root.optString("backgroundMode"), BackgroundMode.DARK_STUDIO),
            customBgColor = root.optInt("customBgColor", 0xFF121024.toInt()),
            stageBackground = stageBackground,
            activePaletteId = root.optString("activePaletteId", "").takeIf { it.isNotBlank() },
            camera = camera,
            exportSettings = exportSettings
        )
    }

    private fun serializeTextStyle(st: TextStyleConfig): JSONObject = JSONObject().apply {
        put("fillMode", st.fillMode.name)
        put("fillOpacity", st.fillOpacity.toDouble())
        put("gradientStartHex", st.gradientStartHex)
        if (st.gradientMidHex != null) put("gradientMidHex", st.gradientMidHex)
        put("gradientEndHex", st.gradientEndHex)
        put("gradientAngleDeg", st.gradientAngleDeg.toDouble())
        put("gradientOffset", st.gradientOffset.toDouble())
        put("gradientAngleKeyframes", serializeScalarKeyframes(st.gradientAngleKeyframes))
        put("gradientOffsetKeyframes", serializeScalarKeyframes(st.gradientOffsetKeyframes))
        put("strokeEnabled", st.strokeEnabled)
        put("strokeWidth", st.strokeWidth.toDouble())
        put("strokeColorHex", st.strokeColorHex)
        put("shadowEnabled", st.shadowEnabled)
        put("shadowOffsetX", st.shadowOffsetX.toDouble())
        put("shadowOffsetY", st.shadowOffsetY.toDouble())
        put("shadowBlur", st.shadowBlur.toDouble())
        put("shadowColorHex", st.shadowColorHex)
        put("hardShadowEnabled", st.hardShadowEnabled)
        put("hardShadowOffsetX", st.hardShadowOffsetX.toDouble())
        put("hardShadowOffsetY", st.hardShadowOffsetY.toDouble())
        put("hardShadowColorHex", st.hardShadowColorHex)
        put("glowEnabled", st.glowEnabled)
        put("glowRadius", st.glowRadius.toDouble())
        put("glowIntensity", st.glowIntensity.toDouble())
        if (st.glowColorHex != null) put("glowColorHex", st.glowColorHex)
        put("badgeEnabled", st.badgeEnabled)
        put("badgeColorHex", st.badgeColorHex)
        put("badgeOpacity", st.badgeOpacity.toDouble())
        put("badgePaddingX", st.badgePaddingX.toDouble())
        put("badgePaddingY", st.badgePaddingY.toDouble())
        put("badgeCornerRadius", st.badgeCornerRadius.toDouble())
        put("badgeWipeWidth", st.badgeWipeWidth.toDouble())
        put("badgeWipeKeyframes", serializeScalarKeyframes(st.badgeWipeKeyframes))
        if (!st.appliedPresetId.isNullOrBlank()) put("appliedPresetId", st.appliedPresetId)
    }

    private fun deserializeTextStyle(o: JSONObject): TextStyleConfig {
        return TextStyleConfig(
            fillMode = enumOrDefault(o.optString("fillMode"), TextFillMode.SOLID),
            fillOpacity = o.optDouble("fillOpacity", 1.0).toFloat().coerceIn(0f, 1f),
            gradientStartHex = o.optInt("gradientStartHex", 0xFFFFFFFF.toInt()),
            gradientMidHex = if (o.has("gradientMidHex")) o.optInt("gradientMidHex") else null,
            gradientEndHex = o.optInt("gradientEndHex", 0xFF00E5FF.toInt()),
            gradientAngleDeg = o.optDouble("gradientAngleDeg", 35.0).toFloat(),
            gradientOffset = o.optDouble("gradientOffset", 0.0).toFloat().coerceIn(-1f, 1f),
            gradientAngleKeyframes = deserializeScalarKeyframes(o.optJSONArray("gradientAngleKeyframes")),
            gradientOffsetKeyframes = deserializeScalarKeyframes(o.optJSONArray("gradientOffsetKeyframes")),
            strokeEnabled = o.optBoolean("strokeEnabled", false),
            strokeWidth = o.optDouble("strokeWidth", 4.0).toFloat().coerceIn(0f, 26f),
            strokeColorHex = o.optInt("strokeColorHex", 0xFF000000.toInt()),
            shadowEnabled = o.optBoolean("shadowEnabled", false),
            shadowOffsetX = o.optDouble("shadowOffsetX", 4.0).toFloat(),
            shadowOffsetY = o.optDouble("shadowOffsetY", 8.0).toFloat(),
            shadowBlur = o.optDouble("shadowBlur", 14.0).toFloat().coerceIn(0f, 48f),
            shadowColorHex = o.optInt("shadowColorHex", 0xB8000000.toInt()),
            hardShadowEnabled = o.optBoolean("hardShadowEnabled", false),
            hardShadowOffsetX = o.optDouble("hardShadowOffsetX", 8.0).toFloat(),
            hardShadowOffsetY = o.optDouble("hardShadowOffsetY", 8.0).toFloat(),
            hardShadowColorHex = o.optInt("hardShadowColorHex", 0xFFFF5252.toInt()),
            glowEnabled = o.optBoolean("glowEnabled", false),
            glowRadius = o.optDouble("glowRadius", 22.0).toFloat().coerceIn(2f, 54f),
            glowIntensity = o.optDouble("glowIntensity", 0.78).toFloat().coerceIn(0f, 1f),
            glowColorHex = if (o.has("glowColorHex")) o.optInt("glowColorHex") else null,
            badgeEnabled = o.optBoolean("badgeEnabled", false),
            badgeColorHex = o.optInt("badgeColorHex", 0xFFFFB300.toInt()),
            badgeOpacity = o.optDouble("badgeOpacity", 0.94).toFloat().coerceIn(0f, 1f),
            badgePaddingX = o.optDouble("badgePaddingX", 26.0).toFloat().coerceIn(0f, 120f),
            badgePaddingY = o.optDouble("badgePaddingY", 12.0).toFloat().coerceIn(0f, 80f),
            badgeCornerRadius = o.optDouble("badgeCornerRadius", 10.0).toFloat().coerceIn(0f, 60f),
            badgeWipeWidth = o.optDouble("badgeWipeWidth", 1.0).toFloat().coerceIn(0f, 1f),
            badgeWipeKeyframes = deserializeScalarKeyframes(o.optJSONArray("badgeWipeKeyframes")),
            appliedPresetId = o.optString("appliedPresetId", "").takeIf { it.isNotBlank() }
        )
    }

    private fun serializeStageBackground(bg: StageBackgroundConfig): JSONObject = JSONObject().apply {
        put("type", bg.type.name)
        put("seed", bg.seed)
        put("baseColorHex", bg.baseColorHex)
        put("spotlightColorHex", bg.spotlightColorHex)
        put("spotlightPosX", bg.spotlightPosX.toDouble())
        put("spotlightPosY", bg.spotlightPosY.toDouble())
        put("spotlightAngleDeg", bg.spotlightAngleDeg.toDouble())
        put("spotlightSpreadDeg", bg.spotlightSpreadDeg.toDouble())
        put("spotlightIntensity", bg.spotlightIntensity.toDouble())
        put("spotlightDustEnabled", bg.spotlightDustEnabled)
        put("spotlightDustDensity", bg.spotlightDustDensity.toDouble())
        val spotArr = JSONArray()
        bg.spotlightKeyframes.forEach { k ->
            spotArr.put(JSONObject().apply {
                put("id", k.id)
                put("timeSec", k.timeSec.toDouble())
                put("posX", k.posX.toDouble())
                put("posY", k.posY.toDouble())
                put("angleDeg", k.angleDeg.toDouble())
                put("spreadDeg", k.spreadDeg.toDouble())
                put("intensity", k.intensity.toDouble())
            })
        }
        put("spotlightKeyframes", spotArr)
        put("auraColor1Hex", bg.auraColor1Hex)
        put("auraColor2Hex", bg.auraColor2Hex)
        put("auraColor3Hex", bg.auraColor3Hex)
        if (bg.auraColor4Hex != null) put("auraColor4Hex", bg.auraColor4Hex)
        put("auraSpeed", bg.auraSpeed.toDouble())
        put("auraIntensity", bg.auraIntensity.toDouble())
        put("gridPattern", bg.gridPattern.name)
        put("gridColorHex", bg.gridColorHex)
        put("gridSpacing", bg.gridSpacing.toDouble())
        put("gridOpacity", bg.gridOpacity.toDouble())
        put("gridPanSpeed", bg.gridPanSpeed.toDouble())
        put("gridOverlayEnabled", bg.gridOverlayEnabled)
        if (!bg.imageLocalPath.isNullOrBlank()) put("imageLocalPath", bg.imageLocalPath)
        if (!bg.imageDisplayName.isNullOrBlank()) put("imageDisplayName", bg.imageDisplayName)
        put("imageScaleMode", bg.imageScaleMode.name)
        put("imageBlurRadius", bg.imageBlurRadius.toDouble())
        put("imageTintColorHex", bg.imageTintColorHex)
        put("imageDarkenOpacity", bg.imageDarkenOpacity.toDouble())
        put("imageKenBurnsEnabled", bg.imageKenBurnsEnabled)
        put("imageKenBurnsSpeed", bg.imageKenBurnsSpeed.toDouble())
        put("filmGrainIntensity", bg.filmGrainIntensity.toDouble())
        put("vignetteIntensity", bg.vignetteIntensity.toDouble())
    }

    private fun deserializeStageBackground(o: JSONObject): StageBackgroundConfig {
        val spotArr = o.optJSONArray("spotlightKeyframes")
        val spotKfs = mutableListOf<SpotlightKeyframe>()
        if (spotArr != null) {
            for (i in 0 until spotArr.length()) {
                val k = spotArr.getJSONObject(i)
                spotKfs.add(
                    SpotlightKeyframe(
                        id = k.optString("id").ifBlank { "sp_${UUID.randomUUID().toString().take(6)}" },
                        timeSec = k.optDouble("timeSec", 0.0).toFloat().coerceAtLeast(0f),
                        posX = k.optDouble("posX", 0.5).toFloat(),
                        posY = k.optDouble("posY", -0.08).toFloat(),
                        angleDeg = k.optDouble("angleDeg", 90.0).toFloat(),
                        spreadDeg = k.optDouble("spreadDeg", 44.0).toFloat(),
                        intensity = k.optDouble("intensity", 0.72).toFloat().coerceIn(0f, 1f)
                    )
                )
            }
        }
        return StageBackgroundConfig(
            type = enumOrDefault(o.optString("type"), StageBackgroundType.SPOTLIGHT_STAGE),
            seed = o.optInt("seed", 1337),
            baseColorHex = o.optInt("baseColorHex", 0xFF0A0D14.toInt()),
            spotlightColorHex = o.optInt("spotlightColorHex", 0xFF8BE9FD.toInt()),
            spotlightPosX = o.optDouble("spotlightPosX", 0.5).toFloat(),
            spotlightPosY = o.optDouble("spotlightPosY", -0.08).toFloat(),
            spotlightAngleDeg = o.optDouble("spotlightAngleDeg", 90.0).toFloat(),
            spotlightSpreadDeg = o.optDouble("spotlightSpreadDeg", 46.0).toFloat(),
            spotlightIntensity = o.optDouble("spotlightIntensity", 0.56).toFloat().coerceIn(0f, 1f),
            spotlightDustEnabled = o.optBoolean("spotlightDustEnabled", true),
            spotlightDustDensity = o.optDouble("spotlightDustDensity", 0.48).toFloat().coerceIn(0f, 1f),
            spotlightKeyframes = spotKfs,
            auraColor1Hex = o.optInt("auraColor1Hex", 0xFF00E5FF.toInt()),
            auraColor2Hex = o.optInt("auraColor2Hex", 0xFF7C4DFF.toInt()),
            auraColor3Hex = o.optInt("auraColor3Hex", 0xFFFF5252.toInt()),
            auraColor4Hex = if (o.has("auraColor4Hex")) o.optInt("auraColor4Hex") else null,
            auraSpeed = o.optDouble("auraSpeed", 0.45).toFloat().coerceIn(0f, 2.5f),
            auraIntensity = o.optDouble("auraIntensity", 0.58).toFloat().coerceIn(0.05f, 1f),
            gridPattern = enumOrDefault(o.optString("gridPattern"), MotionGridPattern.BLUEPRINT),
            gridColorHex = o.optInt("gridColorHex", 0xFF00E5FF.toInt()),
            gridSpacing = o.optDouble("gridSpacing", 72.0).toFloat().coerceIn(24f, 180f),
            gridOpacity = o.optDouble("gridOpacity", 0.20).toFloat().coerceIn(0.03f, 0.9f),
            gridPanSpeed = o.optDouble("gridPanSpeed", 16.0).toFloat().coerceIn(0f, 120f),
            gridOverlayEnabled = o.optBoolean("gridOverlayEnabled", false),
            imageLocalPath = o.optString("imageLocalPath", "").takeIf { it.isNotBlank() && File(it).exists() },
            imageDisplayName = o.optString("imageDisplayName", "").takeIf { it.isNotBlank() },
            imageScaleMode = enumOrDefault(o.optString("imageScaleMode"), ImageScaleMode.COVER),
            imageBlurRadius = o.optDouble("imageBlurRadius", 0.0).toFloat().coerceIn(0f, 25f),
            imageTintColorHex = o.optInt("imageTintColorHex", 0xFF000000.toInt()),
            imageDarkenOpacity = o.optDouble("imageDarkenOpacity", 0.42).toFloat().coerceIn(0f, 0.94f),
            imageKenBurnsEnabled = o.optBoolean("imageKenBurnsEnabled", true),
            imageKenBurnsSpeed = o.optDouble("imageKenBurnsSpeed", 0.14).toFloat().coerceIn(0f, 0.35f),
            filmGrainIntensity = o.optDouble("filmGrainIntensity", 0.08).toFloat().coerceIn(0f, 1f),
            vignetteIntensity = o.optDouble("vignetteIntensity", 0.36).toFloat().coerceIn(0f, 1f)
        )
    }

    private fun serializeMaskKeyframes(list: List<MaskKeyframe>): JSONArray {
        val arr = JSONArray()
        list.forEach { k ->
            arr.put(JSONObject().apply {
                put("id", k.id)
                put("timeSec", k.timeSec.toDouble())
                put("x", k.x.toDouble())
                put("y", k.y.toDouble())
                put("width", k.width.toDouble())
                put("height", k.height.toDouble())
                put("rotationDeg", k.rotationDeg.toDouble())
            })
        }
        return arr
    }

    private fun deserializeMaskKeyframes(arr: JSONArray?): List<MaskKeyframe> {
        if (arr == null) return emptyList()
        val out = mutableListOf<MaskKeyframe>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                MaskKeyframe(
                    id = o.optString("id").ifBlank { "mk_${UUID.randomUUID().toString().take(6)}" },
                    timeSec = o.optDouble("timeSec", 0.0).toFloat(),
                    x = o.optDouble("x", 0.0).toFloat(),
                    y = o.optDouble("y", 0.0).toFloat(),
                    width = o.optDouble("width", 380.0).toFloat(),
                    height = o.optDouble("height", 170.0).toFloat(),
                    rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat()
                )
            )
        }
        return out
    }

    private fun serializeMotionKeyframes(list: List<MotionPathKeyframe>): JSONArray {
        val arr = JSONArray()
        list.forEach { k ->
            arr.put(JSONObject().apply {
                put("id", k.id)
                put("timeSec", k.timeSec.toDouble())
                put("offsetX", k.offsetX.toDouble())
                put("offsetY", k.offsetY.toDouble())
                put("handleInX", k.handleInX.toDouble())
                put("handleInY", k.handleInY.toDouble())
                put("handleOutX", k.handleOutX.toDouble())
                put("handleOutY", k.handleOutY.toDouble())
            })
        }
        return arr
    }

    private fun deserializeMotionKeyframes(arr: JSONArray?): List<MotionPathKeyframe> {
        if (arr == null) return emptyList()
        val out = mutableListOf<MotionPathKeyframe>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                MotionPathKeyframe(
                    id = o.optString("id").ifBlank { "mp_${UUID.randomUUID().toString().take(6)}" },
                    timeSec = o.optDouble("timeSec", 0.0).toFloat(),
                    offsetX = o.optDouble("offsetX", 0.0).toFloat(),
                    offsetY = o.optDouble("offsetY", 0.0).toFloat(),
                    handleInX = o.optDouble("handleInX", -60.0).toFloat(),
                    handleInY = o.optDouble("handleInY", 0.0).toFloat(),
                    handleOutX = o.optDouble("handleOutX", 60.0).toFloat(),
                    handleOutY = o.optDouble("handleOutY", 0.0).toFloat()
                )
            )
        }
        return out
    }

    private fun serializeScalarKeyframes(list: List<ScalarKeyframe>): JSONArray {
        val arr = JSONArray()
        list.forEach { k ->
            arr.put(JSONObject().apply {
                put("id", k.id)
                put("timeSec", k.timeSec.toDouble())
                put("value", k.value.toDouble())
            })
        }
        return arr
    }

    private fun deserializeScalarKeyframes(arr: JSONArray?): List<ScalarKeyframe> {
        if (arr == null) return emptyList()
        val out = mutableListOf<ScalarKeyframe>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                ScalarKeyframe(
                    id = o.optString("id").ifBlank { "sk_${UUID.randomUUID().toString().take(6)}" },
                    timeSec = o.optDouble("timeSec", 0.0).toFloat(),
                    value = o.optDouble("value", 0.0).toFloat()
                )
            )
        }
        return out
    }

    private fun serializeParamKeyframeMap(map: Map<DestructionParam, List<ScalarKeyframe>>): JSONObject {
        val obj = JSONObject()
        map.forEach { (param, list) ->
            if (list.isNotEmpty()) {
                obj.put(param.name, serializeScalarKeyframes(list))
            }
        }
        return obj
    }

    private fun deserializeParamKeyframeMap(obj: JSONObject?): Map<DestructionParam, List<ScalarKeyframe>> {
        if (obj == null) return emptyMap()
        val out = mutableMapOf<DestructionParam, List<ScalarKeyframe>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val param = DestructionParam.entries.firstOrNull { it.name == k } ?: continue
            val list = deserializeScalarKeyframes(obj.optJSONArray(k))
            if (list.isNotEmpty()) out[param] = list
        }
        return out
    }

    private fun serializeDestructionFx(fx: DestructionFxConfig): JSONObject = JSONObject().apply {
        val sh = fx.shatter
        put("shatter", JSONObject().apply {
            put("enabled", sh.enabled)
            put("seed", sh.seed)
            put("shardCount", sh.shardCount)
            put("impactX", sh.impactX.toDouble())
            put("impactY", sh.impactY.toDouble())
            put("crackSpread", sh.crackSpread.toDouble())
            put("crackWidth", sh.crackWidth.toDouble())
            put("crackColorHex", sh.crackColorHex)
            put("crackGlowEnabled", sh.crackGlowEnabled)
            put("shatterProgress", sh.shatterProgress.toDouble())
            put("explosionForce", sh.explosionForce.toDouble())
            put("gravity", sh.gravity.toDouble())
            put("spinTorque", sh.spinTorque.toDouble())
            put("zScatterScale", sh.zScatterScale.toDouble())
            put("shockwaveRadius", sh.shockwaveRadius.toDouble())
            put("keyframes", serializeParamKeyframeMap(sh.keyframes))
        })

        val ms = fx.multiSlice
        put("multiSlice", JSONObject().apply {
            put("enabled", ms.enabled)
            put("stripCount", ms.stripCount)
            put("cutAngleDeg", ms.cutAngleDeg.toDouble())
            put("splitGap", ms.splitGap.toDouble())
            put("alternateSlide", ms.alternateSlide.toDouble())
            put("staggerSkew", ms.staggerSkew.toDouble())
            put("opacityFalloff", ms.opacityFalloff.toDouble())
            put("keyframes", serializeParamKeyframeMap(ms.keyframes))
        })

        val du = fx.dust
        put("dust", JSONObject().apply {
            put("enabled", du.enabled)
            put("seed", du.seed)
            put("dissolveProgress", du.dissolveProgress.toDouble())
            put("wipeAngleDeg", du.wipeAngleDeg.toDouble())
            put("edgeSoftness", du.edgeSoftness.toDouble())
            put("windForce", du.windForce.toDouble())
            put("turbulence", du.turbulence.toDouble())
            put("particleSize", du.particleSize.toDouble())
            put("gravity", du.gravity.toDouble())
            put("keyframes", serializeParamKeyframeMap(du.keyframes))
        })

        val gl = fx.glitch
        put("glitch", JSONObject().apply {
            put("enabled", gl.enabled)
            put("seed", gl.seed)
            put("rgbOffsetX", gl.rgbOffsetX.toDouble())
            put("rgbOffsetY", gl.rgbOffsetY.toDouble())
            put("tearIntensity", gl.tearIntensity.toDouble())
            put("glitchFps", gl.glitchFps)
            put("blockDisplacement", gl.blockDisplacement.toDouble())
            put("keyframes", serializeParamKeyframeMap(gl.keyframes))
        })

        val lq = fx.liquid
        put("liquid", JSONObject().apply {
            put("enabled", lq.enabled)
            put("seed", lq.seed)
            put("mode", lq.mode.name)
            put("amplitude", lq.amplitude.toDouble())
            put("frequency", lq.frequency.toDouble())
            put("phase", lq.phase.toDouble())
            put("dripProgress", lq.dripProgress.toDouble())
            put("keyframes", serializeParamKeyframeMap(lq.keyframes))
        })
    }

    private fun deserializeDestructionFx(o: JSONObject): DestructionFxConfig {
        val sh = o.optJSONObject("shatter")
        val ms = o.optJSONObject("multiSlice")
        val du = o.optJSONObject("dust")
        val gl = o.optJSONObject("glitch")
        val lq = o.optJSONObject("liquid")

        return DestructionFxConfig(
            shatter = if (sh != null) VoronoiShatterConfig(
                enabled = sh.optBoolean("enabled", false),
                seed = sh.optInt("seed", 42),
                shardCount = sh.optInt("shardCount", 24).coerceIn(4, 80),
                impactX = sh.optDouble("impactX", 0.0).toFloat().coerceIn(-1.2f, 1.2f),
                impactY = sh.optDouble("impactY", 0.0).toFloat().coerceIn(-1.2f, 1.2f),
                crackSpread = sh.optDouble("crackSpread", 0.0).toFloat().coerceIn(0f, 100f),
                crackWidth = sh.optDouble("crackWidth", 2.6).toFloat().coerceIn(0.5f, 14f),
                crackColorHex = sh.optInt("crackColorHex", 0xFF00E5FF.toInt()),
                crackGlowEnabled = sh.optBoolean("crackGlowEnabled", true),
                shatterProgress = sh.optDouble("shatterProgress", 0.0).toFloat().coerceIn(0f, 100f),
                explosionForce = sh.optDouble("explosionForce", 420.0).toFloat().coerceIn(20f, 1800f),
                gravity = sh.optDouble("gravity", 760.0).toFloat().coerceIn(-800f, 2200f),
                spinTorque = sh.optDouble("spinTorque", 240.0).toFloat().coerceIn(0f, 1200f),
                zScatterScale = sh.optDouble("zScatterScale", 0.55).toFloat().coerceIn(0f, 1.8f),
                shockwaveRadius = sh.optDouble("shockwaveRadius", 0.75).toFloat().coerceIn(0.15f, 2.0f),
                keyframes = deserializeParamKeyframeMap(sh.optJSONObject("keyframes"))
            ) else VoronoiShatterConfig(),
            multiSlice = if (ms != null) MultiSliceConfig(
                enabled = ms.optBoolean("enabled", false),
                stripCount = ms.optInt("stripCount", 6).coerceIn(2, 24),
                cutAngleDeg = ms.optDouble("cutAngleDeg", 0.0).toFloat(),
                splitGap = ms.optDouble("splitGap", 0.0).toFloat().coerceIn(0f, 220f),
                alternateSlide = ms.optDouble("alternateSlide", 0.0).toFloat().coerceIn(-450f, 450f),
                staggerSkew = ms.optDouble("staggerSkew", 0.0).toFloat().coerceIn(-55f, 55f),
                opacityFalloff = ms.optDouble("opacityFalloff", 0.0).toFloat().coerceIn(0f, 100f),
                keyframes = deserializeParamKeyframeMap(ms.optJSONObject("keyframes"))
            ) else MultiSliceConfig(),
            dust = if (du != null) DustDisintegrationConfig(
                enabled = du.optBoolean("enabled", false),
                seed = du.optInt("seed", 77),
                dissolveProgress = du.optDouble("dissolveProgress", 0.0).toFloat().coerceIn(0f, 100f),
                wipeAngleDeg = du.optDouble("wipeAngleDeg", 0.0).toFloat(),
                edgeSoftness = du.optDouble("edgeSoftness", 0.28).toFloat().coerceIn(0.04f, 0.90f),
                windForce = du.optDouble("windForce", 180.0).toFloat().coerceIn(0f, 800f),
                turbulence = du.optDouble("turbulence", 48.0).toFloat().coerceIn(0f, 260f),
                particleSize = du.optDouble("particleSize", 3.2).toFloat().coerceIn(1f, 14f),
                gravity = du.optDouble("gravity", -60.0).toFloat().coerceIn(-500f, 800f),
                keyframes = deserializeParamKeyframeMap(du.optJSONObject("keyframes"))
            ) else DustDisintegrationConfig(),
            glitch = if (gl != null) ProGlitchConfig(
                enabled = gl.optBoolean("enabled", false),
                seed = gl.optInt("seed", 108),
                rgbOffsetX = gl.optDouble("rgbOffsetX", 0.0).toFloat().coerceIn(-64f, 64f),
                rgbOffsetY = gl.optDouble("rgbOffsetY", 0.0).toFloat().coerceIn(-48f, 48f),
                tearIntensity = gl.optDouble("tearIntensity", 0.0).toFloat().coerceIn(0f, 100f),
                glitchFps = gl.optInt("glitchFps", 12).coerceIn(4, 60),
                blockDisplacement = gl.optDouble("blockDisplacement", 0.0).toFloat().coerceIn(0f, 100f),
                keyframes = deserializeParamKeyframeMap(gl.optJSONObject("keyframes"))
            ) else ProGlitchConfig(),
            liquid = if (lq != null) LiquidDistortionConfig(
                enabled = lq.optBoolean("enabled", false),
                seed = lq.optInt("seed", 303),
                mode = enumOrDefault(lq.optString("mode"), LiquidDistortionMode.WAVE_RIPPLE),
                amplitude = lq.optDouble("amplitude", 0.0).toFloat().coerceIn(0f, 100f),
                frequency = lq.optDouble("frequency", 2.4).toFloat().coerceIn(0.2f, 12f),
                phase = lq.optDouble("phase", 0.0).toFloat(),
                dripProgress = lq.optDouble("dripProgress", 0.0).toFloat().coerceIn(0f, 100f),
                keyframes = deserializeParamKeyframeMap(lq.optJSONObject("keyframes"))
            ) else LiquidDistortionConfig()
        )
    }

    private fun serializeProMotionKeyframeMap(map: Map<ProMotionParam, List<ScalarKeyframe>>): JSONObject {
        val obj = JSONObject()
        map.forEach { (param, list) ->
            if (list.isNotEmpty()) {
                obj.put(param.name, serializeScalarKeyframes(list))
            }
        }
        return obj
    }

    private fun deserializeProMotionKeyframeMap(obj: JSONObject?): Map<ProMotionParam, List<ScalarKeyframe>> {
        if (obj == null) return emptyMap()
        val out = mutableMapOf<ProMotionParam, List<ScalarKeyframe>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val param = ProMotionParam.entries.firstOrNull { it.name == k } ?: continue
            val list = deserializeScalarKeyframes(obj.optJSONArray(k))
            if (list.isNotEmpty()) out[param] = list
        }
        return out
    }

    private fun serializeProMotion(pm: ProMotionConfig): JSONObject = JSONObject().apply {
        val p = pm.perspective
        put("perspective", JSONObject().apply {
            put("enabled", p.enabled)
            put("skewX", p.skewX.toDouble())
            put("skewY", p.skewY.toDouble())
            put("tiltX", p.tiltX.toDouble())
            put("tiltY", p.tiltY.toDouble())
            put("perspectiveStrength", p.perspectiveStrength.toDouble())
            put("extrudeEnabled", p.extrudeEnabled)
            put("extrudeDepth", p.extrudeDepth.toDouble())
            put("extrudeAngleDeg", p.extrudeAngleDeg.toDouble())
            put("extrudeColorHex", p.extrudeColorHex)
            put("extrudeShadingGradient", p.extrudeShadingGradient)
            put("keyframes", serializeProMotionKeyframeMap(p.keyframes))
        })

        val r = pm.rangeAnimator
        put("rangeAnimator", JSONObject().apply {
            put("enabled", r.enabled)
            put("unitMode", r.unitMode.name)
            put("rangeStart", r.rangeStart.toDouble())
            put("rangeEnd", r.rangeEnd.toDouble())
            put("rangeOffset", r.rangeOffset.toDouble())
            put("smoothness", r.smoothness.toDouble())
            put("offsetX", r.offsetX.toDouble())
            put("offsetY", r.offsetY.toDouble())
            put("scalePct", r.scalePct.toDouble())
            put("rotationDeg", r.rotationDeg.toDouble())
            put("opacityPct", r.opacityPct.toDouble())
            put("blurPx", r.blurPx.toDouble())
            put("keyframes", serializeProMotionKeyframeMap(r.keyframes))
        })

        val sp = pm.spring
        put("spring", JSONObject().apply {
            put("enabled", sp.enabled)
            put("stiffness", sp.stiffness.toDouble())
            put("damping", sp.damping.toDouble())
        })

        val ap = pm.autoPush
        put("autoPush", JSONObject().apply {
            put("enabled", ap.enabled)
            if (!ap.targetBlockId.isNullOrBlank()) put("targetBlockId", ap.targetBlockId)
            put("paddingPx", ap.paddingPx.toDouble())
            put("axis", ap.axis.name)
        })

        val ec = pm.echo
        put("echo", JSONObject().apply {
            put("enabled", ec.enabled)
            put("copies", ec.copies.toDouble())
            put("frameDelay", ec.frameDelay.toDouble())
            put("opacityDecay", ec.opacityDecay.toDouble())
            put("tintEnabled", ec.tintEnabled)
            put("tintColorHex", ec.tintColorHex)
            put("keyframes", serializeProMotionKeyframeMap(ec.keyframes))
        })

        val rv = pm.revealAndArc
        put("revealAndArc", JSONObject().apply {
            put("revealMode", rv.revealMode.name)
            put("typewriterProgress", rv.typewriterProgress.toDouble())
            put("cursorEnabled", rv.cursorEnabled)
            put("cursorStyle", rv.cursorStyle.name)
            put("counterValue", rv.counterValue.toDouble())
            put("counterPrefix", rv.counterPrefix)
            put("counterSuffix", rv.counterSuffix)
            put("counterDecimals", rv.counterDecimals)
            put("counterUseCommas", rv.counterUseCommas)
            put("arcEnabled", rv.arcEnabled)
            put("arcRadius", rv.arcRadius.toDouble())
            put("arcOffsetDeg", rv.arcOffsetDeg.toDouble())
            put("keyframes", serializeProMotionKeyframeMap(rv.keyframes))
        })
    }

    private fun deserializeProMotion(o: JSONObject): ProMotionConfig {
        val p = o.optJSONObject("perspective")
        val r = o.optJSONObject("rangeAnimator")
        val sp = o.optJSONObject("spring")
        val ap = o.optJSONObject("autoPush")
        val ec = o.optJSONObject("echo")
        val rv = o.optJSONObject("revealAndArc")

        return ProMotionConfig(
            perspective = if (p != null) Perspective3DConfig(
                enabled = p.optBoolean("enabled", false),
                skewX = p.optDouble("skewX", 0.0).toFloat().coerceIn(-68f, 68f),
                skewY = p.optDouble("skewY", 0.0).toFloat().coerceIn(-68f, 68f),
                tiltX = p.optDouble("tiltX", 0.0).toFloat().coerceIn(-88f, 88f),
                tiltY = p.optDouble("tiltY", 0.0).toFloat().coerceIn(-88f, 88f),
                perspectiveStrength = p.optDouble("perspectiveStrength", 58.0).toFloat().coerceIn(0f, 100f),
                extrudeEnabled = p.optBoolean("extrudeEnabled", false),
                extrudeDepth = p.optDouble("extrudeDepth", 16.0).toFloat().coerceIn(0f, 80f),
                extrudeAngleDeg = p.optDouble("extrudeAngleDeg", 135.0).toFloat(),
                extrudeColorHex = p.optInt("extrudeColorHex", 0xFF1D2C4F.toInt()),
                extrudeShadingGradient = p.optBoolean("extrudeShadingGradient", true),
                keyframes = deserializeProMotionKeyframeMap(p.optJSONObject("keyframes"))
            ) else Perspective3DConfig(),
            rangeAnimator = if (r != null) RangeAnimatorConfig(
                enabled = r.optBoolean("enabled", false),
                unitMode = enumOrDefault(r.optString("unitMode"), RangeUnitMode.WORDS),
                rangeStart = r.optDouble("rangeStart", 0.0).toFloat().coerceIn(0f, 100f),
                rangeEnd = r.optDouble("rangeEnd", 100.0).toFloat().coerceIn(0f, 100f),
                rangeOffset = r.optDouble("rangeOffset", 0.0).toFloat().coerceIn(-100f, 100f),
                smoothness = r.optDouble("smoothness", 38.0).toFloat().coerceIn(0f, 100f),
                offsetX = r.optDouble("offsetX", 0.0).toFloat().coerceIn(-400f, 400f),
                offsetY = r.optDouble("offsetY", 56.0).toFloat().coerceIn(-400f, 400f),
                scalePct = r.optDouble("scalePct", 74.0).toFloat().coerceIn(5f, 300f),
                rotationDeg = r.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-180f, 180f),
                opacityPct = r.optDouble("opacityPct", 0.0).toFloat().coerceIn(0f, 100f),
                blurPx = r.optDouble("blurPx", 0.0).toFloat().coerceIn(0f, 28f),
                keyframes = deserializeProMotionKeyframeMap(r.optJSONObject("keyframes"))
            ) else RangeAnimatorConfig(),
            spring = if (sp != null) SpringSolverConfig(
                enabled = sp.optBoolean("enabled", false),
                stiffness = sp.optDouble("stiffness", 180.0).toFloat().coerceIn(30f, 700f),
                damping = sp.optDouble("damping", 14.0).toFloat().coerceIn(2.5f, 60f)
            ) else SpringSolverConfig(),
            autoPush = if (ap != null) AutoPushConfig(
                enabled = ap.optBoolean("enabled", false),
                targetBlockId = ap.optString("targetBlockId", "").takeIf { it.isNotBlank() },
                paddingPx = ap.optDouble("paddingPx", 26.0).toFloat().coerceIn(0f, 200f),
                axis = enumOrDefault(ap.optString("axis"), PushAxisMode.X)
            ) else AutoPushConfig(),
            echo = if (ec != null) EchoTrailConfig(
                enabled = ec.optBoolean("enabled", false),
                copies = ec.optDouble("copies", 5.0).toFloat().coerceIn(0f, 12f),
                frameDelay = ec.optDouble("frameDelay", 2.0).toFloat().coerceIn(0.25f, 12f),
                opacityDecay = ec.optDouble("opacityDecay", 0.65).toFloat().coerceIn(0.12f, 0.96f),
                tintEnabled = ec.optBoolean("tintEnabled", false),
                tintColorHex = ec.optInt("tintColorHex", 0xFF00E5FF.toInt()),
                keyframes = deserializeProMotionKeyframeMap(ec.optJSONObject("keyframes"))
            ) else EchoTrailConfig(),
            revealAndArc = if (rv != null) RevealAndArcConfig(
                revealMode = enumOrDefault(rv.optString("revealMode"), RevealContentMode.NORMAL),
                typewriterProgress = rv.optDouble("typewriterProgress", 100.0).toFloat().coerceIn(0f, 100f),
                cursorEnabled = rv.optBoolean("cursorEnabled", true),
                cursorStyle = enumOrDefault(rv.optString("cursorStyle"), TypewriterCursorStyle.LINE),
                counterValue = rv.optDouble("counterValue", 1000.0).toFloat(),
                counterPrefix = rv.optString("counterPrefix", ""),
                counterSuffix = rv.optString("counterSuffix", "+"),
                counterDecimals = rv.optInt("counterDecimals", 0).coerceIn(0, 3),
                counterUseCommas = rv.optBoolean("counterUseCommas", true),
                arcEnabled = rv.optBoolean("arcEnabled", false),
                arcRadius = rv.optDouble("arcRadius", 340.0).toFloat().coerceIn(-1000f, 1000f),
                arcOffsetDeg = rv.optDouble("arcOffsetDeg", 0.0).toFloat().coerceIn(-180f, 180f),
                keyframes = deserializeProMotionKeyframeMap(rv.optJSONObject("keyframes"))
            ) else RevealAndArcConfig()
        )
    }

    private fun serializeCinematicKeyframeMap(map: Map<CinematicParam, List<ScalarKeyframe>>): JSONObject {
        val obj = JSONObject()
        map.forEach { (param, list) ->
            if (list.isNotEmpty()) {
                obj.put(param.name, serializeScalarKeyframes(list))
            }
        }
        return obj
    }

    private fun deserializeCinematicKeyframeMap(obj: JSONObject?): Map<CinematicParam, List<ScalarKeyframe>> {
        if (obj == null) return emptyMap()
        val out = mutableMapOf<CinematicParam, List<ScalarKeyframe>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val param = CinematicParam.entries.firstOrNull { it.name == k } ?: continue
            val list = deserializeScalarKeyframes(obj.optJSONArray(k))
            if (list.isNotEmpty()) out[param] = list
        }
        return out
    }

    private fun serializeShake(s: DeterministicShakeConfig): JSONObject = JSONObject().apply {
        put("enabled", s.enabled)
        put("seed", s.seed)
        put("amplitudeX", s.amplitudeX.toDouble())
        put("amplitudeY", s.amplitudeY.toDouble())
        put("frequencyHz", s.frequencyHz.toDouble())
        put("rotationDeg", s.rotationDeg.toDouble())
        put("keyframes", serializeCinematicKeyframeMap(s.keyframes))
    }

    private fun deserializeShake(o: JSONObject): DeterministicShakeConfig = DeterministicShakeConfig(
        enabled = o.optBoolean("enabled", false),
        seed = o.optInt("seed", 42),
        amplitudeX = o.optDouble("amplitudeX", 18.0).toFloat().coerceIn(0f, 240f),
        amplitudeY = o.optDouble("amplitudeY", 14.0).toFloat().coerceIn(0f, 240f),
        frequencyHz = o.optDouble("frequencyHz", 8.5).toFloat().coerceIn(0.2f, 36f),
        rotationDeg = o.optDouble("rotationDeg", 2.4).toFloat().coerceIn(0f, 45f),
        keyframes = deserializeCinematicKeyframeMap(o.optJSONObject("keyframes"))
    )

    private fun serializeCinematicFx(cfx: CinematicFxConfig): JSONObject = JSONObject().apply {
        put("blendMode", cfx.blendMode.name)
        val ls = cfx.lightSweep
        put("lightSweep", JSONObject().apply {
            put("enabled", ls.enabled)
            put("positionPct", ls.positionPct.toDouble())
            put("angleDeg", ls.angleDeg.toDouble())
            put("widthPct", ls.widthPct.toDouble())
            put("softnessPct", ls.softnessPct.toDouble())
            put("intensityPct", ls.intensityPct.toDouble())
            put("colorHex", ls.colorHex)
            put("keyframes", serializeCinematicKeyframeMap(ls.keyframes))
        })
        put("shake", serializeShake(cfx.shake))
        val lb = cfx.lensBlur
        put("lensBlur", JSONObject().apply {
            put("enabled", lb.enabled)
            put("gaussianRadius", lb.gaussianRadius.toDouble())
            put("directionalMode", lb.directionalMode.name)
            put("directionalAmount", lb.directionalAmount.toDouble())
            put("directionalAngleDeg", lb.directionalAngleDeg.toDouble())
            put("keyframes", serializeCinematicKeyframeMap(lb.keyframes))
        })
        val tp = cfx.trimPath
        put("trimPath", JSONObject().apply {
            put("enabled", tp.enabled)
            put("shape", tp.shape.name)
            put("trimStartPct", tp.trimStartPct.toDouble())
            put("trimEndPct", tp.trimEndPct.toDouble())
            put("trimOffsetDeg", tp.trimOffsetDeg.toDouble())
            put("strokeWidth", tp.strokeWidth.toDouble())
            put("paddingPx", tp.paddingPx.toDouble())
            put("colorHex", tp.colorHex)
            put("lineCap", tp.lineCap.name)
            put("dashed", tp.dashed)
            put("glowEnabled", tp.glowEnabled)
            put("behindText", tp.behindText)
            put("keyframes", serializeCinematicKeyframeMap(tp.keyframes))
        })
    }

    private fun deserializeCinematicFx(o: JSONObject): CinematicFxConfig {
        val ls = o.optJSONObject("lightSweep")
        val sh = o.optJSONObject("shake")
        val lb = o.optJSONObject("lensBlur")
        val tp = o.optJSONObject("trimPath")

        return CinematicFxConfig(
            blendMode = enumOrDefault(o.optString("blendMode"), LayerBlendMode.NORMAL),
            lightSweep = if (ls != null) LightSweepConfig(
                enabled = ls.optBoolean("enabled", false),
                positionPct = ls.optDouble("positionPct", 45.0).toFloat().coerceIn(-120f, 220f),
                angleDeg = ls.optDouble("angleDeg", 28.0).toFloat().coerceIn(-85f, 85f),
                widthPct = ls.optDouble("widthPct", 24.0).toFloat().coerceIn(4f, 140f),
                softnessPct = ls.optDouble("softnessPct", 46.0).toFloat().coerceIn(0f, 100f),
                intensityPct = ls.optDouble("intensityPct", 92.0).toFloat().coerceIn(0f, 180f),
                colorHex = ls.optInt("colorHex", 0xFFFFFFFF.toInt()),
                keyframes = deserializeCinematicKeyframeMap(ls.optJSONObject("keyframes"))
            ) else LightSweepConfig(),
            shake = if (sh != null) deserializeShake(sh) else DeterministicShakeConfig(),
            lensBlur = if (lb != null) LensBlurConfig(
                enabled = lb.optBoolean("enabled", false),
                gaussianRadius = lb.optDouble("gaussianRadius", 0.0).toFloat().coerceIn(0f, 60f),
                directionalMode = enumOrDefault(lb.optString("directionalMode"), DirectionalBlurMode.LINEAR),
                directionalAmount = lb.optDouble("directionalAmount", 0.0).toFloat().coerceIn(0f, 100f),
                directionalAngleDeg = lb.optDouble("directionalAngleDeg", 0.0).toFloat(),
                keyframes = deserializeCinematicKeyframeMap(lb.optJSONObject("keyframes"))
            ) else LensBlurConfig(),
            trimPath = if (tp != null) TrimPathConfig(
                enabled = tp.optBoolean("enabled", false),
                shape = enumOrDefault(tp.optString("shape"), TrimPathShape.UNDERLINE),
                trimStartPct = tp.optDouble("trimStartPct", 0.0).toFloat().coerceIn(0f, 100f),
                trimEndPct = tp.optDouble("trimEndPct", 100.0).toFloat().coerceIn(0f, 100f),
                trimOffsetDeg = tp.optDouble("trimOffsetDeg", 0.0).toFloat(),
                strokeWidth = tp.optDouble("strokeWidth", 6.0).toFloat().coerceIn(1f, 32f),
                paddingPx = tp.optDouble("paddingPx", 18.0).toFloat().coerceIn(0f, 100f),
                colorHex = tp.optInt("colorHex", 0xFF00E5FF.toInt()),
                lineCap = enumOrDefault(tp.optString("lineCap"), TrimLineCap.ROUND),
                dashed = tp.optBoolean("dashed", false),
                glowEnabled = tp.optBoolean("glowEnabled", true),
                behindText = tp.optBoolean("behindText", false),
                keyframes = deserializeCinematicKeyframeMap(tp.optJSONObject("keyframes"))
            ) else TrimPathConfig()
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
