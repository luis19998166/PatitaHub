package com.patitahub.app.core.pets

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.dataCall
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.PetDraft
import com.patitahub.app.core.model.PetLimits
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.model.ReminderDone
import com.patitahub.app.core.model.ReminderDraft
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class SupabasePetsRepository @Inject constructor(
    private val client: SupabaseClient,
) : PetsRepository {

    override suspend fun pets(): DataResult<List<Pet>> = dataCall {
        client.from("pets")
            .select(Columns.raw(Pet.COLUMNS)) { order("created_at", Order.ASCENDING) }
            .decodeList<Pet>()
    }

    override suspend fun pet(petId: String): DataResult<Pet?> = dataCall {
        client.from("pets")
            .select(Columns.raw(Pet.COLUMNS)) { filter { eq("id", petId) } }
            .decodeList<Pet>()
            .firstOrNull()
    }

    override suspend fun createPet(draft: PetDraft): DataResult<Pet> = dataCall {
        client.from("pets")
            .insert(draft.toJson()) { select(Columns.raw(Pet.COLUMNS)) }
            .decodeSingle<Pet>()
    }

    override suspend fun updatePet(petId: String, draft: PetDraft): DataResult<Pet> = dataCall {
        client.from("pets")
            .update(draft.toJson()) {
                select(Columns.raw(Pet.COLUMNS))
                filter { eq("id", petId) }
            }
            .decodeSingle<Pet>()
    }

    override suspend fun deletePet(petId: String): DataResult<Unit> = dataCall {
        client.from("pets").delete { filter { eq("id", petId) } }
        Unit
    }

    override suspend fun reminders(petId: String?): DataResult<List<Reminder>> = dataCall {
        client.from("reminders")
            .select(Columns.raw(Reminder.COLUMNS)) {
                if (petId != null) filter { eq("pet_id", petId) }
                order("due_at", Order.ASCENDING)
            }
            .decodeList<Reminder>()
    }

    override suspend fun reminder(reminderId: String): DataResult<Reminder?> = dataCall {
        client.from("reminders")
            .select(Columns.raw(Reminder.COLUMNS)) { filter { eq("id", reminderId) } }
            .decodeList<Reminder>()
            .firstOrNull()
    }

    override suspend fun createReminder(draft: ReminderDraft): DataResult<Reminder> = dataCall {
        client.from("reminders")
            .insert(draft.toJson()) { select(Columns.raw(Reminder.COLUMNS)) }
            .decodeSingle<Reminder>()
    }

    override suspend fun updateReminder(reminderId: String, draft: ReminderDraft): DataResult<Reminder> =
        dataCall {
            client.from("reminders")
                .update(draft.toJson()) {
                    select(Columns.raw(Reminder.COLUMNS))
                    filter { eq("id", reminderId) }
                }
                .decodeSingle<Reminder>()
        }

    override suspend fun deleteReminder(reminderId: String): DataResult<Unit> = dataCall {
        client.from("reminders").delete { filter { eq("id", reminderId) } }
        Unit
    }

    override suspend fun completeReminder(reminderId: String): DataResult<Reminder?> = dataCall {
        client.postgrest.rpc("complete_reminder", buildJsonObject { put("p_reminder_id", reminderId) })
            .decodeList<Reminder>()
            .firstOrNull()
    }

    override suspend fun history(petId: String): DataResult<List<ReminderDone>> = dataCall {
        client.from("reminder_log")
            .select(Columns.raw(ReminderDone.COLUMNS)) {
                filter { eq("pet_id", petId) }
                order("done_at", Order.DESCENDING)
                limit(100)
            }
            .decodeList<ReminderDone>()
    }

    override suspend fun limits(): DataResult<PetLimits> = dataCall {
        client.postgrest.rpc("my_limits").decodeList<PetLimits>().first()
    }

    override suspend fun buyExtension(extension: Extension): DataResult<Int> = dataCall {
        client.postgrest.rpc("buy_extension", buildJsonObject { put("p_kind", extension.db) })
            .decodeAs<Int>()
    }

    private fun PetDraft.toJson(): JsonObject = buildJsonObject {
        put("name", name.trim())
        put("species", species.db)
        put("breed", breed?.trim()?.ifEmpty { null })
        put("sex", sex.db)
        put("birth_date", birthDate?.toString())
        put("photo_key", photoKey)
        put("notes", notes?.trim()?.ifEmpty { null })
    }

    private fun ReminderDraft.toJson(): JsonObject = buildJsonObject {
        put("pet_id", petId)
        put("kind", kind.db)
        put("title", title?.trim()?.ifEmpty { null })
        put("due_at", dueAt.toString())
        put("repeat", repeat.db)
        put("notes", notes?.trim()?.ifEmpty { null })
    }
}
