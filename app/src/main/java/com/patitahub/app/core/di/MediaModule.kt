package com.patitahub.app.core.di

import com.patitahub.app.BuildConfig
import com.patitahub.app.core.media.AccessTokenProvider
import com.patitahub.app.core.media.MediaRepository
import com.patitahub.app.core.media.WorkerMediaRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import javax.inject.Qualifier
import javax.inject.Singleton

/** URL base del Worker de fotos (BuildConfig.MEDIA_WORKER_URL, desde local.properties). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MediaWorkerUrl

@Module
@InstallIn(SingletonComponent::class)
object MediaModule {

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = HttpClient(OkHttp) {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 60_000
        }
    }

    @Provides
    @MediaWorkerUrl
    fun provideMediaWorkerUrl(): String = BuildConfig.MEDIA_WORKER_URL

    @Provides
    fun provideAccessTokenProvider(client: SupabaseClient): AccessTokenProvider =
        AccessTokenProvider { client.auth.currentAccessTokenOrNull() }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaBindingsModule {
    @Binds
    @Singleton
    abstract fun bindMediaRepository(impl: WorkerMediaRepository): MediaRepository
}
