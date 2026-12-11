@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.spiksticker.app.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.spiksticker.app.ads.Ads
import com.spiksticker.core.Trim

/** Corte do trecho, escolha da imagem e geração dos arquivos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(audioUri: Uri, title: String, catalogSoundId: String?, onBack: () -> Unit) {
    val vm: EditorViewModel = viewModel()
    LaunchedEffect(audioUri) { vm.load(audioUri) }
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { vm.setImage(it) }
    val thumb = remember(s.image) {
        s.image?.let { u -> context.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
        bottomBar = { Ads.Banner() },
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (s.loading) { CircularProgressIndicator(); Text("Carregando o áudio…"); return@Column }
            val file = s.file
            if (file == null) { Text(s.error ?: "Erro."); return@Column }

            Text("Trecho: ${Trim.format(s.range.startMs)} até ${Trim.format(s.range.endMs)} (${Trim.format(s.range.durationMs)})")
            RangeSlider(
                value = s.range.startMs.toFloat()..s.range.endMs.toFloat(),
                onValueChange = { vm.setRange(it.start.toLong(), it.endInclusive.toLong()) },
                valueRange = 0f..s.totalMs.toFloat(),
            )
            if (s.range.overRecommended) {
                Text(
                    "Acima de ${Trim.format(Trim.RECOMMENDED_MAX_MS)} o WhatsApp pode cortar o som.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedButton(onClick = {
                player.setMediaItem(
                    MediaItem.Builder().setUri(Uri.fromFile(file)).setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(s.range.startMs).setEndPositionMs(s.range.endMs).build(),
                    ).build(),
                )
                player.prepare(); player.play()
            }) { Text("▶ Ouvir o trecho") }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(if (s.image == null) "Escolher imagem" else "Trocar imagem") }
                thumb?.let { Image(it.asImageBitmap(), null, Modifier.size(64.dp)) }
            }

            Button(onClick = { vm.generate(title) }, enabled = !s.working, modifier = Modifier.fillMaxWidth()) {
                Text(if (s.working) "Gerando…" else "Gerar figurinha")
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            s.result?.let {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pronto! Salvei na galeria (pasta SpikSticker):", style = MaterialTheme.typography.titleSmall)
                        Text("• Vídeo com som (MP4)\n• Trecho de áudio (M4A)\n• Figurinha sem som (WebP)")
                        Text(
                            "No WhatsApp: abra uma conversa › figurinhas › Criar › escolha o vídeo › " +
                                "botão de som › Som original › enviar.",
                        )
                        Button(onClick = {
                            context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ?.let(context::startActivity)
                        }) { Text("Abrir o WhatsApp") }
                    }
                }
            }

            if (catalogSoundId != null) {
                TextButton(onClick = { vm.report(catalogSoundId) }, enabled = !s.reported) {
                    Text(if (s.reported) "Denúncia registrada, o som foi escondido" else "Denunciar este som")
                }
            }
        }
    }
}
