package com.patitahub.app.core.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinTest {

    @Test
    fun `seis digitos bien formados`() {
        assertTrue(Pin.isWellFormed("482915"))
        assertFalse(Pin.isWellFormed("48291"))
        assertFalse(Pin.isWellFormed("4829150"))
        assertFalse(Pin.isWellFormed("48a915"))
        assertFalse(Pin.isWellFormed(""))
    }

    @Test
    fun `PIN nuevo valido`() {
        listOf("482915", "102938", "135790", "112233", "901234").forEach {
            assertNull("PIN $it", Pin.checkNew(it))
        }
    }

    @Test
    fun `PIN nuevo trivial`() {
        listOf("000000", "777777", "123456", "234567", "987654", "543210").forEach {
            assertEquals("PIN $it", Pin.Problem.TOO_SIMPLE, Pin.checkNew(it))
        }
    }

    @Test
    fun `PIN nuevo con largo incorrecto`() {
        assertEquals(Pin.Problem.WRONG_LENGTH, Pin.checkNew("4829"))
        assertEquals(Pin.Problem.WRONG_LENGTH, Pin.checkNew("48 915"))
    }
}
