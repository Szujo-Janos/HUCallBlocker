package hu.szujo.hucallblocker

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal data class UpdatePolicy(val minimum: Int, val latest: Int) {
    companion object {
        const val ENDPOINT = "https://szujo-janos.github.io/HUCallBlocker/update-policy.json"
        fun parse(raw: String): UpdatePolicy {
            val json = JSONObject(raw)
            require(json.getInt("schema") == 1)
            require(json.getString("package") == "hu.szujo.hucallblocker")
            val minimum = json.getInt("minimum")
            val latest = json.getInt("latest")
            require(minimum in 1..latest && latest <= 2100000000)
            return UpdatePolicy(minimum, latest)
        }
        fun fetch(): UpdatePolicy {
            val connection = URL(ENDPOINT).openConnection() as HttpsURLConnection
            try {
                connection.connectTimeout = 4000
                connection.readTimeout = 4000
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("Cache-Control", "no-cache")
                require(connection.responseCode == 200)
                val bytes = connection.inputStream.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        require(output.size() + n <= 8192)
                        output.write(buffer, 0, n)
                    }
                    output.toByteArray()
                }
                return parse(bytes.toString(Charsets.UTF_8))
            } finally { connection.disconnect() }
        }
    }
}

internal fun requiredVersion(installed: Int, minimum: Int, playAvailable: Int): Int =
    maxOf(minimum, playAvailable).takeIf { it > installed } ?: 0
