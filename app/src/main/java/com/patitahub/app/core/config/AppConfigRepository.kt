package com.patitahub.app.core.config

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** Lee la configuración ajustable (`app_config`). */
interface AppConfigRepository {
    /** Nunca falla: sin red devuelve [MapConfig.DEFAULT]. */
    suspend fun mapConfig(): MapConfig
}

@Singleton
class SupabaseAppConfigRepository @Inject constructor(
    private val client: SupabaseClient,
) : AppConfigRepository {

    @Serializable
    private data class ConfigRow(val key: String, val value: JsonElement)

    @Volatile private var cached: MapConfig? = null

    override suspend fun mapConfig(): MapConfig {
        cached?.let { return it }
        return try {
            val rows = client.from("app_config")
                .select(Columns.list("key", "value")) { filter { isIn("key", MapConfig.KEYS) } }
                .decodeList<ConfigRow>()
            val values = rows.associate { it.key to (it.value as? JsonPrimitive)?.doubleOrNull }
            MapConfig.fromValues(values).also { cached = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            MapConfig.DEFAULT // no se cachea: se reintenta la próxima vez
        }
    }
}
