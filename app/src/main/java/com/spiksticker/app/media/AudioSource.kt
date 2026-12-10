package com.spiksticker.app.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Traz um áudio (do celular ou de um link do catálogo) para um arquivo temporário do app. */
object AudioSource {
    private const val MAX_BYTES = 20L * 1024 * 1024

    data class Loaded(val file: File, val durationMs: Long)

    suspend fun load(context: Context, uri: Uri): Loaded = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "audio").apply { mkdirs() }
        val out = File(dir, "src_${System.currentTimeMillis()}")
        when (uri.scheme) {
            "http", "https" -> download(uri.toString(), out)
            else -> context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Não consegui abrir o arquivo." }
                out.outputStream().use { input.copyTo(it) }
            }
        }
        Loaded(out, durationOf(out))
    }

    private fun download(url: String, out: File) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("User-Agent", "SpikSticker/0.1 (Android)")
        try {
            check(conn.responseCode in 200..299) { "Download falhou (${conn.responseCode})" }
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        check(total <= MAX_BYTES) { "Áudio grande demais (máx. 20 MB)." }
                        output.write(buf, 0, n)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    fun durationOf(file: File): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: error("Não consegui ler a duração do áudio.")
        } finally {
            r.release()
        }
    }
}
