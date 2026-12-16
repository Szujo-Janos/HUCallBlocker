package hu.szujo.hucallblocker

import android.content.Context
import android.content.SharedPreferences

internal object SettingsStore {
    private const val FILE = "hucallblocker_preferences"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PAUSE_UNTIL = "pause_until"
    private const val KEY_ALLOW_CONTACTS = "allow_contacts"
    private const val KEY_COUNTRIES = "allowed_countries"
    private const val KEY_ALLOW_NUMBERS = "allowed_numbers"
    private const val KEY_BLOCK_NUMBERS = "blocked_numbers"
    private const val MAX_RULES = 250

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun observe(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }
    fun stopObserving(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun pauseUntil(context: Context): Long {
        val p = prefs(context)
        return p.getLong(KEY_PAUSE_UNTIL, 0L)
            .takeIf { p.getBoolean(KEY_ENABLED, true) && it > System.currentTimeMillis() } ?: 0L
    }

    fun enabled(context: Context): Boolean {
        val p = prefs(context)
        return PauseRules.isEnabled(p.getBoolean(KEY_ENABLED, true),
            p.getLong(KEY_PAUSE_UNTIL, 0L), System.currentTimeMillis())
    }

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).remove(KEY_PAUSE_UNTIL).apply()
        PauseAlarm.sync(context)
    }

    fun pause(context: Context, minutes: Int) {
        require(minutes in PauseRules.durations)
        val until = System.currentTimeMillis() + minutes * 60_000L
        prefs(context).edit().putBoolean(KEY_ENABLED, true).putLong(KEY_PAUSE_UNTIL, until).apply()
        PauseAlarm.sync(context)
    }

    @Synchronized
    fun snapshot(context: Context): RuleSnapshot = RuleSnapshot(
        allowContacts(context), allowedCountries(context), allowedNumbers(context), blockedNumbers(context))

    @Synchronized
    fun restoreRules(context: Context, rules: RuleSnapshot) {
        require(rules.isValid())
        prefs(context).edit()
            .putBoolean(KEY_ALLOW_CONTACTS, rules.allowContacts)
            .putStringSet(KEY_COUNTRIES, rules.countries)
            .putStringSet(KEY_ALLOW_NUMBERS, rules.allowed)
            .putStringSet(KEY_BLOCK_NUMBERS, rules.blocked)
            .apply()
    }

    /** A korábban mentett beállítások továbbra is érvényesek. */
    fun allowContacts(context: Context): Boolean = prefs(context).getBoolean(KEY_ALLOW_CONTACTS, true)
    @Synchronized
    fun setAllowContacts(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALLOW_CONTACTS, value).apply()
    }

    fun allowedCountries(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_COUNTRIES, emptySet())?.toSet() ?: emptySet()

    fun allowedNumbers(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_ALLOW_NUMBERS, emptySet())?.toSet() ?: emptySet()

    fun blockedNumbers(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_BLOCK_NUMBERS, emptySet())?.toSet() ?: emptySet()

    @Synchronized
    fun setCountryAllowed(context: Context, iso: String, allowed: Boolean) {
        if (!CountryDialing.isSupported(iso)) return
        val countries = allowedCountries(context).toMutableSet()
        if (allowed) countries.add(iso) else countries.remove(iso)
        prefs(context).edit().putStringSet(KEY_COUNTRIES, countries).apply()
    }

    /** Az új szabály felülírja ugyanannak a számnak az ellenkező listáját. */
    @Synchronized
    fun addNumber(context: Context, raw: String, allowed: Boolean): Boolean {
        val number = NumberRules.normalize(raw) ?: return false
        val allow = allowedNumbers(context).toMutableSet()
        val block = blockedNumbers(context).toMutableSet()
        val target = if (allowed) allow else block
        if (number !in target && target.size >= MAX_RULES) return false
        target.add(number)
        if (allowed) block.remove(number) else allow.remove(number)
        prefs(context).edit()
            .putStringSet(KEY_ALLOW_NUMBERS, allow)
            .putStringSet(KEY_BLOCK_NUMBERS, block)
            .apply()
        return true
    }

    @Synchronized
    fun removeNumber(context: Context, raw: String, allowed: Boolean) {
        val number = NumberRules.normalize(raw) ?: return
        val key = if (allowed) KEY_ALLOW_NUMBERS else KEY_BLOCK_NUMBERS
        val numbers = (if (allowed) allowedNumbers(context) else blockedNumbers(context)).toMutableSet()
        if (numbers.remove(number)) prefs(context).edit().putStringSet(key, numbers).apply()
    }
}
