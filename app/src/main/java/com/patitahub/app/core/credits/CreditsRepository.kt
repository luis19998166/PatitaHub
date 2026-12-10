package com.patitahub.app.core.credits

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.AdminUser
import com.patitahub.app.core.model.CreditTransaction

/** Saldo e historial de créditos de la cuenta con sesión. La app solo lee: cobrar y sumar lo hace la BD. */
interface CreditsRepository {
    suspend fun balance(): DataResult<Int>

    /** Movimientos más recientes primero. */
    suspend fun history(limit: Int = HISTORY_LIMIT): DataResult<List<CreditTransaction>>

    companion object {
        const val HISTORY_LIMIT = 100
    }
}

/** Solo admin (la BD lo controla). */
interface AdminCreditsRepository {
    /** Cuentas registradas, las más nuevas primero; [query] busca por nombre, celular o negocio. */
    suspend fun listUsers(query: String?): DataResult<List<AdminUser>>

    /** Suma (amount > 0) o quita (amount < 0). Devuelve el saldo nuevo. */
    suspend fun adjust(userId: String, amount: Int, note: String?): DataResult<Int>
}
