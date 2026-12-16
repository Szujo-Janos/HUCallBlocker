package hu.szujo.hucallblocker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Csak szűrési szabályok és mentett profilok; a napló és az aktív állapot nem kerül a fájlba. */
internal object LocalRuleBackup {
    const val MAX_BYTES = 131072
    val slots = listOf("Normál", "Szigorú", "Utazás", "Egyéni")
    private const val FILE = "saved_profiles"
    private const val KEY = "profiles"

    data class Backup(val rules: RuleSnapshot, val profiles: Map<String, RuleSnapshot>)

    private fun encodeRules(rules: RuleSnapshot): JSONObject = JSONObject()
        .put("allowContacts", rules.allowContacts)
        .put("countries", JSONArray(rules.countries.sorted()))
        .put("allowed", JSONArray(rules.allowed.sorted()))
        .put("blocked", JSONArray(rules.blocked.sorted()))

    private fun readSet(obj: JSONObject, key: String, limit: Int): Set<String> {
        val array = obj.getJSONArray(key)
        require(array.length() <= limit)
        val values = (0 until array.length()).map {
            val value = array.get(it)
            require(value is String && value.length <= 32)
            value
        }
        require(values.toSet().size == values.size)
        return values.toSet()
    }

    private fun decodeRules(obj: JSONObject): RuleSnapshot {
        val contacts = obj.get("allowContacts")
        require(contacts is Boolean)
        return RuleSnapshot(contacts, readSet(obj, "countries", 300),
            readSet(obj, "allowed", 250), readSet(obj, "blocked", 250)).also {
            require(it.isValid())
        }
    }

    private fun encodeProfiles(profiles: Map<String, RuleSnapshot>): JSONObject =
        JSONObject().also { obj ->
            profiles.forEach { (key, rules) ->
                require(key in slots && rules.isValid())
                obj.put(key, encodeRules(rules))
            }
        }

    private fun decodeProfiles(obj: JSONObject): Map<String, RuleSnapshot> {
        require(obj.length() <= slots.size)
        return obj.keys().asSequence().associateWith { key ->
            require(key in slots)
            decodeRules(obj.getJSONObject(key))
        }
    }

    fun profiles(context: Context): Map<String, RuleSnapshot> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return runCatching { decodeProfiles(JSONObject(prefs.getString(KEY, "{}") ?: "{}")) }
            .getOrDefault(emptyMap())
    }

    private fun writeProfiles(context: Context, profiles: Map<String, RuleSnapshot>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY, encodeProfiles(profiles).toString()).apply()
    }

    @Synchronized
    fun saveProfile(context: Context, slot: String) {
        require(slot in slots)
        writeProfiles(context, profiles(context) + (slot to SettingsStore.snapshot(context)))
    }

    @Synchronized
    fun deleteProfile(context: Context, slot: String) {
        writeProfiles(context, profiles(context) - slot)
    }

    fun encode(context: Context): String = JSONObject()
        .put("format", "HUCallBlocker-rules")
        .put("version", 2)
        .put("rules", encodeRules(SettingsStore.snapshot(context)))
        .put("profiles", encodeProfiles(profiles(context)))
        .toString(2)

    fun decode(text: String): Backup {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
        val obj = JSONObject(text)
        val version = obj.get("version")
        require(obj.getString("format") == "HUCallBlocker-rules" && version is Int && version in 1..2)
        return Backup(decodeRules(obj.getJSONObject("rules")), decodeProfiles(obj.getJSONObject("profiles")))
    }

    /** A teljes fájlt ellenőrizzük, mielőtt bármilyen szabályt felülírunk. */
    @Synchronized
    fun restore(context: Context, backup: Backup) {
        require(backup.rules.isValid())
        encodeProfiles(backup.profiles)
        SettingsStore.restoreRules(context, backup.rules)
        writeProfiles(context, backup.profiles)
    }
}
