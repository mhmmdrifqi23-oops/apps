package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

object ImageProofUtils {

    private const val MAX_DIMENSION = 720
    private const val MAX_BYTES = 180_000

    private val bitmapCache = LruCache<String, ImageBitmap>(24)

    fun createCameraProofUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_proofs").apply { mkdirs() }
        val file = File(dir, "proof_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeScaledBitmap(context, uri)
                    ?: error("Gagal membaca gambar yang dipilih. Pastikan file berupa foto yang valid.")

                val scaledBitmap = scaleDownIfNeeded(decoded, MAX_DIMENSION)
                if (scaledBitmap !== decoded) {
                    decoded.recycle()
                }

                val out = ByteArrayOutputStream()
                var quality = 72
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                while (out.size() > MAX_BYTES && quality > 28) {
                    out.reset()
                    quality -= 12
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                }
                scaledBitmap.recycle()

                cleanupTempCameraFileIfNeeded(context, uri)

                val bytes = out.toByteArray()
                if (bytes.isEmpty()) error("Hasil kompresi gambar kosong.")
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
        }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val imageDecoderBitmap = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > MAX_DIMENSION || h > MAX_DIMENSION) {
                        val ratio = MAX_DIMENSION.toFloat() / maxOf(w, h).coerceAtLeast(1).toFloat()
                        val targetW = (w * ratio).toInt().coerceAtLeast(1)
                        val targetH = (h * ratio).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            }.getOrNull()
            if (imageDecoderBitmap != null) return imageDecoderBitmap
        }

        return decodeWithBitmapFactory(context, uri)
    }

    private fun decodeWithBitmapFactory(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = resolver.openInputStream(uri)?.use { stream ->
            // BitmapFactory.decodeStream returns null when inJustDecodeBounds = true; that is normal.
            BitmapFactory.decodeStream(stream, null, bounds)
            true
        } ?: false
        if (!opened) return null

        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        if (maxSide > 0) {
            while (maxSide / sampleSize > MAX_DIMENSION * 2) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = readExifRotationDegrees(context, uri)
        if (rotationDegrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    private fun cleanupTempCameraFileIfNeeded(context: Context, uri: Uri) {
        runCatching {
            if (uri.authority == "${context.packageName}.fileprovider") {
                val name = uri.lastPathSegment ?: return
                val tempFile = File(File(context.cacheDir, "camera_proofs"), name)
                if (tempFile.exists()) {
                    tempFile.delete()
                }
            }
        }
    }

    fun getCachedBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        val key = "${base64.length}_${base64.hashCode()}"
        return bitmapCache.get(key)
    }

    suspend fun decodeBase64ToImageBitmapAsync(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        val key = "${base64.length}_${base64.hashCode()}"
        bitmapCache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeBase64ToImageBitmap(base64)?.also { bmp ->
                bitmapCache.put(key, bmp)
            }
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}

@Composable
fun rememberDecodedProofBitmap(base64: String): ImageBitmap? {
    val cached = ImageProofUtils.getCachedBitmap(base64)
    val state by produceState(initialValue = cached, key1 = base64) {
        value = if (base64.isBlank()) {
            null
        } else {
            ImageProofUtils.decodeBase64ToImageBitmapAsync(base64)
        }
    }
    return state
}
