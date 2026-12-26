package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SaveVideoResult(
    val uri: Uri,
    val displayName: String,
    val locationLabel: String
)

object ExportShareHelper {

    fun copyText(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, context.getString(R.string.script_copied), Toast.LENGTH_SHORT).show()
    }

    fun shareTextFile(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String,
        chooserTitle: String
    ) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, content)
                clipData = ClipData.newUri(context.contentResolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }.onFailure { error ->
            Toast.makeText(
                context,
                context.getString(R.string.file_save_failed, error.localizedMessage ?: "Error"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun saveVideoToGallery(
        context: Context,
        sourceFile: File,
        formatSlug: String
    ): SaveVideoResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null
        }
        check(sourceFile.exists() && sourceFile.length() > 0L) {
            "Exported video file is empty or missing."
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "TrendFactory_${formatSlug}_$stamp.mp4"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/TrendFactory"
            )
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val itemUri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Could not create video entry in Gallery.")
        return try {
            val copiedBytes = resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not open Gallery output stream.")
            check(copiedBytes > 0L) { "No bytes written to Gallery." }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            SaveVideoResult(
                uri = itemUri,
                displayName = displayName,
                locationLabel = "Movies/TrendFactory/$displayName"
            )
        } catch (e: Exception) {
            resolver.delete(itemUri, null, null)
            throw e
        }
    }

    fun openVideoFile(context: Context, galleryUri: Uri?, fallbackFile: File) {
        val targetUri = runCatching {
            if (galleryUri != null && galleryUri.scheme == "content") {
                galleryUri
            } else {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    fallbackFile
                )
            }
        }.getOrElse {
            Toast.makeText(context, context.getString(R.string.no_video_player_error), Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, "video/mp4")
            clipData = ClipData.newUri(context.contentResolver, fallbackFile.name, targetUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, context.getString(R.string.no_video_player_error), Toast.LENGTH_SHORT).show()
        }
    }

    fun shareVideoFile(context: Context, file: File, chooserTitle: String, galleryUri: Uri? = null) {
        runCatching {
            val uri = galleryUri ?: FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }.onFailure { error ->
            Toast.makeText(
                context,
                context.getString(R.string.file_save_failed, error.localizedMessage ?: "Error"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun openExternalSearch(context: Context, baseUrl: String, query: String, fallbackQuery: String) {
        val encoded = URLEncoder.encode(query.trim().ifBlank { fallbackQuery }, "UTF-8")
        val uri = Uri.parse(baseUrl + encoded)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, context.getString(R.string.no_browser_error), Toast.LENGTH_SHORT).show()
        }
    }
}
