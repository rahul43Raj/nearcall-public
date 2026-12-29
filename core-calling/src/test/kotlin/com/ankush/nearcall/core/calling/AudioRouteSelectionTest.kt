package com.ankush.nearcall.core.calling

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioRouteSelectionTest {
    @Test
    fun `bluetooth mac address masking never exposes full address`() {
        assertEquals("••:••:4A:2F", BluetoothAudioRouter.maskAddress("AA:BB:CC:11:4A:2F"))
        assertEquals("Accessory", BluetoothAudioRouter.maskAddress(null))
    }
}
