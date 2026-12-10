package com.spiksticker.app.ads

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.spiksticker.app.R

/** Versão com anúncios: banner do AdMob (IDs de teste por enquanto, ver res/values/strings.xml). */
object Ads {
    fun init(context: Context) {
        MobileAds.initialize(context) {}
    }

    @Composable
    fun Banner() {
        val unitId = LocalContext.current.getString(R.string.admob_banner_id)
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = unitId
                    loadAd(AdRequest.Builder().build())
                }
            },
        )
    }
}
