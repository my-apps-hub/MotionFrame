package com.example.studio.engine

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import com.example.studio.model.CustomFontEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Manages user-uploaded custom Arabic & English fonts (.ttf, .otf, .woff2).
 * Copies imported font binaries to app-private filesDir/custom_fonts so they survive
 * app restarts, loads native Android Typefaces for HarfBuzz Canvas rendering, and exposes
 * Compose FontFamily instances for live UI chips and After Effects family names.
 */
class CustomFontManager(private val context: Context) {

    private val fontsDir: File
        get() = File(context.filesDir, "custom_fonts").apply { mkdirs() }

    private val typefaceMap = mutableMapOf<String, Typeface>()
    private val composeFamilyMap = mutableMapOf<String, FontFamily>()

    fun restoreSavedFonts(): List<CustomFontEntry> {
        val dir = fontsDir
        val files = dir.listFiles()?.filter { it.isFile && isSupportedFontExt(it.name) }.orEmpty()
        val entries = mutableListOf<CustomFontEntry>()
        for (file in files.sortedBy { it.name }) {
            val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull() ?: continue
            val familyName = deriveDisplayFamilyName(file.name)
            val aeName = deriveAeFontName(file.name)
            registerInMemory(familyName, loaded)
            entries.add(
                CustomFontEntry(
                    id = "font_${file.name.hashCode().toUInt()}",
                    familyName = familyName,
                    aePostScriptName = aeName,
                    fileName = file.name,
                    localPath = file.absolutePath
                )
            )
        }
        return entries
    }

    suspend fun importFontFromUri(uri: Uri): Result<CustomFontEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = resolveDisplayName(uri) ?: "CustomFont_${System.currentTimeMillis()}.ttf"
            val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
            if (ext !in setOf("ttf", "otf", "woff2")) {
                throw IllegalArgumentException("Unsupported font format '.$ext'. Please select a .ttf, .otf, or .woff2 file.")
            }

            val safeFileName = rawName.replace(Regex("[^A-Za-z0-9._\\-\\u0600-\\u06FF]"), "_")
            val destFile = File(fontsDir, safeFileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not open selected font file.")

            if (destFile.length() < 64L) {
                destFile.delete()
                throw IllegalArgumentException("Font file appears empty or corrupted.")
            }

            val typeface = try {
                Typeface.createFromFile(destFile)
            } catch (e: Exception) {
                destFile.delete()
                if (ext == "woff2") {
                    throw IllegalArgumentException("This Android version could not decode .woff2 directly. Please convert to .ttf or .otf.")
                } else {
                    throw IllegalArgumentException("Invalid or unreadable font file: ${e.message}")
                }
            }

            val familyName = deriveDisplayFamilyName(rawName)
            val aeName = deriveAeFontName(rawName)
            registerInMemory(familyName, typeface)

            CustomFontEntry(
                id = "font_${UUID.randomUUID().toString().take(8)}",
                familyName = familyName,
                aePostScriptName = aeName,
                fileName = safeFileName,
                localPath = destFile.absolutePath
            )
        }
    }

    fun getTypeface(familyName: String?): Typeface? {
        if (familyName.isNullOrBlank()) return null
        typefaceMap[familyName]?.let { return it }
        // Lazy reload from disk if font was referenced in a loaded .kine.json
        val match = fontsDir.listFiles()?.firstOrNull {
            deriveDisplayFamilyName(it.name).equals(familyName, ignoreCase = true) ||
                deriveAeFontName(it.name).equals(familyName, ignoreCase = true)
        }
        if (match != null) {
            val tf = runCatching { Typeface.createFromFile(match) }.getOrNull()
            if (tf != null) {
                registerInMemory(familyName, tf)
                return tf
            }
        }
        return null
    }

    fun getComposeFontFamily(familyName: String?): FontFamily? {
        if (familyName.isNullOrBlank()) return null
        composeFamilyMap[familyName]?.let { return it }
        val tf = getTypeface(familyName) ?: return null
        val fam = FontFamily(tf)
        composeFamilyMap[familyName] = fam
        return fam
    }

    fun removeFont(entry: CustomFontEntry) {
        typefaceMap.remove(entry.familyName)
        composeFamilyMap.remove(entry.familyName)
        runCatching { File(entry.localPath).delete() }
    }

    private fun registerInMemory(familyName: String, typeface: Typeface) {
        typefaceMap[familyName] = typeface
        composeFamilyMap[familyName] = FontFamily(typeface)
    }

    private fun isSupportedFontExt(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in setOf("ttf", "otf", "woff2")
    }

    private fun deriveDisplayFamilyName(fileName: String): String {
        val base = fileName.substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        return base.ifBlank { "Custom Font" }
    }

    private fun deriveAeFontName(fileName: String): String {
        val base = fileName.substringBeforeLast('.')
            .replace(Regex("\\s+"), "-")
            .trim()
        return base.ifBlank { "CustomFont" }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
