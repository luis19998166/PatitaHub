package com.patitahub.app.core.model

/**
 * Tipo de cuenta. [dbValue] es el valor guardado en `profiles.account_type` (Fase 2).
 * `ADMIN` solo se asigna a mano en la base de datos.
 */
enum class AccountType(val dbValue: String) {
    USUARIO("usuario"),
    NEGOCIO("negocio"),
    ADMIN("admin");

    companion object {
        fun fromDb(value: String?): AccountType? =
            entries.firstOrNull { it.dbValue == value?.trim()?.lowercase() }
    }
}
