package com.patitahub.app.core.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Mismos casos que la sección 1 de supabase/tests/0001_nucleo_test.sql. */
class PhoneNumberTest {

    private fun normalized(raw: String?) = PhoneNumber.parse(raw)?.e164

    @Test
    fun `acepta formatos validos y normaliza a +591`() {
        mapOf(
            "71234567" to "+59171234567",
            "61234567" to "+59161234567",
            " 7123 4567 " to "+59171234567",
            "712-345-67" to "+59171234567",
            "+59171234567" to "+59171234567",
            "+591 7123 4567" to "+59171234567",
            "59171234567" to "+59171234567",
            "0059171234567" to "+59171234567",
        ).forEach { (raw, expected) -> assertEquals("entrada: '$raw'", expected, normalized(raw)) }
    }

    @Test
    fun `rechaza numeros invalidos`() {
        listOf(
            "51234567", "7123456", "712345678", "+5471234567", "+71234567", "7123abcd", "", null,
        ).forEach { raw -> assertNull("entrada: '$raw'", normalized(raw)) }
    }

    @Test
    fun `formatos distintos del mismo numero son iguales`() {
        assertEquals(PhoneNumber.parse("7123 4567"), PhoneNumber.parse("+591 712-34567"))
    }

    @Test
    fun `email tecnico y digitos locales`() {
        val phone = PhoneNumber.parse("71234567")!!
        assertEquals("59171234567@phone.patitahub.app", phone.authEmail)
        assertEquals("71234567", phone.localDigits)
        assertEquals("+591 7123 4567", phone.display)
    }
}
