package com.patitahub.app.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de `public.profiles` (solo las columnas que usa la app). */
@Serializable
data class Profile(
    val id: String,
    @SerialName("account_type") val accountTypeDb: String,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
    val phone: String,
    @SerialName("photo_key") val photoKey: String? = null,
) {
    val accountType: AccountType
        get() = AccountType.fromDb(accountTypeDb) ?: AccountType.USUARIO

    val fullName: String
        get() = "$firstName $lastName"

    companion object {
        /** Columnas a pedir a la BD; deben coincidir con los @SerialName de arriba. */
        val COLUMNS = listOf("id", "account_type", "first_name", "last_name", "phone", "photo_key")
    }
}
