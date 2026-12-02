package com.example.studio.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.studio.model.BackgroundMode
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.EasingType
import com.example.studio.model.EnterAnimation
import com.example.studio.model.ExportRangeMode
import com.example.studio.model.ExportState
import com.example.studio.model.KineticProject
import com.example.studio.model.LinkRelation
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.containsArabic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Production-audited Adobe After Effects ExtendScript (.jsx) generator:
 * - UTF-8 BOM (0xEF, 0xBB, 0xBF) encoded so Arabic RTL text stays 100% intact in AE.
 * - Strict ES3 ExtendScript syntax wrapped in undo group.
 * - Dimension-safe KeyframeEase helper properly distinguishing spatial (1D) vs non-spatial (1D/2D/3D) properties.
 * - Dimension-safe setSpatialTangentsAtKey for curved Bezier Motion Paths.
 * - Native valueAtTime expressions on child layers with Follow Delay.
 * - Full Composition Markers (golden Beat Markers), Shape Layers, Track Mattes (Alpha & Alpha Inverted),
 *   Camera_Controller Null rig, and Linear Wipe / Shatter effects.
 */
class AfterEffectsScriptExporter(
    private val context: Context,
    private val bitmapCache: WordBitmapCache
) {
    suspend fun exportScript(project: KineticProject): ExportState = withContext(Dispatchers.IO) {
        try {
            val (compW, compH) = project.aspectRatio.dimensionsFor(project.exportSettings.resolution)
            val fps = project.exportSettings.fps.coerceIn(24, 60)
            val jsxContent = buildExtendScript(project, compW, compH, fps)

            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportsDir, "MotionFrame_AE.jsx")

            // Write UTF-8 BOM (0xEF, 0xBB, 0xBF) followed by UTF-8 payload
            FileOutputStream(outFile).use { fos ->
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                fos.write(jsxContent.toByteArray(Charsets.UTF_8))
            }

            val savedToDownloads = saveJsxToDownloads(outFile)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val sizeKb = (outFile.length() / 1024L).coerceAtLeast(1L)

            ExportState.Completed(
                fileName = outFile.name,
                displayLocation = if (savedToDownloads) {
                    "Saved to Downloads/MotionFrame (.jsx)"
                } else {
                    "After Effects ExtendScript (.jsx) ready"
                },
                shareUri = shareUri,
                mimeType = "text/plain",
                fileSizeKb = sizeKb,
                badge = "AE EXTENDSCRIPT"
            )
        } catch (e: Exception) {
            ExportState.Failed("AE Script export failed: ${e.message ?: "Unknown error"}")
        }
    }

    fun buildExtendScript(
        project: KineticProject,
        compW: Int,
        compH: Int,
        fps: Int
    ): String {
        val sb = StringBuilder(12288)
        val duration = project.totalDuration
        val (workStart, workEnd) = project.resolvedExportRange()
        val solved = LayoutAndCameraSolver.solveBlocks(project, bitmapCache, 0f)
        val bgRgb = when (project.backgroundMode) {
            BackgroundMode.DARK_STUDIO -> colorIntToAeArray(project.stageBackground.baseColorHex)
            BackgroundMode.CUSTOM_SOLID -> colorIntToAeArray(project.customBgColor)
            BackgroundMode.CHROMA_GREEN -> "[0.0, 1.0, 0.0]"
            BackgroundMode.TRANSPARENT_ALPHA -> "[0.0, 0.0, 0.0]"
        }
        val baseName = project.name.ifBlank { "Comp" }
        val prefixedCompName = if (baseName.startsWith("MotionFrame", ignoreCase = true)) {
            baseName
        } else {
            "MotionFrame_$baseName"
        }
        val compName = escapeJs(prefixedCompName)

        sb.appendLine("// MotionFrame -> Adobe After Effects ExtendScript (.jsx)")
        sb.appendLine("// UTF-8 BOM encoded for native Arabic (RTL) & English compatibility.")
        sb.appendLine("// Run inside After Effects: File > Scripts > Run Script File...")
        sb.appendLine("(function () {")
        sb.appendLine("    if (!app.project) { app.newProject(); }")
        sb.appendLine("    app.beginUndoGroup(\"MotionFrame Pro Import\");")
        sb.appendLine()
        sb.appendLine("    // Audited dimension-safe KeyframeEase helper:")
        sb.appendLine("    // Spatial props (Position/Anchor) & 1D props (Rotation/Opacity) require 1-element ease arrays;")
        sb.appendLine("    // Non-spatial 2D/3D props (Scale/Rect Size) require matching 2D/3D ease arrays.")
        sb.appendLine("    function applyEase(prop, keyIdx, inSpeed, inInfluence, outSpeed, outInfluence) {")
        sb.appendLine("        if (!prop || keyIdx < 1 || keyIdx > prop.numKeys) { return; }")
        sb.appendLine("        var pvt = prop.propertyValueType;")
        sb.appendLine("        var dims = 1;")
        sb.appendLine("        if (pvt === PropertyValueType.OneD || pvt === PropertyValueType.TwoD_SPATIAL || pvt === PropertyValueType.ThreeD_SPATIAL) {")
        sb.appendLine("            dims = 1;")
        sb.appendLine("        } else if (pvt === PropertyValueType.TwoD) {")
        sb.appendLine("            dims = 2;")
        sb.appendLine("        } else if (pvt === PropertyValueType.ThreeD) {")
        sb.appendLine("            dims = 3;")
        sb.appendLine("        } else {")
        sb.appendLine("            var val = prop.keyValue(keyIdx);")
        sb.appendLine("            dims = (val instanceof Array) ? val.length : 1;")
        sb.appendLine("        }")
        sb.appendLine("        var clampedIn = Math.max(0.1, Math.min(100, inInfluence));")
        sb.appendLine("        var clampedOut = Math.max(0.1, Math.min(100, outInfluence));")
        sb.appendLine("        var easeInArr = [];")
        sb.appendLine("        var easeOutArr = [];")
        sb.appendLine("        for (var d = 0; d < dims; d++) {")
        sb.appendLine("            easeInArr.push(new KeyframeEase(inSpeed, clampedIn));")
        sb.appendLine("            easeOutArr.push(new KeyframeEase(outSpeed, clampedOut));")
        sb.appendLine("        }")
        sb.appendLine("        prop.setTemporalEaseAtKey(keyIdx, easeInArr, easeOutArr);")
        sb.appendLine("    }")
        sb.appendLine()
        sb.appendLine("    // Dimension-safe Spatial Bezier Tangent helper (handles both 2D and 3D spatial Position)")
        sb.appendLine("    function applySpatialTangents(prop, keyIdx, inX, inY, outX, outY) {")
        sb.appendLine("        if (!prop || keyIdx < 1 || keyIdx > prop.numKeys) { return; }")
        sb.appendLine("        try {")
        sb.appendLine("            var v = prop.keyValue(keyIdx);")
        sb.appendLine("            if (v instanceof Array && v.length === 3) {")
        sb.appendLine("                prop.setSpatialTangentsAtKey(keyIdx, [inX, inY, 0], [outX, outY, 0]);")
        sb.appendLine("            } else {")
        sb.appendLine("                prop.setSpatialTangentsAtKey(keyIdx, [inX, inY], [outX, outY]);")
        sb.appendLine("            }")
        sb.appendLine("        } catch (spErr) {}")
        sb.appendLine("    }")
        sb.appendLine()
        sb.appendLine("    function setCenterAnchor(layer, sampleTime) {")
        sb.appendLine("        try {")
        sb.appendLine("            var rect = layer.sourceRectAtTime(sampleTime, false);")
        sb.appendLine("            layer.property(\"ADBE Transform Group\").property(\"ADBE Anchor Point\").setValue([")
        sb.appendLine("                rect.left + (rect.width / 2.0),")
        sb.appendLine("                rect.top + (rect.height / 2.0)")
        sb.appendLine("            ]);")
        sb.appendLine("        } catch (e) {}")
        sb.appendLine("    }")
        sb.appendLine()
        sb.appendLine("    function addVectorMatteGeometry(vectorsGroup, shapeType, w, h) {")
        sb.appendLine("        if (shapeType === \"ELLIPSE\") {")
        sb.appendLine("            var el = vectorsGroup.addProperty(\"ADBE Vector Shape - Ellipse\");")
        sb.appendLine("            el.property(\"ADBE Vector Ellipse Size\").setValue([w, h]);")
        sb.appendLine("            return el.property(\"ADBE Vector Ellipse Size\");")
        sb.appendLine("        } else {")
        sb.appendLine("            var rc = vectorsGroup.addProperty(\"ADBE Vector Shape - Rect\");")
        sb.appendLine("            rc.property(\"ADBE Vector Rect Size\").setValue([w, h]);")
        sb.appendLine("            return rc.property(\"ADBE Vector Rect Size\");")
        sb.appendLine("        }")
        sb.appendLine("    }")
        sb.appendLine()
        sb.appendLine("    // 1. Create Composition")
        sb.appendLine("    var comp = app.project.items.addComp(\"$compName\", $compW, $compH, 1.0, ${fmt(duration)}, $fps);")
        sb.appendLine("    comp.bgColor = $bgRgb;")
        sb.appendLine("    comp.motionBlur = true;")
        sb.appendLine("    comp.shutterAngle = 180;")
        if (project.exportSettings.rangeMode == ExportRangeMode.WORK_AREA) {
            val workDur = (workEnd - workStart).coerceAtLeast(0.25f)
            sb.appendLine("    try { comp.workAreaStart = ${fmt(workStart)}; comp.workAreaDuration = ${fmt(workDur)}; } catch (waErr) {}")
        }
        sb.appendLine()
        sb.appendLine("    // 2. Create Master 2D Camera_Controller Null Layer")
        sb.appendLine("    var camCtrl = comp.layers.addNull();")
        sb.appendLine("    camCtrl.name = \"Camera_Controller\";")
        sb.appendLine("    camCtrl.label = 10;")
        sb.appendLine("    var camTransform = camCtrl.property(\"ADBE Transform Group\");")
        sb.appendLine("    camTransform.property(\"ADBE Anchor Point\").setValue([0, 0]);")
        sb.appendLine("    var camPos = camTransform.property(\"ADBE Position\");")
        sb.appendLine("    var camScale = camTransform.property(\"ADBE Scale\");")
        sb.appendLine("    var camRot = camTransform.property(\"ADBE Rotate Z\");")
        sb.appendLine()

        val camTimes = buildCameraKeyframeTimes(project)
        val camEaseInInfl = (62f + project.camera.smoothness * 26f).coerceIn(45f, 92f)
        val camEaseOutInfl = (35f + project.camera.smoothness * 35f).coerceIn(25f, 82f)

        sb.appendLine("    // Keyframe Virtual Camera path (Position, Scale, Rotation)")
        camTimes.forEachIndexed { kIdx, tSec ->
            val solvedAtT = LayoutAndCameraSolver.solveBlocks(project, bitmapCache, tSec)
            val cam = LayoutAndCameraSolver.solveCamera(
                project = project,
                solvedBlocks = solvedAtT,
                timeSec = tSec,
                viewportWidth = compW.toFloat(),
                viewportHeight = compH.toFloat()
            )
            val negRad = -cam.rotationDeg * (PI.toFloat() / 180f)
            val cosR = cos(negRad)
            val sinR = sin(negRad)
            val rotCamX = cam.x * cosR - cam.y * sinR
            val rotCamY = cam.x * sinR + cam.y * cosR
            val aePosX = compW * 0.5f + cam.shakeX - cam.zoom * rotCamX
            val aePosY = compH * 0.5f + cam.shakeY - cam.zoom * rotCamY
            val aeScale = cam.zoom * 100f
            val aeRot = -cam.rotationDeg

            val keyNumber = kIdx + 1
            sb.appendLine("    camPos.setValueAtTime(${fmt(tSec)}, [${fmt(aePosX)}, ${fmt(aePosY)}]);")
            sb.appendLine("    camScale.setValueAtTime(${fmt(tSec)}, [${fmt(aeScale)}, ${fmt(aeScale)}]);")
            sb.appendLine("    camRot.setValueAtTime(${fmt(tSec)}, ${fmt(aeRot)});")
            sb.appendLine("    applyEase(camPos, $keyNumber, 0, ${fmt(camEaseInInfl)}, 0, ${fmt(camEaseOutInfl)});")
            sb.appendLine("    applyEase(camScale, $keyNumber, 0, ${fmt(camEaseInInfl)}, 0, ${fmt(camEaseOutInfl)});")
            sb.appendLine("    applyEase(camRot, $keyNumber, 0, ${fmt(camEaseInInfl)}, 0, ${fmt(camEaseOutInfl)});")
        }
        sb.appendLine()

        // 3. Export Standalone Visible Shape Layers (if any)
        val visibleShapes = project.shapeLayers.filter { it.visibleAsLayer }
        if (visibleShapes.isNotEmpty()) {
            sb.appendLine("    // 3. Standalone Shape Layers")
            visibleShapes.forEachIndexed { sIdx, sh ->
                val firstK = sh.keyframes.firstOrNull() ?: MaskKeyframe("sk", 0f, 0f, 0f, 400f, 180f, 0f)
                sb.appendLine("    try {")
                sb.appendLine("        var shLayer_$sIdx = comp.layers.addShape();")
                sb.appendLine("        shLayer_$sIdx.name = \"${escapeJs(sh.name)}\";")
                sb.appendLine("        shLayer_$sIdx.parent = camCtrl;")
                sb.appendLine("        var shGrp_$sIdx = shLayer_$sIdx.property(\"ADBE Root Vectors Group\").addProperty(\"ADBE Vector Group\");")
                sb.appendLine("        var shVec_$sIdx = shGrp_$sIdx.property(\"ADBE Vectors Group\");")
                sb.appendLine("        addVectorMatteGeometry(shVec_$sIdx, \"${sh.type.name}\", ${fmt(firstK.width)}, ${fmt(firstK.height)});")
                sb.appendLine("        var shFill_$sIdx = shVec_$sIdx.addProperty(\"ADBE Vector Graphic - Fill\");")
                sb.appendLine("        shFill_$sIdx.property(\"ADBE Vector Fill Color\").setValue(${colorIntToAeArray(sh.colorHex)});")
                sb.appendLine("        shLayer_$sIdx.property(\"ADBE Transform Group\").property(\"ADBE Position\").setValue([${fmt(firstK.x)}, ${fmt(firstK.y)}]);")
                sb.appendLine("        shLayer_$sIdx.property(\"ADBE Transform Group\").property(\"ADBE Rotate Z\").setValue(${fmt(firstK.rotationDeg)});")
                sb.appendLine("    } catch (shLayerErr) {}")
            }
            sb.appendLine()
        }

        // 4. Linked Kinetic Typography Layers + Track Mattes + Bezier Motion Paths + Follow Delay
        sb.appendLine("    // 4. Linked Kinetic Typography Layers")
        sb.appendLine("    var createdLayers = [];")
        sb.appendLine()

        solved.forEachIndexed { idx, item ->
            val block = item.block
            val varName = "txtLayer_$idx"
            val escapedText = escapeJs(block.text)
            val fillRgb = colorIntToAeArray(block.colorHex)
            val (outInfl, inInfl) = bezierToAeInfluences(block.effectiveBezierSpec())
            val enterEnd = (block.startTime + 0.52f).coerceAtMost(duration)
            val parentLayerIdx = if (item.parentIndex in 0 until idx) item.parentIndex else -1
            val isOrigin = parentLayerIdx < 0

            sb.appendLine("    // Block ${idx + 1}: \"$escapedText\" (${block.linkRelation.label}, ${block.easing.label})")
            sb.appendLine("    var $varName = comp.layers.addText(\"$escapedText\");")
            sb.appendLine("    $varName.name = \"Block_${String.format(Locale.US, "%02d", idx + 1)}_${escapeJs(block.text.take(18))}\";")
            sb.appendLine("    $varName.inPoint = ${fmt(block.startTime)};")
            val outPt = if (block.breakExitAnimation != BreakExitAnimation.NONE) {
                (block.endTime + 0.72f).coerceAtMost(duration)
            } else {
                duration
            }
            sb.appendLine("    $varName.outPoint = ${fmt(outPt)};")
            sb.appendLine("    $varName.motionBlur = true;")
            sb.appendLine("    var doc_$idx = $varName.property(\"ADBE Text Properties\").property(\"ADBE Text Document\").value;")
            sb.appendLine("    doc_$idx.fontSize = ${fmt(block.fontSize)};")
            sb.appendLine("    doc_$idx.applyFill = ${block.style.fillOpacity > 0.04f};")
            sb.appendLine("    doc_$idx.fillColor = $fillRgb;")
            if (block.style.strokeEnabled && block.style.strokeWidth > 0.2f) {
                val strokeRgb = colorIntToAeArray(block.style.strokeColorHex)
                sb.appendLine("    doc_$idx.applyStroke = true;")
                sb.appendLine("    doc_$idx.strokeColor = $strokeRgb;")
                sb.appendLine("    doc_$idx.strokeWidth = ${fmt(block.style.strokeWidth)};")
                sb.appendLine("    doc_$idx.strokeOverFill = false;")
            }
            sb.appendLine("    doc_$idx.justification = ParagraphJustification.CENTER_JUSTIFY;")
            val resolvedAeFont = if (!block.customFontFamily.isNullOrBlank()) {
                val customEntry = project.customFonts.firstOrNull {
                    it.familyName.equals(block.customFontFamily, ignoreCase = true)
                }
                escapeJs(customEntry?.aePostScriptName ?: block.customFontFamily)
            } else {
                block.font.aePostScriptName
            }
            sb.appendLine("    try { doc_$idx.font = \"$resolvedAeFont\"; } catch (fontErr) {}")
            if (!block.customFontFamily.isNullOrBlank()) {
                sb.appendLine("    try { doc_$idx.fontFamily = \"${escapeJs(block.customFontFamily)}\"; } catch (ffErr) {}")
            }
            if (!containsArabic(block.text) && (abs(block.trackingStart) > 0.001f || abs(block.trackingEnd) > 0.001f)) {
                sb.appendLine("    doc_$idx.tracking = ${fmt(block.trackingEnd * 1000f)};")
            }
            sb.appendLine("    $varName.property(\"ADBE Text Properties\").property(\"ADBE Text Document\").setValue(doc_$idx);")
            sb.appendLine("    setCenterAnchor($varName, ${fmt(block.startTime)});")

            // Parenting & Linked / Manual Layout Positioning
            sb.appendLine("    var xf_$idx = $varName.property(\"ADBE Transform Group\");")
            if (isOrigin) {
                sb.appendLine("    $varName.parent = camCtrl;")
                sb.appendLine("    xf_$idx.property(\"ADBE Position\").setValue([${fmt(item.baseWorldX)}, ${fmt(item.baseWorldY)}]);")
                sb.appendLine("    xf_$idx.property(\"ADBE Rotate Z\").setValue(${fmt(item.worldRotationDeg)});")
            } else {
                sb.appendLine("    $varName.parent = createdLayers[$parentLayerIdx];")
                sb.appendLine("    xf_$idx.property(\"ADBE Position\").setValue([${fmt(item.localOffsetX)}, ${fmt(item.localOffsetY)}]);")
                sb.appendLine("    xf_$idx.property(\"ADBE Rotate Z\").setValue(${fmt(item.localRotationDeg)});")
            }

            val baseX = if (isOrigin) item.baseWorldX else item.localOffsetX
            val baseY = if (isOrigin) item.baseWorldY else item.localOffsetY
            var lastPosKeyTime = block.startTime

            // Curved Spatial Bezier Motion Path with dimension-safe spatial tangents & temporal KeyframeEase
            if (block.positionKeyframes.size >= 2) {
                val sortedMp = block.positionKeyframes.sortedBy { it.timeSec }
                sb.appendLine("    // Curved Spatial Motion Path with Bezier Tangents")
                sb.appendLine("    var mpPos_$idx = xf_$idx.property(\"ADBE Position\");")
                sortedMp.forEachIndexed { mpIdx, kf ->
                    val kNum = mpIdx + 1
                    lastPosKeyTime = max(lastPosKeyTime, kf.timeSec)
                    sb.appendLine("    mpPos_$idx.setValueAtTime(${fmt(kf.timeSec)}, [${fmt(baseX + kf.offsetX)}, ${fmt(baseY + kf.offsetY)}]);")
                    sb.appendLine("    applySpatialTangents(mpPos_$idx, $kNum, ${fmt(kf.handleInX)}, ${fmt(kf.handleInY)}, ${fmt(kf.handleOutX)}, ${fmt(kf.handleOutY)});")
                    sb.appendLine("    applyEase(mpPos_$idx, $kNum, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                }
            }

            // Enter Animation Keyframes
            when (block.enterAnimation) {
                EnterAnimation.HEAVY_SLAM -> {
                    sb.appendLine("    var sc_$idx = xf_$idx.property(\"ADBE Scale\");")
                    sb.appendLine("    sc_$idx.setValueAtTime(${fmt(block.startTime)}, [235, 235]);")
                    sb.appendLine("    sc_$idx.setValueAtTime(${fmt(enterEnd)}, [100, 100]);")
                    sb.appendLine("    applyEase(sc_$idx, 1, 0, 10, 0, ${fmt(outInfl)});")
                    sb.appendLine("    applyEase(sc_$idx, 2, 0, ${fmt(inInfl)}, 0, 10);")
                    sb.appendLine("    var op_$idx = xf_$idx.property(\"ADBE Opacity\");")
                    sb.appendLine("    op_$idx.setValueAtTime(${fmt(block.startTime)}, 0);")
                    sb.appendLine("    op_$idx.setValueAtTime(${fmt(block.startTime + 0.16f)}, 100);")
                    sb.appendLine("    applyEase(op_$idx, 1, 0, 10, 0, 55);")
                    sb.appendLine("    applyEase(op_$idx, 2, 0, 75, 0, 10);")
                }

                EnterAnimation.KINETIC_PUSH -> {
                    sb.appendLine("    var sc_$idx = xf_$idx.property(\"ADBE Scale\");")
                    sb.appendLine("    sc_$idx.setValueAtTime(${fmt(block.startTime)}, [72, 72]);")
                    sb.appendLine("    sc_$idx.setValueAtTime(${fmt(enterEnd)}, [100, 100]);")
                    sb.appendLine("    applyEase(sc_$idx, 1, 0, 10, 0, ${fmt(outInfl)});")
                    sb.appendLine("    applyEase(sc_$idx, 2, 0, ${fmt(inInfl)}, 0, 10);")
                    sb.appendLine("    var op_$idx = xf_$idx.property(\"ADBE Opacity\");")
                    sb.appendLine("    op_$idx.setValueAtTime(${fmt(block.startTime)}, 0);")
                    sb.appendLine("    op_$idx.setValueAtTime(${fmt(block.startTime + 0.20f)}, 100);")
                    sb.appendLine("    applyEase(op_$idx, 1, 0, 10, 0, 50);")
                    sb.appendLine("    applyEase(op_$idx, 2, 0, 75, 0, 10);")
                }

                EnterAnimation.MASK_REVEAL_UP,
                EnterAnimation.MASK_REVEAL_DOWN,
                EnterAnimation.MASK_REVEAL_LEFT,
                EnterAnimation.MASK_REVEAL_RIGHT -> {
                    val wipeAngle = when (block.enterAnimation) {
                        EnterAnimation.MASK_REVEAL_UP -> 0f
                        EnterAnimation.MASK_REVEAL_DOWN -> 180f
                        EnterAnimation.MASK_REVEAL_LEFT -> 270f
                        EnterAnimation.MASK_REVEAL_RIGHT -> 90f
                        else -> 0f
                    }
                    val slideDx = when (block.enterAnimation) {
                        EnterAnimation.MASK_REVEAL_LEFT -> 85f
                        EnterAnimation.MASK_REVEAL_RIGHT -> -85f
                        else -> 0f
                    }
                    val slideDy = when (block.enterAnimation) {
                        EnterAnimation.MASK_REVEAL_UP -> 75f
                        EnterAnimation.MASK_REVEAL_DOWN -> -75f
                        else -> 0f
                    }
                    if (block.positionKeyframes.size < 2) {
                        lastPosKeyTime = max(lastPosKeyTime, enterEnd)
                        sb.appendLine("    var pos_$idx = xf_$idx.property(\"ADBE Position\");")
                        sb.appendLine("    pos_$idx.setValueAtTime(${fmt(block.startTime)}, [${fmt(baseX + slideDx)}, ${fmt(baseY + slideDy)}]);")
                        sb.appendLine("    pos_$idx.setValueAtTime(${fmt(enterEnd)}, [${fmt(baseX)}, ${fmt(baseY)}]);")
                        sb.appendLine("    applyEase(pos_$idx, 1, 0, 10, 0, ${fmt(outInfl)});")
                        sb.appendLine("    applyEase(pos_$idx, 2, 0, ${fmt(inInfl)}, 0, 10);")
                    }
                    sb.appendLine("    var revealWipe_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Linear Wipe\");")
                    sb.appendLine("    revealWipe_$idx.name = \"Mask_Reveal_Wipe\";")
                    sb.appendLine("    revealWipe_$idx.property(\"ADBE Linear Wipe-0002\").setValue(${fmt(wipeAngle)});")
                    sb.appendLine("    revealWipe_$idx.property(\"ADBE Linear Wipe-0003\").setValue(0);")
                    sb.appendLine("    var rwComp_$idx = revealWipe_$idx.property(\"ADBE Linear Wipe-0001\");")
                    sb.appendLine("    rwComp_$idx.setValueAtTime(${fmt(block.startTime)}, 100);")
                    sb.appendLine("    rwComp_$idx.setValueAtTime(${fmt(enterEnd)}, 0);")
                    sb.appendLine("    applyEase(rwComp_$idx, 1, 0, 10, 0, ${fmt(outInfl)});")
                    sb.appendLine("    applyEase(rwComp_$idx, 2, 0, ${fmt(inInfl)}, 0, 10);")
                }
            }

            // Manual Transform Keyframe Tracks (Scale / Rotation / Opacity from P/S/R/T editor)
            if (block.scaleKeyframes.isNotEmpty()) {
                sb.appendLine("    var mSc_$idx = xf_$idx.property(\"ADBE Scale\");")
                block.scaleKeyframes.sortedBy { it.timeSec }.forEach { sk ->
                    sb.appendLine("    mSc_$idx.setValueAtTime(${fmt(sk.timeSec)}, [${fmt(sk.value)}, ${fmt(sk.value)}]);")
                    sb.appendLine("    applyEase(mSc_$idx, mSc_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                }
            }
            if (block.rotationKeyframes.isNotEmpty()) {
                val baseRotDeg = if (isOrigin) item.worldRotationDeg else item.localRotationDeg
                sb.appendLine("    var mRot_$idx = xf_$idx.property(\"ADBE Rotate Z\");")
                block.rotationKeyframes.sortedBy { it.timeSec }.forEach { rk ->
                    sb.appendLine("    mRot_$idx.setValueAtTime(${fmt(rk.timeSec)}, ${fmt(baseRotDeg + rk.value)});")
                    sb.appendLine("    applyEase(mRot_$idx, mRot_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                }
            }
            if (block.opacityKeyframes.isNotEmpty()) {
                sb.appendLine("    var mOp_$idx = xf_$idx.property(\"ADBE Opacity\");")
                block.opacityKeyframes.sortedBy { it.timeSec }.forEach { ok ->
                    sb.appendLine("    mOp_$idx.setValueAtTime(${fmt(ok.timeSec)}, ${fmt(ok.value.coerceIn(0f, 100f))});")
                    sb.appendLine("    applyEase(mOp_$idx, mOp_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                }
            }

            // Follow Delay valueAtTime expression on linked child layers
            if (!isOrigin && block.followDelaySec > 0.001f) {
                val d = fmt(block.followDelaySec)
                sb.appendLine("    // Manual Follow Delay ($d s) via AE valueAtTime expression")
                sb.appendLine("    try {")
                sb.appendLine("        xf_$idx.property(\"ADBE Position\").expression = \"var d = $d; var baseV = valueAtTime(time - d); if (hasParent) { var pLag = parent.transform.position.valueAtTime(time - d) - parent.transform.position.value; baseV + pLag; } else { baseV; }\";")
                sb.appendLine("        xf_$idx.property(\"ADBE Rotate Z\").expression = \"var d = $d; var baseR = valueAtTime(time - d); if (hasParent) { baseR + (parent.transform.rotation.valueAtTime(time - d) - parent.transform.rotation.value); } else { baseR; }\";")
                sb.appendLine("        xf_$idx.property(\"ADBE Scale\").expression = \"var d = $d; valueAtTime(time - d);\";")
                sb.appendLine("    } catch (exprErr) {}")
            }

            // Track Matte Shape Layer export (Alpha & Alpha Inverted, supporting Rect, Angled Bar, Ellipse)
            if (block.matteMode != MatteMode.NONE) {
                val linkedShape = if (block.matteMode == MatteMode.SHAPE_ALPHA || block.matteMode == MatteMode.SHAPE_ALPHA_INVERTED) {
                    project.shapeLayers.firstOrNull { it.id == block.trackMatteShapeId } ?: project.shapeLayers.firstOrNull()
                } else null

                val matteKfs = linkedShape?.keyframes ?: block.maskKeyframes
                val matteShapeType = linkedShape?.type ?: ShapeLayerType.RECTANGLE
                val isInvMatte = block.matteMode == MatteMode.MASK_BOX_INVERTED ||
                    block.matteMode == MatteMode.SHAPE_ALPHA_INVERTED
                val aeMatteEnum = if (isInvMatte) "TrackMatteType.ALPHA_INVERTED" else "TrackMatteType.ALPHA"
                val firstMask = matteKfs.firstOrNull()
                    ?: MaskKeyframe("mk_def", block.startTime, 0f, 0f, 380f, 170f, 0f)

                sb.appendLine("    // Track Matte Shape Layer for Block ${idx + 1} (${matteShapeType.label})")
                sb.appendLine("    try {")
                sb.appendLine("        var matte_$idx = comp.layers.addShape();")
                sb.appendLine("        matte_$idx.name = \"Matte_Block_${idx + 1}\";")
                sb.appendLine("        matte_$idx.moveBefore($varName);")
                sb.appendLine("        matte_$idx.parent = ${if (isOrigin) "camCtrl" else "createdLayers[$parentLayerIdx]"};")
                sb.appendLine("        var mGrp_$idx = matte_$idx.property(\"ADBE Root Vectors Group\").addProperty(\"ADBE Vector Group\");")
                sb.appendLine("        var mVec_$idx = mGrp_$idx.property(\"ADBE Vectors Group\");")
                sb.appendLine("        var mSizeProp_$idx = addVectorMatteGeometry(mVec_$idx, \"${matteShapeType.name}\", ${fmt(firstMask.width)}, ${fmt(firstMask.height)});")
                sb.appendLine("        var mFill_$idx = mVec_$idx.addProperty(\"ADBE Vector Graphic - Fill\");")
                sb.appendLine("        mFill_$idx.property(\"ADBE Vector Fill Color\").setValue([1, 1, 1]);")
                if (matteShapeType == ShapeLayerType.ANGLED_BAR) {
                    sb.appendLine("        try { mGrp_$idx.property(\"ADBE Vector Transform Group\").property(\"ADBE Vector Skew\").setValue(-14); } catch (skErr) {}")
                }
                sb.appendLine("        var mXf_$idx = matte_$idx.property(\"ADBE Transform Group\");")
                val sortedMk = matteKfs.sortedBy { it.timeSec }
                if (sortedMk.size >= 2) {
                    sortedMk.forEachIndexed { mkIdx, mk ->
                        val mkNum = mkIdx + 1
                        sb.appendLine("        mXf_$idx.property(\"ADBE Position\").setValueAtTime(${fmt(mk.timeSec)}, [${fmt(baseX + mk.x)}, ${fmt(baseY + mk.y)}]);")
                        sb.appendLine("        mXf_$idx.property(\"ADBE Rotate Z\").setValueAtTime(${fmt(mk.timeSec)}, ${fmt(mk.rotationDeg)});")
                        sb.appendLine("        mSizeProp_$idx.setValueAtTime(${fmt(mk.timeSec)}, [${fmt(mk.width)}, ${fmt(mk.height)}]);")
                        sb.appendLine("        applyEase(mXf_$idx.property(\"ADBE Position\"), $mkNum, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                        sb.appendLine("        applyEase(mXf_$idx.property(\"ADBE Rotate Z\"), $mkNum, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                        sb.appendLine("        applyEase(mSizeProp_$idx, $mkNum, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        mXf_$idx.property(\"ADBE Position\").setValue([${fmt(baseX + firstMask.x)}, ${fmt(baseY + firstMask.y)}]);")
                    sb.appendLine("        mXf_$idx.property(\"ADBE Rotate Z\").setValue(${fmt(firstMask.rotationDeg)});")
                }
                sb.appendLine("        matte_$idx.enabled = false;")
                sb.appendLine("        if (typeof $varName.setTrackMatte === \"function\") {")
                sb.appendLine("            $varName.setTrackMatte(matte_$idx, $aeMatteEnum);")
                sb.appendLine("        } else {")
                sb.appendLine("            $varName.trackMatteType = $aeMatteEnum;")
                sb.appendLine("        }")
                sb.appendLine("    } catch (matteErr) {}")
            }

            // Per-block English Tracking Animator (supports explicit trackingKeyframes or start/end tracking)
            if (!containsArabic(block.text) && (block.trackingKeyframes.isNotEmpty() || abs(block.trackingStart - block.trackingEnd) > 0.005f)) {
                sb.appendLine("    try {")
                sb.appendLine("        var animGrp_$idx = $varName.property(\"ADBE Text Properties\").property(\"ADBE Text Animators\").addProperty(\"ADBE Text Animator\");")
                sb.appendLine("        animGrp_$idx.name = \"Kinetic_Tracking\";")
                sb.appendLine("        var trkProp_$idx = animGrp_$idx.property(\"ADBE Text Animator Properties\").addProperty(\"ADBE Text Tracking Amount\");")
                if (block.trackingKeyframes.isNotEmpty()) {
                    block.trackingKeyframes.sortedBy { it.timeSec }.forEach { tk ->
                        val deltaVal = (tk.value - block.trackingEnd) * 1000f
                        sb.appendLine("        trkProp_$idx.setValueAtTime(${fmt(tk.timeSec)}, ${fmt(deltaVal)});")
                        sb.appendLine("        applyEase(trkProp_$idx, trkProp_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    val trackDelta = (block.trackingStart - block.trackingEnd) * 1000f
                    sb.appendLine("        trkProp_$idx.setValueAtTime(${fmt(block.startTime)}, ${fmt(trackDelta)});")
                    sb.appendLine("        trkProp_$idx.setValueAtTime(${fmt(enterEnd)}, 0);")
                    sb.appendLine("        applyEase(trkProp_$idx, 1, 0, 10, 0, ${fmt(outInfl)});")
                    sb.appendLine("        applyEase(trkProp_$idx, 2, 0, ${fmt(inInfl)}, 0, 10);")
                }
                sb.appendLine("    } catch (trkErr) {}")
            }

            // Break / Exit Effects (Linear Wipe & Shatter mapped at exact break timestamps)
            when (block.breakExitAnimation) {
                BreakExitAnimation.SLICE_HORIZONTAL,
                BreakExitAnimation.SLICE_DIAGONAL -> {
                    val sliceAngle = if (block.breakExitAnimation == BreakExitAnimation.SLICE_DIAGONAL) -18f else 0f
                    val sliceEnd = (block.endTime + 0.54f).coerceAtMost(duration)
                    sb.appendLine("    var sliceFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Linear Wipe\");")
                    sb.appendLine("    sliceFx_$idx.name = \"Slice_Split_Exit\";")
                    sb.appendLine("    sliceFx_$idx.property(\"ADBE Linear Wipe-0002\").setValue(${fmt(sliceAngle)});")
                    sb.appendLine("    sliceFx_$idx.property(\"ADBE Linear Wipe-0003\").setValue(0);")
                    sb.appendLine("    var slComp_$idx = sliceFx_$idx.property(\"ADBE Linear Wipe-0001\");")
                    sb.appendLine("    slComp_$idx.setValueAtTime(${fmt(block.endTime)}, 0);")
                    sb.appendLine("    slComp_$idx.setValueAtTime(${fmt(sliceEnd)}, 100);")
                    sb.appendLine("    applyEase(slComp_$idx, 1, 0, 10, 0, 82);")
                    sb.appendLine("    applyEase(slComp_$idx, 2, 0, 82, 0, 10);")
                }

                BreakExitAnimation.SHATTER_BREAK -> {
                    val preBreak = (block.endTime - (1f / fps)).coerceAtLeast(block.startTime)
                    val shatterEnd = (block.endTime + 0.65f).coerceAtMost(duration)
                    sb.appendLine("    try {")
                    sb.appendLine("        var shFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Shatter\");")
                    sb.appendLine("        shFx_$idx.name = \"Shatter_Break\";")
                    sb.appendLine("        shFx_$idx.property(\"ADBE Shatter-0001\").setValue(1);")
                    sb.appendLine("        var f1Rad_$idx = shFx_$idx.property(\"ADBE Shatter-0011\");")
                    sb.appendLine("        f1Rad_$idx.setValueAtTime(${fmt(preBreak)}, 0.0);")
                    sb.appendLine("        f1Rad_$idx.setValueAtTime(${fmt(block.endTime)}, 0.65);")
                    sb.appendLine("        f1Rad_$idx.setValueAtTime(${fmt(shatterEnd)}, 1.35);")
                    sb.appendLine("        applyEase(f1Rad_$idx, 1, 0, 10, 0, 10);")
                    sb.appendLine("        applyEase(f1Rad_$idx, 2, 0, 25, 0, 80);")
                    sb.appendLine("        applyEase(f1Rad_$idx, 3, 0, 75, 0, 10);")
                    sb.appendLine("        var f1Str_$idx = shFx_$idx.property(\"ADBE Shatter-0012\");")
                    sb.appendLine("        f1Str_$idx.setValueAtTime(${fmt(preBreak)}, 0.0);")
                    sb.appendLine("        f1Str_$idx.setValueAtTime(${fmt(block.endTime)}, 6.5);")
                    sb.appendLine("        applyEase(f1Str_$idx, 1, 0, 10, 0, 10);")
                    sb.appendLine("        applyEase(f1Str_$idx, 2, 0, 50, 0, 50);")
                    sb.appendLine("    } catch (shErr) {}")
                }

                BreakExitAnimation.MASK_WIPE_OUT -> {
                    val wipeEnd = (block.endTime + 0.42f).coerceAtMost(duration)
                    sb.appendLine("    var outWipe_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Linear Wipe\");")
                    sb.appendLine("    outWipe_$idx.name = \"Mask_Wipe_Exit\";")
                    sb.appendLine("    outWipe_$idx.property(\"ADBE Linear Wipe-0002\").setValue(180);")
                    sb.appendLine("    outWipe_$idx.property(\"ADBE Linear Wipe-0003\").setValue(0);")
                    sb.appendLine("    var owComp_$idx = outWipe_$idx.property(\"ADBE Linear Wipe-0001\");")
                    sb.appendLine("    owComp_$idx.setValueAtTime(${fmt(block.endTime)}, 0);")
                    sb.appendLine("    owComp_$idx.setValueAtTime(${fmt(wipeEnd)}, 100);")
                    sb.appendLine("    applyEase(owComp_$idx, 1, 0, 10, 0, 80);")
                    sb.appendLine("    applyEase(owComp_$idx, 2, 0, 80, 0, 10);")
                }

                BreakExitAnimation.PUSH_OUT -> {
                    val pushStart = max(block.endTime, lastPosKeyTime + 0.02f).coerceAtMost(duration - 0.1f)
                    val pushEnd = (pushStart + 0.42f).coerceAtMost(duration)
                    val pushSign = if (project.isRtl) 1f else -1f
                    sb.appendLine("    var pOut_$idx = xf_$idx.property(\"ADBE Position\");")
                    sb.appendLine("    pOut_$idx.setValueAtTime(${fmt(pushStart)}, [${fmt(baseX)}, ${fmt(baseY)}]);")
                    sb.appendLine("    pOut_$idx.setValueAtTime(${fmt(pushEnd)}, [${fmt(baseX + pushSign * 420f)}, ${fmt(baseY)}]);")
                    sb.appendLine("    applyEase(pOut_$idx, pOut_$idx.numKeys - 1, 0, 10, 0, 82);")
                    sb.appendLine("    applyEase(pOut_$idx, pOut_$idx.numKeys, 0, 20, 0, 10);")
                    sb.appendLine("    var opOut_$idx = xf_$idx.property(\"ADBE Opacity\");")
                    sb.appendLine("    opOut_$idx.setValueAtTime(${fmt(pushStart)}, 100);")
                    sb.appendLine("    opOut_$idx.setValueAtTime(${fmt(pushEnd)}, 0);")
                    sb.appendLine("    applyEase(opOut_$idx, opOut_$idx.numKeys - 1, 0, 10, 0, 75);")
                    sb.appendLine("    applyEase(opOut_$idx, opOut_$idx.numKeys, 0, 40, 0, 10);")
                }

                BreakExitAnimation.NONE -> Unit
            }

            // Destruction, Cracks & Breaking FX Suite native AE Effect mappings
            val dfx = block.destructionFx
            if (dfx.shatter.enabled) {
                val sh = dfx.shatter
                val kfs = sh.keyframes[com.example.studio.model.DestructionParam.SHATTER_PROGRESS].orEmpty().sortedBy { it.timeSec }
                sb.appendLine("    // Destruction FX: Voronoi Shatter (Seed=${sh.seed}, Shards=${sh.shardCount}, Impact=[${fmt(sh.impactX)}, ${fmt(sh.impactY)}])")
                sb.appendLine("    try {")
                sb.appendLine("        var vSh_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Shatter\");")
                sb.appendLine("        vSh_$idx.name = \"Voronoi_Shatter_FX\";")
                sb.appendLine("        vSh_$idx.property(\"ADBE Shatter-0001\").setValue(1);")
                val fRad = "vShRad_$idx"
                sb.appendLine("        var $fRad = vSh_$idx.property(\"ADBE Shatter-0011\");")
                if (kfs.isNotEmpty()) {
                    kfs.forEach { kf ->
                        sb.appendLine("        $fRad.setValueAtTime(${fmt(kf.timeSec)}, ${fmt((kf.value / 100f) * 1.4f)});")
                        sb.appendLine("        applyEase($fRad, $fRad.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        $fRad.setValue(${fmt((sh.shatterProgress / 100f) * 1.4f)});")
                }
                sb.appendLine("    } catch (vShErr) {}")
            }
            if (dfx.multiSlice.enabled) {
                val ms = dfx.multiSlice
                val gapKfs = ms.keyframes[com.example.studio.model.DestructionParam.SLICE_GAP].orEmpty().sortedBy { it.timeSec }
                sb.appendLine("    // Destruction FX: Multi-Slice (${ms.stripCount} strips @ ${fmt(ms.cutAngleDeg)} deg)")
                sb.appendLine("    try {")
                sb.appendLine("        var msFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Venetian Blinds\");")
                sb.appendLine("        msFx_$idx.name = \"Multi_Slice_Cut\";")
                sb.appendLine("        msFx_$idx.property(\"ADBE Venetian Blinds-0002\").setValue(${fmt(ms.cutAngleDeg)});")
                sb.appendLine("        msFx_$idx.property(\"ADBE Venetian Blinds-0003\").setValue(${fmt((240f / ms.stripCount.coerceIn(2, 24)).coerceIn(8f, 120f))});")
                val compProp = "msComp_$idx"
                sb.appendLine("        var $compProp = msFx_$idx.property(\"ADBE Venetian Blinds-0001\");")
                if (gapKfs.isNotEmpty()) {
                    gapKfs.forEach { kf ->
                        sb.appendLine("        $compProp.setValueAtTime(${fmt(kf.timeSec)}, ${fmt((kf.value / 180f * 100f).coerceIn(0f, 100f))});")
                    }
                } else {
                    sb.appendLine("        $compProp.setValue(${fmt((ms.splitGap / 180f * 100f).coerceIn(0f, 100f))});")
                }
                sb.appendLine("    } catch (msErr) {}")
            }
            if (dfx.dust.enabled) {
                val du = dfx.dust
                val pKfs = du.keyframes[com.example.studio.model.DestructionParam.DUST_PROGRESS].orEmpty().sortedBy { it.timeSec }
                sb.appendLine("    // Destruction FX: Dust / Ash Disintegration (Seed=${du.seed}, WipeAngle=${fmt(du.wipeAngleDeg)})")
                sb.appendLine("    try {")
                sb.appendLine("        var dWipe_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Linear Wipe\");")
                sb.appendLine("        dWipe_$idx.name = \"Dust_Disintegration_Wipe\";")
                sb.appendLine("        dWipe_$idx.property(\"ADBE Linear Wipe-0002\").setValue(${fmt(du.wipeAngleDeg)});")
                sb.appendLine("        dWipe_$idx.property(\"ADBE Linear Wipe-0003\").setValue(${fmt(du.edgeSoftness * 140f)});")
                val dComp = "dComp_$idx"
                sb.appendLine("        var $dComp = dWipe_$idx.property(\"ADBE Linear Wipe-0001\");")
                if (pKfs.isNotEmpty()) {
                    pKfs.forEach { kf ->
                        sb.appendLine("        $dComp.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value.coerceIn(0f, 100f))});")
                        sb.appendLine("        applyEase($dComp, $dComp.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        $dComp.setValue(${fmt(du.dissolveProgress.coerceIn(0f, 100f))});")
                }
                sb.appendLine("    } catch (duErr) {}")
            }
            if (dfx.glitch.enabled) {
                val gl = dfx.glitch
                sb.appendLine("    // Destruction FX: Pro Glitch RGB Split & Scanline Tear (Seed=${gl.seed}, FPS=${gl.glitchFps})")
                sb.appendLine("    try {")
                sb.appendLine("        var glFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Turbulent Displace\");")
                sb.appendLine("        glFx_$idx.name = \"Pro_Glitch_Tear\";")
                sb.appendLine("        glFx_$idx.property(\"ADBE Turbulent Displace-0002\").setValue(${fmt(gl.tearIntensity * 0.65f)});")
                sb.appendLine("    } catch (glErr) {}")
            }
            if (dfx.liquid.enabled) {
                val lq = dfx.liquid
                val ampKfs = lq.keyframes[com.example.studio.model.DestructionParam.LIQUID_AMPLITUDE].orEmpty().sortedBy { it.timeSec }
                sb.appendLine("    // Destruction FX: Liquid ${lq.mode.label} (Seed=${lq.seed})")
                sb.appendLine("    try {")
                sb.appendLine("        var lqFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Wave Warp\");")
                sb.appendLine("        lqFx_$idx.name = \"Liquid_${lq.mode.name}\";")
                val lqH = "lqH_$idx"
                sb.appendLine("        var $lqH = lqFx_$idx.property(\"ADBE Wave Warp-0002\");")
                if (ampKfs.isNotEmpty()) {
                    ampKfs.forEach { kf ->
                        sb.appendLine("        $lqH.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                    }
                } else {
                    sb.appendLine("        $lqH.setValue(${fmt(lq.amplitude)});")
                }
                sb.appendLine("    } catch (lqErr) {}")
            }

            // Pro Motion, 2.5D Perspective & Kinetic Physics Suite native AE mappings
            val pm = block.proMotion
            if (pm.perspective.enabled) {
                val p3d = pm.perspective
                val tiltXKfs = p3d.keyframes[com.example.studio.model.ProMotionParam.TILT_X].orEmpty().sortedBy { it.timeSec }
                val tiltYKfs = p3d.keyframes[com.example.studio.model.ProMotionParam.TILT_Y].orEmpty().sortedBy { it.timeSec }
                val has3DTilt = abs(p3d.tiltX) > 0.05f || abs(p3d.tiltY) > 0.05f || tiltXKfs.isNotEmpty() || tiltYKfs.isNotEmpty()
                if (has3DTilt) {
                    sb.appendLine("    // Pro Motion 2.5D Perspective: Native AE 3D Layer Tilt X / Tilt Y")
                    sb.appendLine("    try {")
                    sb.appendLine("        $varName.threeDLayer = true;")
                    sb.appendLine("        var rx_$idx = xf_$idx.property(\"ADBE Rotate X\");")
                    if (tiltXKfs.isNotEmpty()) {
                        tiltXKfs.forEach { kf ->
                            sb.appendLine("        rx_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                            sb.appendLine("        applyEase(rx_$idx, rx_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                        }
                    } else if (abs(p3d.tiltX) > 0.05f) {
                        sb.appendLine("        rx_$idx.setValue(${fmt(p3d.tiltX)});")
                    }
                    sb.appendLine("        var ry_$idx = xf_$idx.property(\"ADBE Rotate Y\");")
                    if (tiltYKfs.isNotEmpty()) {
                        tiltYKfs.forEach { kf ->
                            sb.appendLine("        ry_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                            sb.appendLine("        applyEase(ry_$idx, ry_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                        }
                    } else if (abs(p3d.tiltY) > 0.05f) {
                        sb.appendLine("        ry_$idx.setValue(${fmt(p3d.tiltY)});")
                    }
                    sb.appendLine("    } catch (p3dErr) {}")
                }

                val skewXKfs = p3d.keyframes[com.example.studio.model.ProMotionParam.SKEW_X].orEmpty().sortedBy { it.timeSec }
                val skewYKfs = p3d.keyframes[com.example.studio.model.ProMotionParam.SKEW_Y].orEmpty().sortedBy { it.timeSec }
                val hasSkew = abs(p3d.skewX) > 0.05f || abs(p3d.skewY) > 0.05f || skewXKfs.isNotEmpty() || skewYKfs.isNotEmpty()
                if (hasSkew) {
                    sb.appendLine("    // Pro Motion Skew via native AE Transform effect (ADBE Geometry2)")
                    sb.appendLine("    try {")
                    sb.appendLine("        var skFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Geometry2\");")
                    sb.appendLine("        skFx_$idx.name = \"Pro_Skew_Transform\";")
                    sb.appendLine("        var skAmt_$idx = skFx_$idx.property(\"ADBE Geometry2-0006\");")
                    if (skewXKfs.isNotEmpty()) {
                        skewXKfs.forEach { kf ->
                            sb.appendLine("        skAmt_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                            sb.appendLine("        applyEase(skAmt_$idx, skAmt_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                        }
                    } else {
                        sb.appendLine("        skAmt_$idx.setValue(${fmt(if (abs(p3d.skewX) > 0.05f) p3d.skewX else p3d.skewY)});")
                    }
                    val skewAxis = if (abs(p3d.skewY) > abs(p3d.skewX)) 90f else 0f
                    sb.appendLine("        skFx_$idx.property(\"ADBE Geometry2-0007\").setValue(${fmt(skewAxis)});")
                    sb.appendLine("    } catch (skFxErr) {}")
                }
            }

            if (pm.perspective.extrudeEnabled) {
                val p3d = pm.perspective
                sb.appendLine("    // Pro Motion 3D Extrusion / Long Shadow (Depth=${fmt(p3d.extrudeDepth)}px, Angle=${fmt(p3d.extrudeAngleDeg)}deg)")
                sb.appendLine("    try {")
                sb.appendLine("        var exFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Drop Shadow\");")
                sb.appendLine("        exFx_$idx.name = \"Extrude_LongShadow\";")
                sb.appendLine("        exFx_$idx.property(\"ADBE Drop Shadow-0001\").setValue(${colorIntToAeArray(p3d.extrudeColorHex)});")
                sb.appendLine("        exFx_$idx.property(\"ADBE Drop Shadow-0002\").setValue(255);")
                sb.appendLine("        exFx_$idx.property(\"ADBE Drop Shadow-0003\").setValue(${fmt(p3d.extrudeAngleDeg)});")
                sb.appendLine("        exFx_$idx.property(\"ADBE Drop Shadow-0004\").setValue(${fmt(p3d.extrudeDepth)});")
                sb.appendLine("        exFx_$idx.property(\"ADBE Drop Shadow-0005\").setValue(0);")
                sb.appendLine("    } catch (exErr) {}")
            }

            if (pm.rangeAnimator.enabled) {
                val ra = pm.rangeAnimator
                val rsKfs = ra.keyframes[com.example.studio.model.ProMotionParam.RANGE_START].orEmpty().sortedBy { it.timeSec }
                val reKfs = ra.keyframes[com.example.studio.model.ProMotionParam.RANGE_END].orEmpty().sortedBy { it.timeSec }
                val roKfs = ra.keyframes[com.example.studio.model.ProMotionParam.RANGE_OFFSET].orEmpty().sortedBy { it.timeSec }
                val aeBasedOn = when {
                    ra.unitMode == com.example.studio.model.RangeUnitMode.LINES -> 4
                    ra.unitMode == com.example.studio.model.RangeUnitMode.WORDS || containsArabic(block.text) -> 3
                    else -> 1
                }
                sb.appendLine("    // Pro Motion AE-Style Range Text Animator (Arabic-Safe BasedOn=$aeBasedOn)")
                sb.appendLine("    try {")
                sb.appendLine("        var raGrp_$idx = $varName.property(\"ADBE Text Properties\").property(\"ADBE Text Animators\").addProperty(\"ADBE Text Animator\");")
                sb.appendLine("        raGrp_$idx.name = \"Kinetic_Range_Animator\";")
                sb.appendLine("        var raSel_$idx = raGrp_$idx.property(\"ADBE Text Selectors\").addProperty(\"ADBE Text Selector\");")
                sb.appendLine("        try { raSel_$idx.property(\"ADBE Text Range Advanced\").property(\"ADBE Text Range Type2\").setValue($aeBasedOn); } catch (rtErr) {}")
                sb.appendLine("        var raStart_$idx = raSel_$idx.property(\"ADBE Text Percent Start\");")
                if (rsKfs.isNotEmpty()) {
                    rsKfs.forEach { kf ->
                        sb.appendLine("        raStart_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value.coerceIn(0f, 100f))});")
                        sb.appendLine("        applyEase(raStart_$idx, raStart_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        raStart_$idx.setValue(${fmt(ra.rangeStart.coerceIn(0f, 100f))});")
                }
                sb.appendLine("        var raEnd_$idx = raSel_$idx.property(\"ADBE Text Percent End\");")
                if (reKfs.isNotEmpty()) {
                    reKfs.forEach { kf ->
                        sb.appendLine("        raEnd_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value.coerceIn(0f, 100f))});")
                        sb.appendLine("        applyEase(raEnd_$idx, raEnd_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        raEnd_$idx.setValue(${fmt(ra.rangeEnd.coerceIn(0f, 100f))});")
                }
                sb.appendLine("        var raOff_$idx = raSel_$idx.property(\"ADBE Text Percent Offset\");")
                if (roKfs.isNotEmpty()) {
                    roKfs.forEach { kf ->
                        sb.appendLine("        raOff_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value.coerceIn(-100f, 100f))});")
                        sb.appendLine("        applyEase(raOff_$idx, raOff_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else if (abs(ra.rangeOffset) > 0.05f) {
                    sb.appendLine("        raOff_$idx.setValue(${fmt(ra.rangeOffset.coerceIn(-100f, 100f))});")
                }
                sb.appendLine("        var raProps_$idx = raGrp_$idx.property(\"ADBE Text Animator Properties\");")
                sb.appendLine("        raProps_$idx.addProperty(\"ADBE Text Position 3D\").setValue([${fmt(ra.offsetX)}, ${fmt(ra.offsetY)}, 0]);")
                sb.appendLine("        raProps_$idx.addProperty(\"ADBE Text Scale 3D\").setValue([${fmt(ra.scalePct)}, ${fmt(ra.scalePct)}, 100]);")
                if (abs(ra.rotationDeg) > 0.05f) {
                    sb.appendLine("        raProps_$idx.addProperty(\"ADBE Text Rotation\").setValue(${fmt(ra.rotationDeg)});")
                }
                sb.appendLine("        raProps_$idx.addProperty(\"ADBE Text Opacity\").setValue(${fmt(ra.opacityPct.coerceIn(0f, 100f))});")
                sb.appendLine("    } catch (raErr) {}")
            }

            if (pm.echo.enabled) {
                val ec = pm.echo
                val echoTimeSec = -(ec.frameDelay / fps.toFloat())
                sb.appendLine("    // Pro Motion Kinetic Echo / Ghost Trails via native AE Echo effect")
                sb.appendLine("    try {")
                sb.appendLine("        var ecFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Echo\");")
                sb.appendLine("        ecFx_$idx.name = \"Kinetic_Echo_Trail\";")
                sb.appendLine("        ecFx_$idx.property(\"ADBE Echo-0001\").setValue(${fmt(echoTimeSec)});")
                sb.appendLine("        ecFx_$idx.property(\"ADBE Echo-0002\").setValue(${ec.copies.toInt().coerceIn(0, 12)});")
                sb.appendLine("        ecFx_$idx.property(\"ADBE Echo-0004\").setValue(${fmt(ec.opacityDecay.coerceIn(0.12f, 0.96f))});")
                sb.appendLine("    } catch (ecErr) {}")
            }

            // Cinematic Lighting, Blend Modes, Layer Shake, Lens Blur & Trim Paths native AE mappings
            val cfx = block.cinematicFx
            if (cfx.blendMode != com.example.studio.model.LayerBlendMode.NORMAL) {
                sb.appendLine("    try { $varName.blendingMode = ${cfx.blendMode.aeEnum}; } catch (bmErr) {}")
            }
            if (cfx.lightSweep.enabled) {
                val ls = cfx.lightSweep
                val posKfs = ls.keyframes[com.example.studio.model.CinematicParam.SWEEP_POSITION].orEmpty().sortedBy { it.timeSec }
                sb.appendLine("    // Cinematic Light Sweep (CC Light Sweep)")
                sb.appendLine("    try {")
                sb.appendLine("        var lsFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"CC Light Sweep\");")
                sb.appendLine("        lsFx_$idx.name = \"Cinematic_Light_Sweep\";")
                sb.appendLine("        var lsCenter_$idx = lsFx_$idx.property(\"Center\");")
                if (posKfs.isNotEmpty()) {
                    posKfs.forEach { kf ->
                        val cx = (kf.value / 100f) * compW
                        sb.appendLine("        lsCenter_$idx.setValueAtTime(${fmt(kf.timeSec)}, [${fmt(cx)}, ${fmt(compH * 0.5f)}]);")
                        sb.appendLine("        applyEase(lsCenter_$idx, lsCenter_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        lsCenter_$idx.setValue([${fmt((ls.positionPct / 100f) * compW)}, ${fmt(compH * 0.5f)}]);")
                }
                sb.appendLine("        try { lsFx_$idx.property(\"Direction\").setValue(${fmt(ls.angleDeg)}); } catch (e1) {}")
                sb.appendLine("        try { lsFx_$idx.property(\"Width\").setValue(${fmt(ls.widthPct * 1.4f)}); } catch (e2) {}")
                sb.appendLine("        try { lsFx_$idx.property(\"Sweep Intensity\").setValue(${fmt(ls.intensityPct)}); } catch (e3) {}")
                sb.appendLine("        try { lsFx_$idx.property(\"Light Color\").setValue(${colorIntToAeArray(ls.colorHex)}); } catch (e4) {}")
                sb.appendLine("    } catch (lsErr) {}")
            }
            if (cfx.lensBlur.enabled) {
                val lb = cfx.lensBlur
                val gKfs = lb.keyframes[com.example.studio.model.CinematicParam.GAUSSIAN_BLUR].orEmpty().sortedBy { it.timeSec }
                if (lb.gaussianRadius > 0.2f || gKfs.isNotEmpty()) {
                    sb.appendLine("    // Optical Focus Pull Gaussian Blur")
                    sb.appendLine("    try {")
                    sb.appendLine("        var gbFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Gaussian Blur 2\");")
                    sb.appendLine("        gbFx_$idx.name = \"Optical_Focus_Blur\";")
                    sb.appendLine("        var gbAmt_$idx = gbFx_$idx.property(\"ADBE Gaussian Blur 2-0001\");")
                    if (gKfs.isNotEmpty()) {
                        gKfs.forEach { kf ->
                            sb.appendLine("        gbAmt_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value * 1.5f)});")
                            sb.appendLine("        applyEase(gbAmt_$idx, gbAmt_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                        }
                    } else {
                        sb.appendLine("        gbAmt_$idx.setValue(${fmt(lb.gaussianRadius * 1.5f)});")
                    }
                    sb.appendLine("    } catch (gbErr) {}")
                }
                val dKfs = lb.keyframes[com.example.studio.model.CinematicParam.DIR_BLUR_AMOUNT].orEmpty().sortedBy { it.timeSec }
                if (lb.directionalAmount > 0.5f || dKfs.isNotEmpty()) {
                    sb.appendLine("    // Directional / Radial Zoom Optical Blur")
                    sb.appendLine("    try {")
                    if (lb.directionalMode == com.example.studio.model.DirectionalBlurMode.LINEAR) {
                        sb.appendLine("        var dbFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"ADBE Motion Blur\");")
                        sb.appendLine("        dbFx_$idx.name = \"Directional_Blur\";")
                        sb.appendLine("        dbFx_$idx.property(\"ADBE Motion Blur-0001\").setValue(${fmt(lb.directionalAngleDeg)});")
                        sb.appendLine("        var dbLen_$idx = dbFx_$idx.property(\"ADBE Motion Blur-0002\");")
                        if (dKfs.isNotEmpty()) {
                            dKfs.forEach { kf ->
                                sb.appendLine("        dbLen_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                            }
                        } else {
                            sb.appendLine("        dbLen_$idx.setValue(${fmt(lb.directionalAmount)});")
                        }
                    } else {
                        sb.appendLine("        var zbFx_$idx = $varName.property(\"ADBE Effect Parade\").addProperty(\"CC Radial Fast Blur\");")
                        sb.appendLine("        zbFx_$idx.name = \"Radial_Zoom_Blur\";")
                        sb.appendLine("        var zbAmt_$idx = zbFx_$idx.property(\"Amount\");")
                        if (dKfs.isNotEmpty()) {
                            dKfs.forEach { kf ->
                                sb.appendLine("        zbAmt_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value.coerceIn(0f, 100f))});")
                            }
                        } else {
                            sb.appendLine("        zbAmt_$idx.setValue(${fmt(lb.directionalAmount.coerceIn(0f, 100f))});")
                        }
                    }
                    sb.appendLine("    } catch (dbErr) {}")
                }
            }
            if (cfx.shake.enabled) {
                val sh = cfx.shake
                val ampAvg = (sh.amplitudeX + sh.amplitudeY) * 0.5f
                sb.appendLine("    // Deterministic Layer Shake (Seed=${sh.seed}, Freq=${fmt(sh.frequencyHz)}Hz)")
                sb.appendLine("    try {")
                sb.appendLine("        xf_$idx.property(\"ADBE Position\").expression = \"seedRandom(${sh.seed}, true); wiggle(${fmt(sh.frequencyHz)}, ${fmt(ampAvg)});\";")
                if (sh.rotationDeg > 0.05f) {
                    sb.appendLine("        xf_$idx.property(\"ADBE Rotate Z\").expression = \"seedRandom(${sh.seed + 17}, true); wiggle(${fmt(sh.frequencyHz)}, ${fmt(sh.rotationDeg)});\";")
                }
                sb.appendLine("    } catch (shExprErr) {}")
            }
            if (cfx.trimPath.enabled) {
                val tp = cfx.trimPath
                val tsKfs = tp.keyframes[com.example.studio.model.CinematicParam.TRIM_START].orEmpty().sortedBy { it.timeSec }
                val teKfs = tp.keyframes[com.example.studio.model.CinematicParam.TRIM_END].orEmpty().sortedBy { it.timeSec }
                val toKfs = tp.keyframes[com.example.studio.model.CinematicParam.TRIM_OFFSET].orEmpty().sortedBy { it.timeSec }
                sb.appendLine("    // Vector Trim Path Accent Layer (${tp.shape.label})")
                sb.appendLine("    try {")
                sb.appendLine("        var trimL_$idx = comp.layers.addShape();")
                sb.appendLine("        trimL_$idx.name = \"TrimPath_Block_${idx + 1}_${tp.shape.name}\";")
                sb.appendLine("        trimL_$idx.parent = $varName;")
                sb.appendLine("        trimL_$idx.inPoint = ${fmt(block.startTime)};")
                sb.appendLine("        trimL_$idx.outPoint = ${fmt(outPt)};")
                sb.appendLine("        var tGrp_$idx = trimL_$idx.property(\"ADBE Root Vectors Group\").addProperty(\"ADBE Vector Group\");")
                sb.appendLine("        var tVec_$idx = tGrp_$idx.property(\"ADBE Vectors Group\");")
                val boxW = item.raster.textWidth + tp.paddingPx * 2f
                val boxH = item.raster.textHeight + tp.paddingPx * 1.44f
                val geomType = if (tp.shape == com.example.studio.model.TrimPathShape.CIRCLE_HALO) "ELLIPSE" else "RECTANGLE"
                sb.appendLine("        addVectorMatteGeometry(tVec_$idx, \"$geomType\", ${fmt(boxW)}, ${fmt(boxH)});")
                sb.appendLine("        var tStroke_$idx = tVec_$idx.addProperty(\"ADBE Vector Graphic - Stroke\");")
                sb.appendLine("        tStroke_$idx.property(\"ADBE Vector Stroke Color\").setValue(${colorIntToAeArray(tp.colorHex)});")
                sb.appendLine("        tStroke_$idx.property(\"ADBE Vector Stroke Width\").setValue(${fmt(tp.strokeWidth)});")
                sb.appendLine("        var tTrim_$idx = tVec_$idx.addProperty(\"ADBE Vector Filter - Trim\");")
                sb.appendLine("        var tStartP_$idx = tTrim_$idx.property(\"ADBE Vector Trim Start\");")
                if (tsKfs.isNotEmpty()) {
                    tsKfs.forEach { kf ->
                        sb.appendLine("        tStartP_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                        sb.appendLine("        applyEase(tStartP_$idx, tStartP_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        tStartP_$idx.setValue(${fmt(tp.trimStartPct)});")
                }
                sb.appendLine("        var tEndP_$idx = tTrim_$idx.property(\"ADBE Vector Trim End\");")
                if (teKfs.isNotEmpty()) {
                    teKfs.forEach { kf ->
                        sb.appendLine("        tEndP_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                        sb.appendLine("        applyEase(tEndP_$idx, tEndP_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        tEndP_$idx.setValue(${fmt(tp.trimEndPct)});")
                }
                sb.appendLine("        var tOffP_$idx = tTrim_$idx.property(\"ADBE Vector Trim Offset\");")
                if (toKfs.isNotEmpty()) {
                    toKfs.forEach { kf ->
                        sb.appendLine("        tOffP_$idx.setValueAtTime(${fmt(kf.timeSec)}, ${fmt(kf.value)});")
                        sb.appendLine("        applyEase(tOffP_$idx, tOffP_$idx.numKeys, 0, ${fmt(inInfl)}, 0, ${fmt(outInfl)});")
                    }
                } else {
                    sb.appendLine("        tOffP_$idx.setValue(${fmt(tp.trimOffsetDeg)});")
                }
                sb.appendLine("        trimL_$idx.property(\"ADBE Transform Group\").property(\"ADBE Position\").setValue([0, 0]);")
                sb.appendLine("    } catch (trimErr) {}")
            }

            sb.appendLine("    createdLayers.push($varName);")
            sb.appendLine()
        }

        if (project.markers.isNotEmpty()) {
            sb.appendLine("    // 5. Add Composition Beat / Voiceover Markers")
            sb.appendLine("    try {")
            project.markers.sortedBy { it.timeSec }.forEach { mk ->
                sb.appendLine("        comp.markerProperty.setValueAtTime(${fmt(mk.timeSec)}, new MarkerValue(\"${escapeJs(mk.label)}\"));")
            }
            sb.appendLine("    } catch (mkErr) {}")
            sb.appendLine()
        }

        sb.appendLine("    comp.openInViewer();")
        sb.appendLine("    app.endUndoGroup();")
        sb.appendLine("    alert(\"MotionFrame imported \" + createdLayers.length + \" linked layers + \" + ${project.markers.size} + \" beat markers into '\" + comp.name + \"'.\");")
        sb.appendLine("})();")
        return sb.toString()
    }

    private fun buildCameraKeyframeTimes(project: KineticProject): List<Float> {
        val duration = project.totalDuration
        val transitionSec = (0.20f + project.camera.smoothness * 0.52f).coerceIn(0.18f, 0.72f)
        val raw = mutableListOf(0f)
        for (block in project.blocks) {
            raw.add(block.startTime.coerceIn(0f, duration))
            raw.add((block.startTime + transitionSec).coerceIn(0f, duration))
        }
        for (ck in project.camera.keyframes) {
            raw.add(ck.timeSec.coerceIn(0f, duration))
        }
        raw.add(duration)
        raw.sort()
        val deduped = mutableListOf<Float>()
        for (t in raw) {
            if (deduped.isEmpty() || abs(t - deduped.last()) > 0.03f) {
                deduped.add(t)
            }
        }
        return deduped
    }

    private fun bezierToAeInfluences(spec: com.example.studio.model.CubicBezierSpec): Pair<Float, Float> {
        val outInfl = (spec.x1 * 100f).coerceIn(10f, 95f)
        val inInfl = ((1f - spec.x2) * 100f).coerceIn(10f, 95f)
        return outInfl to inInfl
    }

    private fun colorIntToAeArray(colorInt: Int): String {
        val r = Color.red(colorInt) / 255f
        val g = Color.green(colorInt) / 255f
        val b = Color.blue(colorInt) / 255f
        return "[${fmt(r)}, ${fmt(g)}, ${fmt(b)}]"
    }

    private fun escapeJs(text: String): String {
        return text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
    }

    private fun fmt(v: Float): String = String.format(Locale.US, "%.3f", v)

    private fun saveJsxToDownloads(file: File): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MotionFrame")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }
}
