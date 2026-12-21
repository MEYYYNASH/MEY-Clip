package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class BundledSfxAsset(
    val id: String,
    val title: String,
    val category: String,
    val assetName: String,
    val durationLabel: String
)

object MediaStorageHelper {
    val bundledSfxList = listOf(
        BundledSfxAsset("ambience_night", "Khmer Night Ambience", "Ambience", "khmer_night_ambience.wav", "4.0s Loop"),
        BundledSfxAsset("riser_ghost", "Spectral Whisper Riser", "Horror", "ghost_whisper_riser.wav", "3.0s"),
        BundledSfxAsset("impact_thunder", "Thunder Sub Impact", "Impact", "thunder_boom_impact.wav", "2.8s"),
        BundledSfxAsset("sting_gong", "Ancient Temple Gong", "Mystery", "mystery_gong_sting.wav", "3.2s")
    )

    suspend fun ensureBundledResources(context: Context): Pair<File, File> = withContext(Dispatchers.IO) {
        val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
        val notoFile = File(fontsDir, "NotoSansKhmer-Bold.ttf")
        val koulenFile = File(fontsDir, "Koulen.ttf")

        if (!notoFile.exists() || notoFile.length() == 0L) {
            context.resources.openRawResource(R.font.noto_sans_khmer).use { input ->
                FileOutputStream(notoFile).use { output -> input.copyTo(output) }
            }
        }
        if (!koulenFile.exists() || koulenFile.length() == 0L) {
            context.resources.openRawResource(R.font.koulen).use { input ->
                FileOutputStream(koulenFile).use { output -> input.copyTo(output) }
            }
        }

        val sfxDir = File(context.filesDir, "sfx").apply { mkdirs() }
        bundledSfxList.forEach { sfx ->
            val target = File(sfxDir, sfx.assetName)
            if (!target.exists() || target.length() == 0L) {
                context.assets.open("sfx/${sfx.assetName}").use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
            }
        }
        koulenFile to notoFile
    }

    fun getSfxFile(context: Context, assetName: String): File {
        val sfxDir = File(context.filesDir, "sfx").apply { mkdirs() }
        val target = File(sfxDir, assetName)
        if (!target.exists() || target.length() == 0L) {
            context.assets.open("sfx/$assetName").use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
        return target
    }

    suspend fun copyUriToWorkFile(context: Context, uri: Uri, prefix: String, defaultExt: String): File =
        withContext(Dispatchers.IO) {
            val workDir = File(context.cacheDir, "work").apply { mkdirs() }
            val name = queryDisplayName(context, uri) ?: "${prefix}_${System.currentTimeMillis()}.$defaultExt"
            val ext = name.substringAfterLast('.', defaultExt)
            val outFile = File(workDir, "${prefix}_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected file URI")
            outFile
        }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    enum class ExportKind(val mimeType: String, val subDir: String) {
        VIDEO("video/mp4", "Movies/MEY_Studio"),
        AUDIO_WAV("audio/wav", "Music/MEY_Studio"),
        AUDIO_MP3("audio/mpeg", "Music/MEY_Studio"),
        IMAGE_PNG("image/png", "Pictures/MEY_Studio"),
        IMAGE_JPG("image/jpeg", "Pictures/MEY-CLIP"),
        SUBTITLE_SRT("application/x-subrip", "Download/MEY_Studio")
    }

    suspend fun exportToDestination(
        context: Context,
        sourceFile: File,
        displayName: String,
        kind: ExportKind,
        safTreeUriString: String?
    ): String = withContext(Dispatchers.IO) {
        // 1. Try user-selected SAF tree directory if configured
        if (!safTreeUriString.isNullOrBlank()) {
            val treeUri = Uri.parse(safTreeUriString)
            val exportedSaf = runCatching {
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    kind.mimeType,
                    displayName
                ) ?: error("SAF createDocument returned null")
                context.contentResolver.openOutputStream(createdUri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Unable to open SAF output stream")
                "SAF Folder/$displayName"
            }.getOrNull()
            if (exportedSaf != null) return@withContext exportedSaf
        }

        // 2. Save via MediaStore (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = when (kind) {
                ExportKind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                ExportKind.AUDIO_WAV, ExportKind.AUDIO_MP3 -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                ExportKind.IMAGE_PNG, ExportKind.IMAGE_JPG -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                ExportKind.SUBTITLE_SRT -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relPath = when (kind) {
                ExportKind.VIDEO -> "${Environment.DIRECTORY_MOVIES}/MEY_Studio"
                ExportKind.AUDIO_WAV, ExportKind.AUDIO_MP3 -> "${Environment.DIRECTORY_MUSIC}/MEY_Studio"
                ExportKind.IMAGE_PNG, ExportKind.IMAGE_JPG -> "${Environment.DIRECTORY_PICTURES}/MEY_Studio"
                ExportKind.SUBTITLE_SRT -> "${Environment.DIRECTORY_DOWNLOADS}/MEY_Studio"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, kind.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(collection, values)
            if (itemUri != null) {
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                return@withContext "$relPath/$displayName"
            }
        }

        // 3. Fallback to app-private exports directory (always writable on API 26+)
        val exportDir = File(context.filesDir, "MEY_Studio_Exports").apply { mkdirs() }
        val dest = File(exportDir, displayName)
        sourceFile.copyTo(dest, overwrite = true)
        dest.absolutePath
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
