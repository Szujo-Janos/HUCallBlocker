package hu.szujo.hucallblocker

import org.junit.Assert.*
import org.junit.Test

class RuleSnapshotTest {
    private val good = RuleSnapshot(true, setOf("DE"), setOf("+36301234567"), setOf("+4915112345678"))
    @Test fun validRulesAccepted() { assertTrue(good.isValid()) }
    @Test fun conflictsRejected() { assertFalse(good.copy(blocked = good.allowed).isValid()) }
    @Test fun malformedRulesRejected() {
        assertFalse(good.copy(allowed = setOf("06301234567")).isValid())
        assertFalse(good.copy(countries = setOf("XX")).isValid())
    }
    @Test fun ruleLimitEnforced() {
        assertFalse(good.copy(allowed = (1..251).map { "+3630123" + it.toString().padStart(4, '0') }.toSet()).isValid())
    }
}
