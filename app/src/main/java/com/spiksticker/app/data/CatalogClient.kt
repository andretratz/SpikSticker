package com.spiksticker.app.data

import android.content.Context
import com.spiksticker.app.BuildConfig
import com.spiksticker.core.LocalCatalog
import com.spiksticker.core.SearchResponse
import com.spiksticker.core.Sound
import com.spiksticker.core.SourcePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Busca sons. Usa o servidor do catálogo (pasta backend/) quando CATALOG_URL está configurado
 * e responde; senão busca na cópia embutida em assets/catalog.json.
 */
class CatalogClient(
    context: Context,
    private val baseUrl: String = BuildConfig.CATALOG_URL,
    private val policy: SourcePolicy = SourcePolicy(BuildConfig.COMMERCIAL_USE),
) {
    private val app = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = app.getSharedPreferences("catalogo", Context.MODE_PRIVATE)

    private val local: LocalCatalog by lazy {
        val text = app.assets.open("catalog.json").bufferedReader().use { it.readText() }
        LocalCatalog(json.decodeFromString<SearchResponse>(text).items)
    }

    private val hidden: Set<String> get() = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()

    suspend fun search(query: String, region: String? = null, limit: Int = 50): List<Sound> =
        withContext(Dispatchers.IO) {
            val remote = if (baseUrl.isBlank()) null else runCatching { searchRemote(query, region, limit) }.getOrNull()
            val items = remote ?: local.search(query, region, limit, hidden)
            policy.filter(items).filter { it.id !in hidden }
        }

    /** Denúncia: esconde o som neste celular na hora e avisa o servidor, se houver um. */
    suspend fun report(soundId: String, reason: String) = withContext(Dispatchers.IO) {
        prefs.edit().putStringSet(KEY_HIDDEN, hidden + soundId).apply()
        if (baseUrl.isNotBlank()) runCatching { postReport(soundId, reason) }
        Unit
    }

    private fun searchRemote(query: String, region: String?, limit: Int): List<Sound> {
        val params = buildString {
            append("q=").append(enc(query))
            append("&use=").append(policy.queryFlag)
            append("&limit=").append(limit)
            if (region != null) append("&region=").append(enc(region))
        }
        val conn = URL("$baseUrl/search?$params").openConnection() as HttpURLConnection
        conn.connectTimeout = 4_000
        conn.readTimeout = 8_000
        try {
            check(conn.responseCode in 200..299) { "Catálogo respondeu ${conn.responseCode}" }
            return json.decodeFromString<SearchResponse>(conn.inputStream.bufferedReader().readText()).items
        } finally {
            conn.disconnect()
        }
    }

    private fun postReport(soundId: String, reason: String) {
        val conn = URL("$baseUrl/report").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 4_000
            conn.setRequestProperty("Content-Type", "application/json")
            val payload = """{"sound_id":${JsonPrimitive(soundId)},"reason":${JsonPrimitive(reason)}}"""
            conn.outputStream.use { it.write(payload.toByteArray()) }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private companion object {
        const val KEY_HIDDEN = "ocultos"
    }
}
