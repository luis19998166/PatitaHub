package com.patitahub.app.core.validation

/**
 * PIN de acceso (D-004): exactamente 6 dígitos. Al crear la cuenta además se rechazan los PIN
 * triviales (todos iguales o en escalera), que serían los primeros en probarse.
 */
object Pin {
    const val LENGTH = 6

    enum class Problem { WRONG_LENGTH, TOO_SIMPLE }

    fun isWellFormed(pin: String): Boolean = pin.length == LENGTH && pin.all { it in '0'..'9' }

    /** Problema de un PIN nuevo, o null si sirve. */
    fun checkNew(pin: String): Problem? = when {
        !isWellFormed(pin) -> Problem.WRONG_LENGTH
        isTooSimple(pin) -> Problem.TOO_SIMPLE
        else -> null
    }

    /** 000000, 111111, 123456, 234567, 987654, 543210… */
    private fun isTooSimple(pin: String): Boolean {
        val steps = pin.map { it - '0' }.zipWithNext { a, b -> b - a }.toSet()
        return steps == setOf(0) || steps == setOf(1) || steps == setOf(-1)
    }
}
