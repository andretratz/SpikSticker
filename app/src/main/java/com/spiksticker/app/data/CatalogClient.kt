package com.spiksticker.app.data

import com.spiksticker.app.BuildConfig
import com.spiksticker.core.SearchResponse
import com.spiksticker.core.Sound
import com.spiksticker.core.SourcePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Conversa com o backend do catálogo (pasta backend/). */
class CatalogClient(
    private val baseUrl: String = BuildConfig.CATALOG_URL,
    private val policy: SourcePolicy = SourcePolicy(BuildConfig.COMMERCIAL_USE),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun search(query: String, region: String? = null, limit: Int = 50): List<Sound> =
        withContext(Dispatchers.IO) {
            val params = buildString {
                append("q=").append(enc(query))
                append("&use=").append(policy.queryFlag)
                append("&limit=").append(limit)
                if (region != null) append("&region=").append(enc(region))
            }
            val body = get("$baseUrl/search?$params")
            // O backend já filtra; o app filtra de novo por garantia.
            policy.filter(json.decodeFromString<SearchResponse>(body).items)
        }

    /** Denúncia de som (direito autoral, conteúdo ofensivo etc.). */
    suspend fun report(soundId: String, reason: String) = withContext(Dispatchers.IO) {
        val conn = URL("$baseUrl/report").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            val payload = """{"sound_id":${q(soundId)},"reason":${q(reason)}}"""
            conn.outputStream.use { it.write(payload.toByteArray()) }
            check(conn.responseCode in 200..299) { "Falha ao denunciar (${conn.responseCode})" }
        } finally {
            conn.disconnect()
        }
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        try {
            check(conn.responseCode in 200..299) { "Catálogo respondeu ${conn.responseCode}" }
            return conn.inputStream.bufferedReader().readText()
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun q(s: String) = kotlinx.serialization.json.JsonPrimitive(s).toString()
}
