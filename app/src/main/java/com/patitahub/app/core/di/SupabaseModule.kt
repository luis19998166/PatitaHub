package com.patitahub.app.core.di

import com.patitahub.app.BuildConfig
import com.patitahub.app.core.config.SupabaseConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {

    @Provides
    @Singleton
    fun provideSupabaseConfig(): SupabaseConfig = SupabaseConfig(
        url = BuildConfig.SUPABASE_URL,
        publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
    )

    /**
     * Cliente único de Supabase. Inyectarlo con `dagger.Lazy` donde no sea imprescindible,
     * para no crearlo antes de tiempo.
     */
    @Provides
    @Singleton
    fun provideSupabaseClient(config: SupabaseConfig): SupabaseClient {
        check(config.isConfigured) {
            "Faltan SUPABASE_URL / SUPABASE_PUBLISHABLE_KEY en local.properties"
        }
        return createSupabaseClient(
            supabaseUrl = config.url.trim(),
            supabaseKey = config.publishableKey.trim(),
        ) {
            install(Auth)
            install(Postgrest)
        }
    }
}
