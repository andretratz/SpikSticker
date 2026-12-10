package com.spiksticker.core

/** Limites das figurinhas do WhatsApp (repositório oficial WhatsApp/stickers). */
object StickerSpec {
    const val SIZE_PX = 512
    const val STATIC_MAX_BYTES = 100 * 1024
    const val ANIMATED_MAX_BYTES = 500 * 1024
    const val TRAY_SIZE_PX = 96
    const val TRAY_MAX_BYTES = 50 * 1024

    /** Encaixa uma imagem w×h dentro de 512×512 mantendo proporção. Retorna (largura, altura). */
    fun fit(w: Int, h: Int, box: Int = SIZE_PX): Pair<Int, Int> {
        require(w > 0 && h > 0)
        return if (w >= h) box to maxOf(1, (h.toLong() * box / w).toInt())
        else maxOf(1, (w.toLong() * box / h).toInt()) to box
    }
}
