package hu.szujo.hucallblocker

import org.junit.Assert.*
import org.junit.Test

class ProfilePresetsTest {
    private val current = RuleSnapshot(false, setOf("DE"), setOf("+36301234567"), setOf("+4915112345678"))

    @Test fun normalEnablesContactExceptionWithoutLosingCountries() {
        val result = ProfilePresets.build(ProfilePresets.Mode.NORMAL, current)
        assertTrue(result.allowContacts)
        assertEquals(current.countries, result.countries)
        assertEquals(current.allowed, result.allowed)
        assertEquals(current.blocked, result.blocked)
    }

    @Test fun strictPreservesExplicitRules() {
        val result = ProfilePresets.build(ProfilePresets.Mode.STRICT, current.copy(allowContacts = true))
        assertFalse(result.allowContacts)
        assertTrue(result.countries.isEmpty())
        assertEquals(current.allowed, result.allowed)
        assertEquals(current.blocked, result.blocked)
    }

    @Test fun travelAddsOnlySelectedCountries() {
        val result = ProfilePresets.build(ProfilePresets.Mode.TRAVEL, current, setOf("RS", "AT"))
        assertTrue(result.allowContacts)
        assertEquals(setOf("DE", "RS", "AT"), result.countries)
        assertEquals(current.allowed, result.allowed)
        assertEquals(current.blocked, result.blocked)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidTravelCountryRejected() {
        ProfilePresets.build(ProfilePresets.Mode.TRAVEL, current, setOf("XX"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyTravelSelectionRejected() {
        ProfilePresets.build(ProfilePresets.Mode.TRAVEL, current)
    }
}
