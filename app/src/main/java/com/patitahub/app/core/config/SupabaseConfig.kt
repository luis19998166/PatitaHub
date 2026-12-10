package com.patitahub.app.core.config

/**
 * Claves públicas de Supabase, leídas de `local.properties` vía `BuildConfig`.
 * Nunca contiene la `service_role` / secret key.
 */
data class SupabaseConfig(
    val url: String,
    val publishableKey: String,
) {
    /** Host del proyecto (ej. `xxxx.supabase.co`), o null si la URL no es válida. */
    val host: String?
        get() = url.trim()
            .takeIf { it.startsWith(HTTPS) }
            ?.removePrefix(HTTPS)
            ?.substringBefore('/')
            ?.takeIf { it.isNotBlank() && !it.contains(' ') }

    val isConfigured: Boolean
        get() = host != null && publishableKey.isNotBlank()

    private companion object {
        const val HTTPS = "https://"
    }
}
