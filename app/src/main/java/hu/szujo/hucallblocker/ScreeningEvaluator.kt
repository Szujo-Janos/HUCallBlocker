package hu.szujo.hucallblocker

import android.content.Context

/** Az előnézet és az éles szolgáltatás ugyanazt a döntési utat használja. */
internal object ScreeningEvaluator {
    data class Result(val decision: CallRules.Decision, val region: String?)

    fun evaluate(context: Context, number: String?): Result {
        if (!SettingsStore.enabled(context)) return Result(CallRules.Decision(false), null)
        val allowed = SettingsStore.allowedNumbers(context)
        val blocked = SettingsStore.blockedNumbers(context)
        val region = CountryDialing.region(number)
        val normalized = NumberRules.normalize(number)
        val foreign = ForeignNumberClassifier.classify(number) ==
            ForeignNumberClassifier.Classification.FOREIGN
        val allowContacts = SettingsStore.allowContacts(context)
        val checkContact = foreign && allowContacts &&
            (normalized == null || (normalized !in blocked && normalized !in allowed)) &&
            ContactChecker.hasPermission(context) && !number.isNullOrBlank()
        val saved = checkContact && ContactChecker.isSaved(context, number!!)
        return Result(CallRules.decide(number, true, saved, allowContacts,
            SettingsStore.allowedCountries(context), allowed, blocked, region), region)
    }
}
