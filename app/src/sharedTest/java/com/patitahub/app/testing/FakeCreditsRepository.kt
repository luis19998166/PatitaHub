package com.patitahub.app.testing

import com.patitahub.app.core.credits.AdminCreditsRepository
import com.patitahub.app.core.credits.CreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.AdminUser
import com.patitahub.app.core.model.CreditTransaction

/**
 * Créditos en memoria para tests. Imita las reglas de la BD: no deja el saldo negativo
 * (INSUFFICIENT_CREDITS) y registra cada movimiento.
 */
class FakeCreditsRepository(
    var credits: Int = 0,
    var transactions: List<CreditTransaction> = emptyList(),
    /** Usuarios que encuentra admin_find_user, por celular E.164 (+591...). */
    val users: MutableMap<String, AdminUser> = mutableMapOf(),
) : CreditsRepository, AdminCreditsRepository {

    /** Si no es null, la próxima llamada falla con este error (y se limpia). */
    var failWith: DataError? = null
    val calls = mutableListOf<String>()

    private fun <T> respond(name: String, value: () -> DataResult<T>): DataResult<T> {
        calls += name
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        return value()
    }

    override suspend fun balance(): DataResult<Int> = respond("balance") { DataResult.Success(credits) }

    override suspend fun history(limit: Int): DataResult<List<CreditTransaction>> =
        respond("history") { DataResult.Success(transactions.take(limit)) }

    override suspend fun listUsers(query: String?): DataResult<List<AdminUser>> = respond("listUsers:${query.orEmpty()}") {
        val q = query?.trim()?.lowercase().orEmpty()
        DataResult.Success(users.values.filter { q.isEmpty() || it.fullName.lowercase().contains(q) || it.phone.contains(q) })
    }

    override suspend fun adjust(userId: String, amount: Int, note: String?): DataResult<Int> =
        respond("adjust:$userId:$amount") {
            val entry = users.entries.firstOrNull { it.value.id == userId }
                ?: return@respond DataResult.Failure(DataError.NOT_FOUND)
            val newBalance = entry.value.credits + amount
            if (newBalance < 0) return@respond DataResult.Failure(DataError.INSUFFICIENT_CREDITS)
            users[entry.key] = entry.value.copy(credits = newBalance)
            DataResult.Success(newBalance)
        }
}

fun testTransaction(
    id: Long,
    amount: Int,
    balanceAfter: Int,
    reason: String = "asignacion_admin",
    note: String? = null,
    createdAt: String = "2026-12-10T14:30:00+00:00",
) = CreditTransaction(id, amount, balanceAfter, reason, null, note, createdAt)

fun testAdminUser(
    id: String = "u1",
    phone: String = "+59170000301",
    credits: Int = 0,
    accountType: String = "usuario",
    firstName: String = "Uno",
) = AdminUser(id, firstName, "Usuario", phone, accountType, credits)
