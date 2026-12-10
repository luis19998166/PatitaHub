package com.patitahub.app.core.di

import com.patitahub.app.core.reminders.ReminderScheduler
import com.patitahub.app.core.reminders.WorkManagerReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RemindersModule {
    @Binds abstract fun bindScheduler(impl: WorkManagerReminderScheduler): ReminderScheduler
}
