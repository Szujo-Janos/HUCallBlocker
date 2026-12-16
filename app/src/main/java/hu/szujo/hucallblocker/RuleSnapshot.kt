package hu.szujo.hucallblocker

internal data class RuleSnapshot(
    val allowContacts: Boolean,
    val countries: Set<String>,
    val allowed: Set<String>,
    val blocked: Set<String>
) {
    fun isValid(): Boolean =
        countries.size <= 300 && countries.all { CountryDialing.isSupported(it) } &&
        allowed.size <= 250 && blocked.size <= 250 &&
        allowed.intersect(blocked).isEmpty() &&
        (allowed + blocked).all { NumberRules.normalize(it) == it }
}
