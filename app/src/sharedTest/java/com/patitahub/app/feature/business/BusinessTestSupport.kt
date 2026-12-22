package com.patitahub.app.feature.business

import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.Business
import com.patitahub.app.testing.testBusiness
import java.time.Instant

class FakeConfig(val config: MapConfig = MapConfig.DEFAULT) : AppConfigRepository {
    override suspend fun mapConfig() = config
}

class FakeLocation(var permission: Boolean = true, var location: LatLng? = null) : LocationProvider {
    override fun hasPermission() = permission
    override suspend fun currentLocation() = location
}

class FakePhotos : PhotoUploader {
    var result: MediaResult<String> = MediaResult.Success("logo/new.jpg")
    val uploads = mutableListOf<Pair<MediaKind, String>>()

    override suspend fun upload(kind: MediaKind, uri: String): MediaResult<String> {
        uploads += kind to uri
        return result
    }

    val deleted = mutableListOf<String>()

    override suspend fun delete(key: String) {
        deleted += key
    }

    override fun urlFor(key: String) = "https://media.test/$key"
}

fun proBusiness(status: String = "verificado"): Business =
    testBusiness(status = status, proUntil = Instant.now().plusSeconds(30L * 24 * 3600))

fun expiredProBusiness(): Business =
    testBusiness(status = "verificado", proUntil = Instant.now().minusSeconds(3600))
