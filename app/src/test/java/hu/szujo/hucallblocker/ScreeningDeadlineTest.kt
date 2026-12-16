package hu.szujo.hucallblocker

import org.junit.Assert.*
import org.junit.Test

class ScreeningDeadlineTest {
    private val block = CallRules.Decision(true, CallRules.Reason.FOREIGN)

    @Test fun timelyResultIsUsedExactlyOnce() {
        val gate = ScreeningDeadline(100)
        assertEquals(block, gate.finish(200, block))
        assertNull(gate.finish(300, block))
    }

    @Test fun lateResultPassesCall() {
        val gate = ScreeningDeadline(100)
        assertEquals(CallRules.Decision(false), gate.finish(3600, block))
        assertNull(gate.finish(3700, block))
    }

    @Test fun timeoutCannotBeOverriddenByLateBlock() {
        val gate = ScreeningDeadline(100)
        assertEquals(CallRules.Decision(false), gate.finish(3600, CallRules.Decision(false)))
        assertNull(gate.finish(4000, block))
    }
}
