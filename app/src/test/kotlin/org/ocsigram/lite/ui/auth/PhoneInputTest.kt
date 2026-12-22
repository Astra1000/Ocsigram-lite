package org.ocsigram.lite.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneInputTest {
    @Test
    fun sanitizeKeepsOneLeadingPlus() {
        assertEquals("+380 (44) 123-45-67", sanitizePhone("+380 (44) 123-45-67"))
    }

    @Test
    fun normalizeProducesInternationalPhone() {
        assertEquals("+380441234567", normalizePhone("+380 (44) 123-45-67"))
    }

    @Test
    fun phoneValidityUsesDigitCount() {
        assertFalse(isPhoneValid("+12"))
        assertTrue(isPhoneValid("+380441234567"))
    }
}
