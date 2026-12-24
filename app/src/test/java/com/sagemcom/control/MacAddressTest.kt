package com.sagemcom.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MacAddressTest {
    @Test
    fun normalizesValidUnicastAddress() {
        assertEquals("AA:BB:CC:DD:EE:FF", MacAddress.normalizeUnicast(" aa:bb:cc:dd:ee:ff "))
    }

    @Test
    fun allowsLocallyAdministeredUnicastAddress() {
        assertEquals("02:11:22:33:44:55", MacAddress.normalizeUnicast("02:11:22:33:44:55"))
    }

    @Test
    fun rejectsMulticastAddress() {
        assertNull(MacAddress.normalizeUnicast("01:00:5E:00:00:01"))
    }

    @Test
    fun rejectsBroadcastAddress() {
        assertNull(MacAddress.normalizeUnicast("FF:FF:FF:FF:FF:FF"))
    }

    @Test
    fun rejectsAllZeroAndMalformedAddresses() {
        assertNull(MacAddress.normalizeUnicast("00:00:00:00:00:00"))
        assertNull(MacAddress.normalizeUnicast("AA:BB:CC:DD:EE"))
        assertNull(MacAddress.normalizeUnicast("not-a-mac"))
    }
}
