package com.spiksticker.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.IntentCompat
import com.spiksticker.app.ads.Ads
import com.spiksticker.app.ui.EditorScreen
import com.spiksticker.app.ui.SearchScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ads.init(this)
        val shared = sharedAudio(intent)

        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF128C7E), secondary = Color(0xFF25D366))) {
                // Navegação simples: busca ou editor. O editor recebe o link do áudio e um título.
                var audio by rememberSaveable { mutableStateOf(shared?.toString()) }
                var title by rememberSaveable { mutableStateOf(if (shared != null) "Áudio compartilhado" else "") }
                var soundId by rememberSaveable { mutableStateOf<String?>(null) }

                val current = audio
                if (current == null) {
                    SearchScreen(onPick = { uri, t, id -> audio = uri; title = t; soundId = id })
                } else {
                    BackHandler { audio = null }
                    EditorScreen(
                        audioUri = Uri.parse(current),
                        title = title,
                        catalogSoundId = soundId,
                        onBack = { audio = null },
                    )
                }
            }
        }
    }

    private fun sharedAudio(intent: Intent?): Uri? =
        if (intent?.action == Intent.ACTION_SEND) IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) else null
}
