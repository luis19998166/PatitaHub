package com.patitahub.app.core.di

import com.patitahub.app.core.business.AdminBusinessRepository
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.business.SupabaseBusinessRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class BusinessModule {
    @Binds abstract fun bindBusinessRepository(impl: SupabaseBusinessRepository): BusinessRepository
    @Binds abstract fun bindAdminBusinessRepository(impl: SupabaseBusinessRepository): AdminBusinessRepository
}
