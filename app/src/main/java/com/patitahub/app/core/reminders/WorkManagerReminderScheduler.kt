package com.patitahub.app.core.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : ReminderScheduler {

    private val workManager get() = WorkManager.getInstance(context)

    override fun replaceAll(items: List<ScheduledReminder>) {
        workManager.cancelAllWorkByTag(TAG)
        items.forEach { item ->
            val delay = Duration.between(clock.instant(), item.at).coerceAtLeast(Duration.ZERO)
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay)
                .addTag(TAG)
                .setInputData(
                    workDataOf(
                        ReminderWorker.KEY_ID to item.reminderId,
                        ReminderWorker.KEY_PET to item.petName,
                        ReminderWorker.KEY_KIND to item.kindDb,
                        ReminderWorker.KEY_TITLE to item.title,
                    ),
                )
                .build()
            workManager.enqueueUniqueWork("$TAG-${item.reminderId}", ExistingWorkPolicy.REPLACE, request)
        }
    }

    override fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG)
    }

    private companion object {
        const val TAG = "reminder"
    }
}
