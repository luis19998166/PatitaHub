package com.patitahub.app.core.pets

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.PetDraft
import com.patitahub.app.core.model.PetLimits
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.model.ReminderDone
import com.patitahub.app.core.model.ReminderDraft

/** Mis mascotas y recordatorios (spec 5.4). Los límites y el cobro los controla la BD (D-028). */
interface PetsRepository {
    suspend fun pets(): DataResult<List<Pet>>
    suspend fun pet(petId: String): DataResult<Pet?>
    suspend fun createPet(draft: PetDraft): DataResult<Pet>
    suspend fun updatePet(petId: String, draft: PetDraft): DataResult<Pet>
    suspend fun deletePet(petId: String): DataResult<Unit>

    /** Recordatorios activos, de una mascota o de todas (null), ordenados por fecha. */
    suspend fun reminders(petId: String? = null): DataResult<List<Reminder>>
    suspend fun reminder(reminderId: String): DataResult<Reminder?>
    suspend fun createReminder(draft: ReminderDraft): DataResult<Reminder>
    suspend fun updateReminder(reminderId: String, draft: ReminderDraft): DataResult<Reminder>
    suspend fun deleteReminder(reminderId: String): DataResult<Unit>

    /** Marca como hecho. Devuelve el recordatorio con la próxima fecha, o null si era de una sola vez. */
    suspend fun completeReminder(reminderId: String): DataResult<Reminder?>

    /** Historial de hechos de una mascota (más reciente primero). */
    suspend fun history(petId: String): DataResult<List<ReminderDone>>

    suspend fun limits(): DataResult<PetLimits>

    /** Gasta 1 crédito y amplía. Devuelve el límite nuevo. */
    suspend fun buyExtension(extension: Extension): DataResult<Int>
}
