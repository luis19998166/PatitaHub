package com.patitahub.app.core.reminders

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.pets.PetsRepository
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Baja los recordatorios de Supabase y reprograma las notificaciones locales.
 * Se llama al iniciar sesión y después de cada cambio en mascotas o recordatorios.
 */
@Singleton
class ReminderSync @Inject constructor(
    private val repository: PetsRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend fun sync() {
        val pets = repository.pets() as? DataResult.Success ?: return
        val reminders = repository.reminders() as? DataResult.Success ?: return
        scheduler.replaceAll(buildSchedule(reminders.value, pets.value, clock.instant()))
    }

    fun clear() = scheduler.cancelAll()
}
