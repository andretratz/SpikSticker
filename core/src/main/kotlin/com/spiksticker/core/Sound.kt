package com.spiksticker.core

import kotlinx.serialization.Serializable

/** Um som do catálogo. O catálogo guarda só metadados e o link de origem, nunca o arquivo. */
@Serializable
data class Sound(
    val id: String,
    val title: String,
    val source: String,
    /** Página do som no site de origem (para crédito e denúncia). */
    val pageUrl: String,
    /** Link direto do áudio na origem; o app baixa no aparelho, na hora de usar. */
    val audioUrl: String,
    val durationSec: Double? = null,
    /** "br", "us" ou null quando não se sabe. */
    val region: String? = null,
    val tags: List<String> = emptyList(),
    /** Licença declarada pela origem, ex.: "cc0", "cc-by", "unknown". */
    val license: String = "unknown",
    val author: String? = null,
)

@Serializable
data class SearchResponse(val items: List<Sound>, val total: Int)
