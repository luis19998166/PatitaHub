package com.patitahub.app.feature.account

import androidx.lifecycle.ViewModel
import com.patitahub.app.core.config.SupabaseConfig
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import javax.inject.Inject

sealed interface SupabaseStatus {
    data class Ready(val host: String) : SupabaseStatus
    data object MissingConfig : SupabaseStatus
    data object Error : SupabaseStatus
}

@HiltViewModel
class AccountViewModel @Inject constructor(
    config: SupabaseConfig,
    client: Lazy<SupabaseClient>,
) : ViewModel() {

    /** Estado del cliente Supabase (diagnóstico de la Fase 1; se reemplaza por el perfil en la Fase 3). */
    val supabaseStatus: SupabaseStatus = resolveSupabaseStatus(config) { client.get() }
}

/** Crea el cliente solo si hay configuración; cualquier fallo al crearlo se reporta como [SupabaseStatus.Error]. */
internal fun resolveSupabaseStatus(config: SupabaseConfig, createClient: () -> Any): SupabaseStatus {
    val host = config.host
    if (!config.isConfigured || host == null) return SupabaseStatus.MissingConfig
    return runCatching { createClient() }
        .fold(onSuccess = { SupabaseStatus.Ready(host) }, onFailure = { SupabaseStatus.Error })
}
