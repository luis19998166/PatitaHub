package com.patitahub.app.testing

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.PetDraft
import com.patitahub.app.core.model.PetLimits
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.model.ReminderDone
import com.patitahub.app.core.model.ReminderDraft
import com.patitahub.app.core.model.ReminderRepeat
import com.patitahub.app.core.pets.PetsRepository
import com.patitahub.app.core.reminders.ReminderScheduler
import com.patitahub.app.core.reminders.ScheduledReminder
import java.time.Instant
import java.time.ZoneOffset

/**
 * Mascotas y recordatorios en memoria. Imita la BD en lo que importa a la UI: límites
 * ([petLimit] / [reminderLimit] → LIMIT_REACHED), ampliar cobra 1 de [credits]
 * (sin saldo → INSUFFICIENT_CREDITS) y marcar hecho pasa al historial o avanza si se repite.
 */
class FakePetsRepository(
    pets: List<Pet> = emptyList(),
    reminders: List<Reminder> = emptyList(),
    var petLimit: Int = 2,
    var reminderLimit: Int = 6,
    var credits: Int = 0,
) : PetsRepository {

    val pets = pets.toMutableList()
    val reminders = reminders.toMutableList()
    val log = mutableListOf<ReminderDone>()

    /** Si no es null, la próxima llamada falla con este error (y se limpia). */
    var failWith: DataError? = null
    val calls = mutableListOf<String>()
    private var nextId = 1

    private fun <T> respond(name: String, value: () -> DataResult<T>): DataResult<T> {
        calls += name
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        return value()
    }

    override suspend fun pets() = respond("pets") { DataResult.Success(pets.toList()) }

    override suspend fun pet(petId: String) = respond("pet:$petId") { DataResult.Success(pets.find { it.id == petId }) }

    override suspend fun createPet(draft: PetDraft) = respond<Pet>("createPet") {
        if (pets.size >= petLimit) return@respond DataResult.Failure(DataError.LIMIT_REACHED)
        val pet = draft.toPet("pet-${nextId++}")
        pets += pet
        DataResult.Success(pet)
    }

    override suspend fun updatePet(petId: String, draft: PetDraft) = respond<Pet>("updatePet:$petId") {
        val index = pets.indexOfFirst { it.id == petId }
        if (index < 0) return@respond DataResult.Failure(DataError.NOT_FOUND)
        val pet = draft.toPet(petId)
        pets[index] = pet
        DataResult.Success(pet)
    }

    override suspend fun deletePet(petId: String) = respond("deletePet:$petId") {
        pets.removeAll { it.id == petId }
        reminders.removeAll { it.petId == petId }
        log.removeAll { it.petId == petId }
        DataResult.Success(Unit)
    }

    override suspend fun reminders(petId: String?) = respond("reminders:$petId") {
        DataResult.Success(reminders.filter { petId == null || it.petId == petId }.sortedBy { it.dueAtRaw })
    }

    override suspend fun reminder(reminderId: String) =
        respond("reminder:$reminderId") { DataResult.Success(reminders.find { it.id == reminderId }) }

    override suspend fun createReminder(draft: ReminderDraft) = respond<Reminder>("createReminder") {
        if (reminders.size >= reminderLimit) return@respond DataResult.Failure(DataError.LIMIT_REACHED)
        val reminder = draft.toReminder("rem-${nextId++}")
        reminders += reminder
        DataResult.Success(reminder)
    }

    override suspend fun updateReminder(reminderId: String, draft: ReminderDraft) =
        respond<Reminder>("updateReminder:$reminderId") {
            val index = reminders.indexOfFirst { it.id == reminderId }
            if (index < 0) return@respond DataResult.Failure(DataError.NOT_FOUND)
            val reminder = draft.toReminder(reminderId)
            reminders[index] = reminder
            DataResult.Success(reminder)
        }

    override suspend fun deleteReminder(reminderId: String) = respond("deleteReminder:$reminderId") {
        reminders.removeAll { it.id == reminderId }
        DataResult.Success(Unit)
    }

    override suspend fun completeReminder(reminderId: String) = respond<Reminder?>("complete:$reminderId") {
        val index = reminders.indexOfFirst { it.id == reminderId }
        if (index < 0) return@respond DataResult.Failure(DataError.NOT_FOUND)
        val reminder = reminders[index]
        log += ReminderDone(log.size.toLong() + 1, reminder.petId, reminder.kindDb, reminder.title, reminder.dueAtRaw, NOW.toString())
        if (reminder.repeat == ReminderRepeat.NONE) {
            reminders.removeAt(index)
            DataResult.Success(null)
        } else {
            val next = reminder.copy(dueAtRaw = (reminder.dueAt ?: NOW).atOffset(ZoneOffset.UTC).plusWeeks(1).toInstant().toString())
            reminders[index] = next
            DataResult.Success(next)
        }
    }

    override suspend fun history(petId: String) =
        respond("history:$petId") { DataResult.Success(log.filter { it.petId == petId }.reversed()) }

    override suspend fun limits() = respond("limits") {
        DataResult.Success(PetLimits(pets.size, petLimit, reminders.size, reminderLimit, 1, 3, credits))
    }

    override suspend fun buyExtension(extension: Extension) = respond<Int>("buy:${extension.db}") {
        if (credits < 1) return@respond DataResult.Failure(DataError.INSUFFICIENT_CREDITS)
        credits -= 1
        when (extension) {
            Extension.PETS -> { petLimit += 1; DataResult.Success(petLimit) }
            Extension.REMINDERS -> { reminderLimit += 3; DataResult.Success(reminderLimit) }
        }
    }

    private fun PetDraft.toPet(id: String) = Pet(
        id = id, name = name.trim(), speciesDb = species.db, breed = breed, sexDb = sex.db,
        birthDateRaw = birthDate?.toString(), photoKey = photoKey, notes = notes,
    )

    private fun ReminderDraft.toReminder(id: String) = Reminder(
        id = id, petId = petId, kindDb = kind.db, title = title, dueAtRaw = dueAt.toString(),
        repeatDb = repeat.db, notes = notes,
    )

    companion object {
        val NOW: Instant = Instant.parse("2026-12-10T15:00:00Z")
    }
}

/** Programador de notificaciones que solo recuerda lo último que se le pidió. */
class FakeReminderScheduler : ReminderScheduler {
    var scheduled: List<ScheduledReminder> = emptyList()
    var cancelled = 0

    override fun replaceAll(items: List<ScheduledReminder>) {
        scheduled = items
    }

    override fun cancelAll() {
        scheduled = emptyList()
        cancelled++
    }
}

fun testPet(
    id: String = "pet-a",
    name: String = "Michi",
    species: String = "gato",
    photoKey: String? = null,
) = Pet(id = id, name = name, speciesDb = species, photoKey = photoKey)

fun testReminder(
    id: String = "rem-a",
    petId: String = "pet-a",
    kind: String = "vacuna",
    dueAt: String = "2026-12-20T13:00:00Z",
    repeat: String = "ninguna",
    title: String? = null,
) = Reminder(id = id, petId = petId, kindDb = kind, title = title, dueAtRaw = dueAt, repeatDb = repeat)
