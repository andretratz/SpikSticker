package com.spiksticker.core

import java.text.Normalizer

/** Busca no catálogo embutido no app (usado quando não há servidor ou ele não responde). */
class LocalCatalog(private val sounds: List<Sound>) {

    fun search(query: String, region: String? = null, limit: Int = 50, hidden: Set<String> = emptySet()): List<Sound> {
        val words = normalize(query).split(' ').filter { it.isNotBlank() }
        return sounds.asSequence()
            .filter { it.id !in hidden }
            .filter { region == null || it.region == region }
            .filter { s ->
                val text = normalize(s.title + " " + s.tags.joinToString(" "))
                val tokens = text.split(' ')
                words.all { w -> tokens.any { it.startsWith(w) } }
            }
            .take(limit)
            .toList()
    }

    companion object {
        private val MARKS = Regex("\\p{Mn}+")
        private val NON_ALNUM = Regex("[^a-z0-9]+")

        fun normalize(s: String): String =
            MARKS.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "")
                .replace(NON_ALNUM, " ").trim()
    }
}
