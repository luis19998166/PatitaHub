package com.patitahub.app.core.di

import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.SupabaseAppConfigRepository
import com.patitahub.app.core.location.AndroidLocationProvider
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.feature.map.MapPointsRepository
import com.patitahub.app.feature.map.MapPreferences
import com.patitahub.app.feature.map.SupabaseMapPointsRepository
import com.patitahub.app.feature.map.SharedMapPreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class MapModule {
    @Binds abstract fun bindAppConfigRepository(impl: SupabaseAppConfigRepository): AppConfigRepository
    @Binds abstract fun bindLocationProvider(impl: AndroidLocationProvider): LocationProvider
    @Binds abstract fun bindMapPreferences(impl: SharedMapPreferences): MapPreferences
    @Binds abstract fun bindMapPointsRepository(impl: SupabaseMapPointsRepository): MapPointsRepository
}
