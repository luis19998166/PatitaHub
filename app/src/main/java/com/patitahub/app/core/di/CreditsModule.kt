package com.patitahub.app.core.di

import com.patitahub.app.core.credits.AdminCreditsRepository
import com.patitahub.app.core.credits.CreditsRepository
import com.patitahub.app.core.credits.SupabaseCreditsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class CreditsModule {
    @Binds abstract fun bindCredits(impl: SupabaseCreditsRepository): CreditsRepository
    @Binds abstract fun bindAdminCredits(impl: SupabaseCreditsRepository): AdminCreditsRepository
}
