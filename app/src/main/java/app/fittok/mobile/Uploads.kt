package app.fittok.mobile

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

internal const val MAX_UPLOAD_BYTES = 10L * 1024 * 1024

private class UploadTooLarge(limit: Long) :
    IOException("Choose a smaller file. Maximum size is ${limit / (1024 * 1024)} MB.")

internal fun checkUploadSize(bytes: Long, limit: Long = MAX_UPLOAD_BYTES) {
    if (bytes > limit) throw UploadTooLarge(limit)
    if (bytes <= 0) throw IOException("Empty file")
}

internal fun uploadProblem(error: Throwable, fallback: String = "Upload failed. Please try again.") = when {
    error is UploadTooLarge -> error.message ?: fallback
    error is HttpException && error.code() == 413 -> "File too large. Choose a smaller file."
    else -> fallback
}

// Providers often omit the length. Check the actual stream without caching unbounded data.
internal fun copyBounded(input: InputStream, output: OutputStream, limit: Long) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var size = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        size += count
        checkUploadSize(size, limit)
        output.write(buffer, 0, count)
    }
    checkUploadSize(size, limit)
}

internal suspend fun <T> withUploadFiles(
    context: Context, uris: List<Uri>, field: String,
    send: suspend (List<MultipartBody.Part>) -> T
): T = withContext(Dispatchers.IO) {
    val limit = when (field) {
        "avatar" -> 5L * 1024 * 1024
        "cover" -> 8L * 1024 * 1024
        else -> MAX_UPLOAD_BYTES
    }
    val files = mutableListOf<File>()
    try {
        val parts = uris.map { uri ->
            val mime = context.contentResolver.getType(uri) ?: if (field == "audio") "audio/mp4" else "image/jpeg"
            val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?: if (field == "audio") "m4a" else "jpg"
            val file = File.createTempFile("fittok-upload-", ".$extension", context.cacheDir)
            files.add(file)
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                file.outputStream().use { output -> copyBounded(input, output, limit) }
            }
            MultipartBody.Part.createFormData(field, file.name, file.asRequestBody(mime.toMediaType()))
        }
        send(parts)
    } finally { files.forEach { it.delete() } }
}
