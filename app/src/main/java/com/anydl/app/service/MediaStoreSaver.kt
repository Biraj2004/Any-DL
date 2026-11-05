package com.anydl.app.service

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.anydl.app.core.model.MediaType
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object MediaStoreSaver {

    data class SaveResult(
        val uri: Uri,
        val filePath: String,
        val displayPath: String
    )

    fun getDownloadFolderRelativePath(mediaType: MediaType): String {
        return when (mediaType) {
            MediaType.VIDEO -> "${Environment.DIRECTORY_DOWNLOADS}/Any DL Downloads/Any DL Videos"
            MediaType.IMAGE, MediaType.CAROUSEL -> "${Environment.DIRECTORY_DOWNLOADS}/Any DL Downloads/Any DL Images"
            MediaType.AUDIO -> "${Environment.DIRECTORY_DOWNLOADS}/Any DL Downloads/Any DL Audio"
        }
    }

    fun saveMediaStream(
        context: Context,
        inputStream: InputStream,
        filename: String,
        mediaType: MediaType,
        onProgress: (bytesWritten: Long) -> Unit
    ): SaveResult {
        val resolver = context.contentResolver
        val relativePath = getDownloadFolderRelativePath(mediaType)
        val mimeType = when (mediaType) {
            MediaType.VIDEO -> "video/mp4"
            MediaType.IMAGE, MediaType.CAROUSEL -> if (filename.endsWith(".png", true)) "image/png" else "image/jpeg"
            MediaType.AUDIO -> if (filename.endsWith(".mp3", true)) "audio/mpeg" else "audio/mp4"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collectionUri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = resolver.insert(collectionUri, contentValues)
                ?: throw IllegalStateException("Could not create MediaStore entry for $filename in $relativePath")

            resolver.openOutputStream(uri)?.use { outputStream ->
                copyStreamWithProgress(inputStream, outputStream, onProgress)
            } ?: throw IllegalStateException("Could not open output stream for $uri")

            contentValues.clear()
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)

            val displayPath = "Phone Storage/$relativePath/$filename"
            return SaveResult(uri = uri, filePath = "$relativePath/$filename", displayPath = displayPath)
        } else {
            // Legacy Storage for Android 8 - 9 (API 26-28)
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val subFolder = when (mediaType) {
                MediaType.VIDEO -> File(downloadsDir, "Any DL Downloads/Any DL Videos")
                MediaType.IMAGE, MediaType.CAROUSEL -> File(downloadsDir, "Any DL Downloads/Any DL Images")
                MediaType.AUDIO -> File(downloadsDir, "Any DL Downloads/Any DL Audio")
            }

            if (!subFolder.exists()) {
                subFolder.mkdirs()
            }

            val targetFile = File(subFolder, filename)
            targetFile.outputStream().use { outputStream ->
                copyStreamWithProgress(inputStream, outputStream, onProgress)
            }

            // Trigger MediaScanner
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf(mimeType), null)

            val uri = try {
                androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetFile
                )
            } catch (_: Exception) {
                Uri.fromFile(targetFile)
            }
            val displayPath = "Phone Storage/Download/Any DL Downloads/${subFolder.name}/$filename"
            return SaveResult(uri = uri, filePath = targetFile.absolutePath, displayPath = displayPath)
        }
    }

    private fun copyStreamWithProgress(
        input: InputStream,
        output: OutputStream,
        onProgress: (bytesWritten: Long) -> Unit
    ) {
        val buffer = ByteArray(32 * 1024)
        var bytesRead: Int
        var totalWritten = 0L

        while (input.read(buffer).also { bytesRead = it } != -1) {
            output.write(buffer, 0, bytesRead)
            totalWritten += bytesRead
            onProgress(totalWritten)
        }
        output.flush()
    }
}
