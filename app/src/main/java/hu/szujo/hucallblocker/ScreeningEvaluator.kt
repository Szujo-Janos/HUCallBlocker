package hu.szujo.hucallblocker

import android.content.Context

/** Az előnézet és az éles szolgáltatás ugyanazt a döntési utat használja. */
internal object ScreeningEvaluator {
    data class Result(val decision: CallRules.Decision, val region: String?)

    fun evaluate(context: Context, number: String?): Result {
        if (!SettingsStore.enabled(context)) return Result(CallRules.Decision(false), null)
        val rules = SettingsStore.snapshot(context)
        val allowed = rules.allowed
        val blocked = rules.blocked
        val region = CountryDialing.region(number)
        val normalized = NumberRules.normalize(number)
        val foreign = ForeignNumberClassifier.classify(number) ==
            ForeignNumberClassifier.Classification.FOREIGN
        val allowContacts = rules.allowContacts
        // Névjegykeresés csak akkor szükséges, ha nélküle tényleg blokkolnánk.
        val initial = CallRules.decide(number, true, false, allowContacts,
            rules.countries, allowed, blocked, region)
        val checkContact = foreign && allowContacts &&
            initial.reason == CallRules.Reason.FOREIGN &&
            (normalized == null || (normalized !in blocked && normalized !in allowed)) &&
            ContactChecker.hasPermission(context) && !number.isNullOrBlank()
        val saved = checkContact && ContactChecker.isSaved(context, number!!)
        return Result(if (saved) CallRules.Decision(false) else initial, region)
    }
}
