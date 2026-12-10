package com.spiksticker.app.ads

import android.content.Context
import androidx.compose.runtime.Composable

/** Versão sem anúncios: tudo aqui não faz nada. */
object Ads {
    fun init(context: Context) = Unit

    @Composable
    fun Banner() = Unit
}
