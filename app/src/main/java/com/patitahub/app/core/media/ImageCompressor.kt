package com.patitahub.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cálculos de tamaño, separados para poder testearlos sin Android. */
object ImageSizing {
    const val MAX_SIDE = 1600
    const val TARGET_BYTES = 700 * 1024

    /** Mayor potencia de 2 que deja el lado mayor ≥ [maxSide] (decodificar sin gastar memoria de más). */
    fun inSampleSize(width: Int, height: Int, maxSide: Int = MAX_SIDE): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    /** Tamaño final con el lado mayor ≤ [maxSide], manteniendo la proporción. */
    fun scaledSize(width: Int, height: Int, maxSide: Int = MAX_SIDE): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= maxSide) return width to height
        val ratio = maxSide.toDouble() / longest
        return maxOf(1, (width * ratio).toInt()) to maxOf(1, (height * ratio).toInt())
    }

    /** Grados a rotar según la orientación EXIF (las cámaras guardan la foto "acostada"). */
    fun rotationDegrees(exifOrientation: Int): Int = when (exifOrientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0 // las orientaciones "espejadas" son muy raras en cámaras de celular
    }
}

/**
 * Prepara una foto elegida por el usuario para subirla: corrige la rotación, reduce a 1600 px como
 * máximo y la guarda como JPEG (~0,5 MB). Además así se descartan los metadatos EXIF (incluida la
 * ubicación GPS de la foto).
 */
@Singleton
class ImageCompressor @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    /** Bytes JPEG listos para subir, o null si el archivo no es una imagen legible. */
    suspend fun compress(uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { compressOrThrow(uri) }.getOrNull()
    }

    private fun compressOrThrow(uri: Uri): ByteArray? {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageSizing.inSampleSize(bounds.outWidth, bounds.outHeight)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null

        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val prepared = scaleAndRotate(decoded, ImageSizing.rotationDegrees(orientation))
        try {
            var quality = 82
            var bytes = prepared.toJpeg(quality)
            while (bytes.size > ImageSizing.TARGET_BYTES && quality > 50) {
                quality -= 12
                bytes = prepared.toJpeg(quality)
            }
            return bytes
        } finally {
            prepared.recycle()
        }
    }

    private fun scaleAndRotate(source: Bitmap, degrees: Int): Bitmap {
        val (width, height) = ImageSizing.scaledSize(source.width, source.height)
        val matrix = Matrix().apply {
            postScale(width.toFloat() / source.width, height.toFloat() / source.height)
            if (degrees != 0) postRotate(degrees.toFloat())
        }
        val result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (result != source) source.recycle()
        return result
    }

    private fun Bitmap.toJpeg(quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
}
