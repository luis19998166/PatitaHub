package com.patitahub.app.core.di

import com.patitahub.app.core.reports.ReportsRepository
import com.patitahub.app.core.reports.SupabaseReportsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ReportsModule {
    @Binds abstract fun bindReports(impl: SupabaseReportsRepository): ReportsRepository
}
