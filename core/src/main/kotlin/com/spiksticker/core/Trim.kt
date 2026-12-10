package com.spiksticker.core

/** Regras do corte do áudio para a figurinha. */
object Trim {
    /**
     * Duração recomendada. Não é oficial: vem de testes da versão beta do WhatsApp
     * (5 s em figurinha feita de vídeo). O app avisa acima disso, mas não bloqueia.
     */
    const val RECOMMENDED_MAX_MS = 5_000L
    const val MIN_MS = 300L

    data class Range(val startMs: Long, val endMs: Long) {
        val durationMs: Long get() = endMs - startMs
        val overRecommended: Boolean get() = durationMs > RECOMMENDED_MAX_MS
    }

    /** Ajusta início e fim para caber no áudio e respeitar a duração mínima. */
    fun clamp(startMs: Long, endMs: Long, totalMs: Long): Range {
        require(totalMs > 0) { "áudio vazio" }
        var s = startMs.coerceIn(0, totalMs)
        var e = endMs.coerceIn(0, totalMs)
        if (e < s) { val t = s; s = e; e = t }
        if (e - s < MIN_MS) {
            e = (s + MIN_MS).coerceAtMost(totalMs)
            s = (e - MIN_MS).coerceAtLeast(0)
        }
        return Range(s, e)
    }

    /** Corte inicial sugerido: os primeiros segundos, até o recomendado. */
    fun initial(totalMs: Long): Range = clamp(0, minOf(totalMs, RECOMMENDED_MAX_MS), totalMs)

    fun format(ms: Long): String {
        val s = ms / 1000.0
        return String.format(java.util.Locale.ROOT, "%.1f s", s)
    }
}
