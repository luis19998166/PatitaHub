package com.patitahub.app.core.model

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `public.pet_sex`. */
enum class PetSex(val db: String) {
    MALE("macho"),
    FEMALE("hembra"),
    UNKNOWN("desconocido"),
    ;

    companion object {
        fun fromDb(value: String): PetSex = entries.firstOrNull { it.db == value } ?: UNKNOWN
    }
}

/** `public.reminder_kind` (spec 5.4). */
enum class ReminderKind(val db: String) {
    VACCINE("vacuna"),
    DEWORMING("desparasitacion"),
    BATH("bano"),
    CHECKUP("consulta"),
    MEDICATION("medicamento"),
    OTHER("otro"),
    ;

    companion object {
        fun fromDb(value: String): ReminderKind = entries.firstOrNull { it.db == value } ?: OTHER
    }
}

/** `public.reminder_repeat`. */
enum class ReminderRepeat(val db: String) {
    NONE("ninguna"),
    WEEKLY("semanal"),
    MONTHLY("mensual"),
    YEARLY("anual"),
    ;

    companion object {
        fun fromDb(value: String): ReminderRepeat = entries.firstOrNull { it.db == value } ?: NONE
    }
}

/** Ficha de mascota (fila de `public.pets`; la RLS solo deja ver las propias). */
@Serializable
data class Pet(
    val id: String,
    val name: String,
    @SerialName("species") val speciesDb: String,
    val breed: String? = null,
    @SerialName("sex") val sexDb: String = PetSex.UNKNOWN.db,
    @SerialName("birth_date") val birthDateRaw: String? = null,
    @SerialName("photo_key") val photoKey: String? = null,
    val notes: String? = null,
) {
    val species: Species get() = Species.fromDb(speciesDb)
    val sex: PetSex get() = PetSex.fromDb(sexDb)
    val birthDate: LocalDate? get() = birthDateRaw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    companion object {
        const val COLUMNS = "id,name,species,breed,sex,birth_date,photo_key,notes"
    }
}

/** Recordatorio activo (fila de `public.reminders`). */
@Serializable
data class Reminder(
    val id: String,
    @SerialName("pet_id") val petId: String,
    @SerialName("kind") val kindDb: String,
    val title: String? = null,
    @SerialName("due_at") val dueAtRaw: String,
    @SerialName("repeat") val repeatDb: String = ReminderRepeat.NONE.db,
    val notes: String? = null,
) {
    val kind: ReminderKind get() = ReminderKind.fromDb(kindDb)
    val repeat: ReminderRepeat get() = ReminderRepeat.fromDb(repeatDb)
    val dueAt: Instant? get() = parseTimestamp(dueAtRaw)

    companion object {
        const val COLUMNS = "id,pet_id,kind,title,due_at,repeat,notes"
    }
}

/** Recordatorio hecho (fila de `public.reminder_log`). */
@Serializable
data class ReminderDone(
    val id: Long,
    @SerialName("pet_id") val petId: String,
    @SerialName("kind") val kindDb: String,
    val title: String? = null,
    @SerialName("due_at") val dueAtRaw: String,
    @SerialName("done_at") val doneAtRaw: String,
) {
    val kind: ReminderKind get() = ReminderKind.fromDb(kindDb)
    val dueAt: Instant? get() = parseTimestamp(dueAtRaw)
    val doneAt: Instant? get() = parseTimestamp(doneAtRaw)

    companion object {
        const val COLUMNS = "id,pet_id,kind,title,due_at,done_at"
    }
}

/** Uso y límites (`my_limits`). Los límites ya incluyen lo ampliado con créditos (D-011). */
@Serializable
data class PetLimits(
    @SerialName("pets_used") val petsUsed: Int,
    @SerialName("pets_limit") val petsLimit: Int,
    @SerialName("reminders_used") val remindersUsed: Int,
    @SerialName("reminders_limit") val remindersLimit: Int,
    @SerialName("extra_pets_per_credit") val extraPetsPerCredit: Int,
    @SerialName("extra_reminders_per_credit") val extraRemindersPerCredit: Int,
    val credits: Int,
) {
    val canAddPet: Boolean get() = petsUsed < petsLimit
    val canAddReminder: Boolean get() = remindersUsed < remindersLimit
}

/** Qué se amplía con 1 crédito. */
enum class Extension(val db: String) {
    PETS("mascotas"),
    REMINDERS("recordatorios"),
}

/** Datos para crear o editar una mascota. */
data class PetDraft(
    val name: String,
    val species: Species,
    val breed: String? = null,
    val sex: PetSex = PetSex.UNKNOWN,
    val birthDate: LocalDate? = null,
    val photoKey: String? = null,
    val notes: String? = null,
)

/** Datos para crear o editar un recordatorio. */
data class ReminderDraft(
    val petId: String,
    val kind: ReminderKind,
    val dueAt: Instant,
    val repeat: ReminderRepeat = ReminderRepeat.NONE,
    val title: String? = null,
    val notes: String? = null,
)
