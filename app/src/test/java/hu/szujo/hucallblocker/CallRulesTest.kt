package hu.szujo.hucallblocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRulesTest {
    private fun decide(
        number: String = "+447911123456",
        enabled: Boolean = true,
        saved: Boolean = false,
        contacts: Boolean = false,
        countries: Set<String> = emptySet(),
        allow: Set<String> = emptySet(),
        block: Set<String> = emptySet(),
        region: String? = "GB"
    ) = CallRules.decide(number, enabled, saved, contacts, countries, allow, block, region)

    @Test fun foreignNumbersBlockedByDefaultAndHungarianAllowed() {
        assertEquals(CallRules.Reason.FOREIGN, decide().reason)
        assertTrue(decide().block)
        assertFalse(decide(number = "+36301234567", region = "HU").block)
        assertFalse(decide(number = "06301234567", region = null).block)
    }

    @Test fun countryExceptionWorks() {
        assertFalse(decide(countries = setOf("GB")).block)
        assertTrue(decide(countries = setOf("DE")).block)
    }

    @Test fun countryExceptionUsesResolvedRegion() {
        val german = "+4915112345678"
        val germany = CountryDialing.region(german)
        assertEquals("DE", germany)
        assertFalse(decide(number = german, countries = setOf("DE"), region = germany).block)
        assertTrue(decide(number = german, countries = setOf("GB"), region = germany).block)
        val guernsey = "+441481256789"
        val gg = CountryDialing.region(guernsey)
        assertEquals("GG", gg)
        assertFalse(decide(number = guernsey, countries = setOf("GG"), region = gg).block)
        assertTrue(decide(number = guernsey, countries = setOf("GB"), region = gg).block)
        val global = "+80012345678"
        assertTrue(decide(number = global, countries = setOf("GB", "DE"),
            region = CountryDialing.region(global)).block)
        val ambiguous = "+10000000000"
        assertTrue(decide(number = ambiguous, countries = setOf("US", "CA"),
            region = CountryDialing.region(ambiguous)).block)
    }

    @Test fun savedContactExceptionRequiresToggle() {
        assertFalse(decide(saved = true, contacts = true).block)
        assertTrue(decide(saved = true, contacts = false).block)
    }

    @Test fun ownBlockWinsOverEveryExceptionIncludingHungarian() {
        val number = "+447911123456"
        assertEquals(
            CallRules.Reason.OWN_BLOCK,
            decide(saved = true, contacts = true, countries = setOf("GB"),
                allow = setOf(number), block = setOf(number)).reason
        )
        assertTrue(decide(number = "+36301234567", region = "HU",
            block = setOf("+36301234567")).block)
    }

    @Test fun ownAllowOverridesCountryBlocking() {
        assertFalse(decide(allow = setOf("+447911123456")).block)
    }

    @Test fun pausedFilterPassesEverything() {
        assertFalse(decide(enabled = false, block = setOf("+447911123456")).block)
    }

    @Test fun malformedForeignNumbersPassThrough() {
        for (number in listOf("+44x123456", "++49123456", "+1234567890123456")) {
            assertFalse(decide(number = number, region = null).block)
        }
    }

    @Test fun formattedExplicitRulesMatchCanonicalNumber() {
        assertTrue(decide(number = "00 49 (151) 12345678", region = "DE",
            block = setOf("+4915112345678")).block)
        assertFalse(decide(number = "+49 151 12345678", region = "DE",
            allow = setOf("+4915112345678")).block)
    }

    @Test fun nonInternationalNumbersAreOnlyBlockedWhenExplicit() {
        assertFalse(decide(number = "301234567", region = null).block)
        assertTrue(decide(number = "06301234567", region = null,
            block = setOf("+36301234567")).block)
    }
}
