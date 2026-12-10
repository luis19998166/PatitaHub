package com.patitahub.app.core.validation

/**
 * Nombre o apellido: se recortan espacios y se colapsan los dobles; 2–50 caracteres.
 * Igual que `profiles_before_write` + CHECK de `profiles` en la BD.
 */
object PersonName {
    const val MIN_LENGTH = 2
    const val MAX_LENGTH = 50
    private val SPACES = Regex("""\s+""")

    fun clean(raw: String): String = raw.trim().replace(SPACES, " ")

    /** Nombre limpio si es válido, o null. */
    fun parse(raw: String?): String? =
        raw?.let(::clean)?.takeIf { it.length in MIN_LENGTH..MAX_LENGTH }
}
