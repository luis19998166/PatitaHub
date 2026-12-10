package com.patitahub.app.core.di

import com.patitahub.app.core.posts.PostsRepository
import com.patitahub.app.core.posts.SupabasePostsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class PostsModule {
    @Binds abstract fun bindPosts(impl: SupabasePostsRepository): PostsRepository
}
