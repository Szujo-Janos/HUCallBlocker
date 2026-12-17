package hu.szujo.hucallblocker

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId

/** Helyben tárolt napló, legfeljebb 100 bejegyzéssel. Régi rekordok is olvashatók. */
internal object BlockedCallStore {
    private const val FILE = "blocked_calls"
    private const val KEY = "entries"
    private const val KEY_TOTAL = "total_v23"
    private const val KEY_DAYS = "days_v23"
    private const val KEY_ALLOWED_COUNT = "allowed_count_v35"
    private const val MAX_ENTRIES = 100

    data class Entry(
        val number: String,
        val timestamp: Long,
        val countryIso: String? = null,
        val reason: String = "Külföldi szám"
    )

    @Synchronized
    fun add(context: Context, number: String, countryIso: String?, reason: String) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val previous = runCatching { JSONArray(prefs.getString(KEY, "[]")) }
            .getOrDefault(JSONArray())
        val now = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val days = readDays(context, previous)
        val key = today.toString()
        days.put(key, days.optLong(key) + 1L)
        val retainedDays = JSONObject()
        val cutoff = today.minusDays(62)
        for (day in days.keys()) {
            val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: continue
            if (!date.isBefore(cutoff) && !date.isAfter(today)) retainedDays.put(day, days.optLong(day))
        }
        val total = prefs.getLong(KEY_TOTAL, previous.length().toLong()) + 1L
        val item = JSONObject()
            .put("number", number)
            .put("time", now)
            .put("reason", reason)
        if (countryIso != null) item.put("country", countryIso)
        val next = JSONArray().put(item)
        for (i in 0 until minOf(previous.length(), MAX_ENTRIES - 1)) {
            previous.optJSONObject(i)?.let { next.put(it) }
        }
        prefs.edit().putString(KEY, next.toString())
            .putLong(KEY_TOTAL, total).putString(KEY_DAYS, retainedDays.toString()).apply()
    }

    // Only real incoming calls successfully answered by the screening service.
    @Synchronized
    fun recordAllowed(context: Context) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_ALLOWED_COUNT, prefs.getLong(KEY_ALLOWED_COUNT, 0L) + 1L).apply()
    }

    data class WidgetCounts(val screened: Long, val blocked: Long)

    @Synchronized
    fun widgetCounts(context: Context): WidgetCounts {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val blocked = if (prefs.contains(KEY_TOTAL)) prefs.getLong(KEY_TOTAL, 0L)
            else read(context).size.toLong()
        return WidgetCounts(blocked + prefs.getLong(KEY_ALLOWED_COUNT, 0L), blocked)
    }

    fun read(context: Context): List<Entry> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val records = runCatching { JSONArray(prefs.getString(KEY, "[]")) }
            .getOrDefault(JSONArray())
        return (0 until records.length()).mapNotNull { i ->
            val obj = records.optJSONObject(i) ?: return@mapNotNull null
            val number = obj.optString("number")
            val time = obj.optLong("time")
            if (number.isBlank() || time <= 0L) null else Entry(
                number = number,
                timestamp = time,
                countryIso = obj.optString("country").takeIf { it.isNotBlank() },
                reason = obj.optString("reason").takeIf { it.isNotBlank() } ?: "Külföldi szám"
            )
        }
    }

    data class Statistics(val total: Long = 0, val today: Long = 0,
        val month: Long = 0, val week: List<Pair<String, Long>> = emptyList())

    private fun readDays(context: Context, records: JSONArray): JSONObject {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DAYS, null)
        if (raw != null) return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val result = JSONObject()
        val zone = ZoneId.systemDefault()
        for (i in 0 until records.length()) {
            val time = records.optJSONObject(i)?.optLong("time") ?: continue
            if (time <= 0L) continue
            val day = Instant.ofEpochMilli(time).atZone(zone).toLocalDate().toString()
            result.put(day, result.optLong(day) + 1L)
        }
        return result
    }

    @Synchronized
    fun statistics(context: Context): Statistics {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val records = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        val days = readDays(context, records)
        val today = LocalDate.now()
        val monthStart = today.withDayOfMonth(1)
        var month = 0L
        for (key in days.keys()) {
            val date = runCatching { LocalDate.parse(key) }.getOrNull() ?: continue
            if (!date.isBefore(monthStart) && !date.isAfter(today)) month += days.optLong(key)
        }
        val week = (6 downTo 0).map {
            val date = today.minusDays(it.toLong())
            date.toString() to days.optLong(date.toString())
        }
        return Statistics(prefs.getLong(KEY_TOTAL, records.length().toLong()),
            days.optLong(today.toString()), month, week)
    }

    fun observe(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(listener)
    }

    fun stopObserving(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(listener)
    }

    @Synchronized
    fun clear(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY).remove(KEY_TOTAL).remove(KEY_DAYS).remove(KEY_ALLOWED_COUNT).apply()
    }
}
