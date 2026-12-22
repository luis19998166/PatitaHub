package com.patitahub.app.feature.business

import android.net.Uri
import com.patitahub.app.core.media.ImageCompressor
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaRepository
import com.patitahub.app.core.media.MediaResult
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Comprime y sube una foto elegida. Recibe la Uri como texto para que los ViewModels
 * se puedan probar sin Android.
 */
interface PhotoUploader {
    /** Devuelve la clave de la foto subida. */
    suspend fun upload(kind: MediaKind, uri: String): MediaResult<String>

    /** Borra una foto propia que ya no se usa; si falla no importa, solo queda ocupando lugar. */
    suspend fun delete(key: String)
    fun urlFor(key: String): String
}

@Singleton
class DefaultPhotoUploader @Inject constructor(
    private val compressor: ImageCompressor,
    private val media: MediaRepository,
) : PhotoUploader {
    override suspend fun upload(kind: MediaKind, uri: String): MediaResult<String> {
        val bytes = compressor.compress(Uri.parse(uri)) ?: return MediaResult.Failure(MediaError.INVALID_IMAGE)
        return when (val result = media.upload(kind, bytes)) {
            is MediaResult.Success -> MediaResult.Success(result.value.key)
            is MediaResult.Failure -> result
        }
    }

    override suspend fun delete(key: String) {
        media.delete(key)
    }

    override fun urlFor(key: String): String = media.urlFor(key)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PhotoUploaderModule {
    @Binds abstract fun bindPhotoUploader(impl: DefaultPhotoUploader): PhotoUploader
}

/** Precio con formato boliviano: `85,50`. */
fun formatPrice(value: Double): String =
    DecimalFormat("0.00", DecimalFormatSymbols(Locale.US).apply { decimalSeparator = ',' }).format(value)

internal fun String?.blankToNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
