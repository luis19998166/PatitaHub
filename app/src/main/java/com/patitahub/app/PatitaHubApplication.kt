package com.patitahub.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import org.osmdroid.config.Configuration

@HiltAndroidApp
class PatitaHubApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
    }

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
