package com.anydl.app.service

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.anydl.app.core.model.MediaType
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

object MediaStoreSaver {

    data class SaveResult(
        val uri: Uri,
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
            MediaType.IMAGE, MediaType.CAROUSEL -> when (filename.substringAfterLast('.').lowercase()) {
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "avif" -> "image/avif"
                else -> "image/jpeg"
            }
            MediaType.AUDIO -> if (filename.endsWith(".mp3", true)) "audio/mpeg" else "audio/mp4"
        }

        val collectionUri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collectionUri, contentValues)
            ?: throw IOException("Could not create a download entry.")

        try {
            resolver.openOutputStream(uri)?.use { outputStream ->
                copyStreamWithProgress(inputStream, outputStream, onProgress)
            } ?: throw IllegalStateException("Could not open output stream for $uri")

            contentValues.clear()
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
            if (resolver.update(uri, contentValues, null, null) != 1) {
                throw IOException("Could not make the download available.")
            }
        } catch (failure: Exception) {
            runCatching { resolver.delete(uri, null, null) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
        return SaveResult(uri, "Phone Storage/$relativePath/$filename")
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
        if (totalWritten == 0L) throw IOException("The download contained no media.")
        output.flush()
    }
}
