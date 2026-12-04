package bd.vidmax.app.data.source

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

internal object HttpJson {
    fun get(url: String): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "VidMaxBD/1.3 Android")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code from source")
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    fun safeHttps(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            val uri = URI(value)
            value.takeIf {
                uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank() && uri.rawUserInfo == null
            }
        }.getOrNull()
    }
}
