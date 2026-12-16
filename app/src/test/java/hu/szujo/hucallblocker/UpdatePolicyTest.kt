package hu.szujo.hucallblocker

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatePolicyTest {
    @Test fun remoteBlocksWhenPlayDoesNotSeeUpdate() {
        assertEquals(39, requiredVersion(38, 39, 0))
    }
    @Test fun playCanRequireNewerBuild() {
        assertEquals(40, requiredVersion(38, 38, 40))
    }
    @Test fun currentVersionIsAllowed() {
        assertEquals(0, requiredVersion(39, 39, 0))
    }
    @Test fun rollbackReleasesRemoteBlock() {
        assertEquals(0, requiredVersion(38, 38, 0))
    }
    @Test fun cachedMinimumSurvivesUnavailablePlay() {
        assertEquals(39, requiredVersion(38, 39, 0))
    }
}
