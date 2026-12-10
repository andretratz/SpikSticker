package com.spiksticker.core

/**
 * Decide quais fontes e licenças podem aparecer no app.
 *
 * Regra combinada com o Andre: enquanto o app não tiver anúncios (variante semAnuncios),
 * Freesound e Openverse entram sem filtro. Na variante comAnuncios o uso é comercial:
 * a API do Freesound só é grátis para uso não comercial, e no Openverse só passam
 * licenças que permitem uso comercial.
 */
class SourcePolicy(private val commercialUse: Boolean) {

    fun allows(sound: Sound): Boolean {
        if (!commercialUse) return true
        return when (sound.source) {
            FREESOUND -> false
            OPENVERSE -> sound.license.lowercase() in COMMERCIAL_LICENSES
            else -> true
        }
    }

    fun filter(sounds: List<Sound>): List<Sound> = sounds.filter(::allows)

    /** Parâmetro enviado ao backend para ele já filtrar na busca. */
    val queryFlag: String get() = if (commercialUse) "commercial" else "all"

    companion object {
        const val MYINSTANTS = "myinstants"
        const val FREESOUND = "freesound"
        const val OPENVERSE = "openverse"
        const val LOCAL = "local"

        val COMMERCIAL_LICENSES = setOf("cc0", "pdm", "by", "by-sa", "cc-by", "cc-by-sa")
    }
}
