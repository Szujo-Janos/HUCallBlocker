package hu.szujo.hucallblocker

internal object PauseRules {
    val durations = setOf(15, 60, 240, 1440)
    fun isEnabled(enabled: Boolean, until: Long, now: Long): Boolean =
        enabled && until <= now
}
