package com.patitahub.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import org.osmdroid.config.Configuration

@HiltAndroidApp
class PatitaHubApplication : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
    }

    /**
     * El cargador de red se registra a mano: Coil lo busca con ServiceLoader y en el build release (R8)
     * no lo encontraba, así que las fotos quedaban en blanco sin ningún error (D-035).
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory()) }
        .crossfade(true)
        .build()

    /**
     * La política de uso de los tiles de OpenStreetMap exige identificar la app (User-Agent).
     * La caché de tiles va al directorio de caché privado de la app (no necesita permisos de almacenamiento).
     */
    private fun configureOsmdroid() {
        Configuration.getInstance().apply {
            userAgentValue = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}"
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
    }
}
