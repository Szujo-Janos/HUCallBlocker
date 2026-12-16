package hu.szujo.hucallblocker

import org.junit.Assert.*
import org.junit.Test

class PauseRulesTest {
    @Test fun activeBeforeAndAfterPause() {
        assertTrue(PauseRules.isEnabled(true, 0, 100))
        assertFalse(PauseRules.isEnabled(true, 200, 199))
        assertTrue(PauseRules.isEnabled(true, 200, 200))
        assertTrue(PauseRules.isEnabled(true, 200, 201))
    }
    @Test fun manuallyDisabledNeverResumes() {
        assertFalse(PauseRules.isEnabled(false, 0, 100))
        assertFalse(PauseRules.isEnabled(false, 200, 201))
    }
    @Test fun durationsMatchUi() {
        assertEquals(setOf(15, 60, 240, 1440), PauseRules.durations)
    }
}
