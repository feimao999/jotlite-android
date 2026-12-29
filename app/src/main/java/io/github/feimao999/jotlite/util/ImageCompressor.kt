package io.github.feimao999.jotlite.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class ImageCandidate(
    val uri: Uri,
    val filename: String,
    val mime: String,
    val width: Int,
    val height: Int,
    val rawBytes: ByteArray,
    val maxDimension: Int,
) {
    val exceedsMaxDimension: Boolean
        get() = maxDimension > 0 && max(width, height) > maxDimension
}

object ImageCompressor {

    suspend fun inspectUri(context: Context, uri: Uri, maxDimension: Int): ImageCandidate =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val name = queryDisplayName(context, uri) ?: defaultFilenameForMime(mime)
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalArgumentException("无法读取所选图片")

            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)

            ImageCandidate(
                uri = uri,
                filename = name,
                mime = mime,
                width = opts.outWidth.coerceAtLeast(0),
                height = opts.outHeight.coerceAtLeast(0),
                rawBytes = bytes,
                maxDimension = maxDimension.coerceAtLeast(320),
            )
        }

    suspend fun compressCandidate(
        context: Context,
        candidate: ImageCandidate,
        quality: Int = 85,
    ): Triple<String, String, ByteArray> = withContext(Dispatchers.IO) {
        val targetMax = candidate.maxDimension.coerceAtLeast(320)
        val raw = candidate.rawBytes

        // Read EXIF rotation so camera photos are upright
        val rotation = runCatching {
            context.contentResolver.openInputStream(candidate.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        var sampleSize = 1
        val maxSide = max(candidate.width, candidate.height)
        while (maxSide / (sampleSize * 2) >= targetMax) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOpts)
            ?: return@withContext Triple(candidate.filename, candidate.mime, raw)

        val currentMax = max(decoded.width, decoded.height)
        val scale = if (currentMax > targetMax) targetMax.toFloat() / currentMax.toFloat() else 1f

        val matrix = Matrix()
        if (scale < 1f) {
            matrix.postScale(scale, scale)
        }
        if (rotation != 0f) {
            matrix.postRotate(rotation)
        }

        val transformed = if (scale < 1f || rotation != 0f) {
            Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                matrix,
                true,
            ).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val isPng = candidate.mime.equals("image/png", ignoreCase = true) && transformed.hasAlpha()
        val out = ByteArrayOutputStream()
        val outMime: String
        val outName: String
        if (isPng) {
            transformed.compress(Bitmap.CompressFormat.PNG, 100, out)
            outMime = "image/png"
            outName = candidate.filename
        } else {
            transformed.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), out)
            outMime = "image/jpeg"
            val stem = candidate.filename.substringBeforeLast('.', candidate.filename)
            outName = "$stem.jpg"
        }
        transformed.recycle()
        val compressed = out.toByteArray()
        if (compressed.size < raw.size || scale < 1f || rotation != 0f) {
            Triple(outName, outMime, compressed)
        } else {
            Triple(candidate.filename, candidate.mime, raw)
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${(kb * 10.0).roundToInt() / 10.0} KB"
        val mb = kb / 1024.0
        return "${(mb * 100.0).roundToInt() / 100.0} MB"
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun defaultFilenameForMime(mime: String): String {
        val ext = when {
            mime.contains("png", ignoreCase = true) -> "png"
            mime.contains("webp", ignoreCase = true) -> "webp"
            mime.contains("gif", ignoreCase = true) -> "gif"
            else -> "jpg"
        }
        return "image_${System.currentTimeMillis()}.$ext"
    }
}
