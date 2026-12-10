package com.patitahub.app.core.validation

/**
 * Celular boliviano normalizado (`+5916XXXXXXX` / `+5917XXXXXXX`).
 *
 * Misma lógica que `public.normalize_bo_phone` en `supabase/migrations/0001_nucleo.sql`:
 * si se cambia una, cambiar la otra. La BD es la que manda; esto solo da errores tempranos en la app.
 */
@JvmInline
value class PhoneNumber private constructor(val e164: String) {

    /** Los 8 dígitos locales, ej. `71234567`. */
    val localDigits: String get() = e164.removePrefix(COUNTRY_PREFIX)

    /** Para mostrar: `+591 7123 4567`. */
    val display: String get() = "$COUNTRY_PREFIX ${localDigits.take(4)} ${localDigits.drop(4)}"

    /** Email técnico interno de Supabase Auth (D-004). El usuario nunca lo ve. */
    val authEmail: String get() = e164.removePrefix("+") + AUTH_EMAIL_DOMAIN

    override fun toString(): String = e164

    companion object {
        private const val COUNTRY_PREFIX = "+591"
        private const val AUTH_EMAIL_DOMAIN = "@phone.patitahub.app"
        private val ALLOWED = Regex("""^\+?[0-9 ().-]+$""")
        private val LOCAL = Regex("""^[67][0-9]{7}$""")

        /** Devuelve el número normalizado, o null si no es un celular boliviano válido. */
        fun parse(raw: String?): PhoneNumber? {
            val trimmed = raw?.trim() ?: return null
            if (!ALLOWED.matches(trimmed)) return null

            var digits = trimmed.filter(Char::isDigit)
            digits = when {
                digits.length == 13 && digits.startsWith("00591") -> digits.substring(5)
                digits.length == 11 && digits.startsWith("591") -> digits.substring(3)
                trimmed.startsWith("+") -> return null // "+" con otro código de país
                else -> digits
            }
            return if (LOCAL.matches(digits)) PhoneNumber(COUNTRY_PREFIX + digits) else null
        }
    }
}
