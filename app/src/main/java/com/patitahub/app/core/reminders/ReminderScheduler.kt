package com.patitahub.app.core.reminders

import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.Reminder
import java.time.Instant

/** Una notificación local a programar (D-028). */
data class ScheduledReminder(
    val reminderId: String,
    val petName: String,
    val kindDb: String,
    val title: String?,
    val at: Instant,
)

/** Programa las notificaciones locales de los recordatorios. */
interface ReminderScheduler {
    /** Reemplaza todo lo programado por [items]. */
    fun replaceAll(items: List<ScheduledReminder>)
    fun cancelAll()
}

/**
 * Qué notificar: los recordatorios activos con fecha futura. Los vencidos no se notifican de nuevo
 * (siguen en la lista hasta que se marcan hechos).
 */
fun buildSchedule(reminders: List<Reminder>, pets: List<Pet>, now: Instant): List<ScheduledReminder> {
    val names = pets.associate { it.id to it.name }
    return reminders.mapNotNull { reminder ->
        val at = reminder.dueAt ?: return@mapNotNull null
        val petName = names[reminder.petId] ?: return@mapNotNull null
        if (!at.isAfter(now)) return@mapNotNull null
        ScheduledReminder(reminder.id, petName, reminder.kindDb, reminder.title, at)
    }
}
