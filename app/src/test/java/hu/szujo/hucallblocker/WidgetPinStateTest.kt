package hu.szujo.hucallblocker

import org.junit.Assert.*
import org.junit.Test

class WidgetPinStateTest {
    @Test fun noTransientOrPreviouslyPlacedBindingIsReportedAsNew() {
        val old = intArrayOf(8)
        assertFalse(stableNewBinding(old, intArrayOf(8, 11), intArrayOf(8)))
        assertFalse(stableNewBinding(old, intArrayOf(11), intArrayOf(12)))
        assertFalse(stableNewBinding(old, old, old))
        assertFalse(stableNewBinding(old, intArrayOf(0), intArrayOf(0)))
        assertTrue(stableNewBinding(old, intArrayOf(8, 11), intArrayOf(11, 8)))
    }

    @Test fun missingOrBrokenQueriesAreNotProof() {
        val id = intArrayOf(33)
        assertFalse(stableNewBinding(null, id, id))
        assertFalse(stableNewBinding(intArrayOf(), null, id))
        assertFalse(stableNewBinding(intArrayOf(), id, null))
    }

    @Test fun approvalAndBindingMustBothArrive() {
        assertEquals(PinState.SENT, pinState(true, false, 200))
        assertEquals(PinState.SENT, pinState(false, true, 6000))
        assertEquals(PinState.CONFIRMED, pinState(true, true, 3000))
        assertEquals(PinState.REGISTERED, pinState(false, true, 8000))
        assertEquals(PinState.NOT_FOUND, pinState(true, false, 10000))
        assertEquals(PinState.NO_REPLY, pinState(false, false, 8000))
    }

    @Test fun oldDevicesAndHuaweiStartInCompatibilityMode() {
        assertTrue(preferSimpleWidgets(29, "HUAWEI"))
        assertTrue(preferSimpleWidgets(30, "other"))
        assertTrue(preferSimpleWidgets(31, "Huawei"))
        assertFalse(preferSimpleWidgets(36, "Google"))
    }
}
