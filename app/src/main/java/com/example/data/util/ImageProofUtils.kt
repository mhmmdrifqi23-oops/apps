package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: error("Gagal membaca gambar yang dipilih.")

                val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (maxSide / sampleSize > MAX_DIMENSION * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: error("Gambar tidak dapat diproses.")

                val scaledBitmap = scaleDownIfNeeded(rawBitmap, MAX_DIMENSION)
                if (scaledBitmap !== rawBitmap) {
                    rawBitmap.recycle()
                }

                val out = ByteArrayOutputStream()
                var quality = 68
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                while (out.size() > MAX_BYTES && quality > 30) {
                    out.reset()
                    quality -= 12
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                }
                scaledBitmap.recycle()

                val bytes = out.toByteArray()
                Base64.encodeToString(bytes, Base64.NO_WRAP)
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
