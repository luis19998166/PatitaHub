package com.patitahub.app.core.di

import com.patitahub.app.core.pets.PetsRepository
import com.patitahub.app.core.pets.SupabasePetsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class PetsModule {
    @Binds abstract fun bindPets(impl: SupabasePetsRepository): PetsRepository
}
