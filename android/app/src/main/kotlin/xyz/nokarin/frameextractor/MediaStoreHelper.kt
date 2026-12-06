package xyz.nokarin.frameextractor

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream

object MediaStoreHelper {
    fun copyFramesToUri(
        context: Context,
        sourceDir: String,
        targetDirUri: Uri,
        subfolderName: String? = null,
    ): Int {
        return try {
            val srcDir = File(sourceDir)
            val files = srcDir.listFiles { f ->
                f.isFile && f.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp", "bmp")
            }?.sortedBy { it.name } ?: return 0

            var targetDoc = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, targetDirUri)
                ?: return -1

            if (subfolderName != null) {
                targetDoc = targetDoc.findFile(subfolderName)
                    ?: targetDoc.createDirectory(subfolderName)
                    ?: return -1
            }

            var copied = 0
            for (file in files) {
                val mimeType = when (file.extension.lowercase()) {
                    "jpg", "jpeg" -> "image/jpeg"
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    "bmp" -> "image/bmp"
                    else -> "image/jpeg"
                }

                val newDoc = targetDoc.createFile(mimeType, file.nameWithoutExtension)
                    ?: continue

                context.contentResolver.openOutputStream(newDoc.uri)?.use { out ->
                    FileInputStream(file).use { inp -> inp.copyTo(out) }
                    copied++
                }
            }
            copied
        } catch (e: Exception) {
            e.printStackTrace()
            -1
        }
    }

    fun saveFramesToPictures(
        context: Context,
        sourceDir: String,
        subfolderName: String = "ExtractedFrames",
    ): Int {
        return try {
            val srcDir = File(sourceDir)
            val files = srcDir.listFiles { f ->
                f.isFile && f.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp", "bmp")
            }?.sortedBy { it.name } ?: return 0

            val cleanSubfolder = subfolderName.trim().trim('/').ifEmpty { "ExtractedFrames" }
            val relativePath = "${Environment.DIRECTORY_PICTURES}/$cleanSubfolder"

            var saved = 0
            for (file in files) {
                val mimeType = when (file.extension.lowercase()) {
                    "jpg", "jpeg" -> "image/jpeg"
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    "bmp" -> "image/bmp"
                    else -> "image/jpeg"
                }

                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val uri = context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: continue

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { inp -> inp.copyTo(out) }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                }

                saved++
            }
            saved
        } catch (e: Exception) {
            e.printStackTrace()
            -1
        }
    }
}
