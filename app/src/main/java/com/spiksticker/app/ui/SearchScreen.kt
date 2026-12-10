package com.spiksticker.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.spiksticker.app.ads.Ads
import com.spiksticker.app.data.CatalogClient
import com.spiksticker.core.Sound
import kotlinx.coroutines.launch

/** Tela inicial: buscar no catálogo de memes ou escolher um áudio do celular. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onPick: (uri: String, title: String, catalogId: String?) -> Unit) {
    val client = remember { CatalogClient() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var region by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Sound>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPick(uri.toString(), "Áudio do celular", null)
    }

    fun search() {
        loading = true; error = null
        scope.launch {
            runCatching { client.search(query.trim(), region) }
                .onSuccess { results = it; if (it.isEmpty()) error = "Nada encontrado." }
                .onFailure { error = "Não consegui falar com o catálogo: ${it.message}" }
            loading = false
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("SpikSticker") }) },
        bottomBar = { Ads.Banner() },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize()) {
            Button(onClick = { pickAudio.launch(arrayOf("audio/*", "video/*")) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AudioFile, null); Spacer(Modifier.width(8.dp)); Text("Usar áudio do celular")
            }
            Spacer(Modifier.padding(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar meme (ex.: tá pegando fogo)") },
                singleLine = true,
                trailingIcon = { Icon(Icons.Default.Search, "Buscar", Modifier.clickable { search() }) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Todos", "br" to "Brasil", "us" to "EUA").forEach { (code, label) ->
                    FilterChip(selected = region == code, onClick = { region = code }, label = { Text(label) })
                }
            }
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(16.dp))
            error?.let { Text(it, Modifier.padding(vertical = 8.dp)) }
            LazyColumn {
                items(results, key = { it.id }) { s ->
                    ListItem(
                        headlineContent = { Text(s.title) },
                        supportingContent = {
                            Text(listOfNotNull(s.source, s.durationSec?.let { "%.1f s".format(it) }, s.license.takeIf { it != "unknown" }).joinToString(" · "))
                        },
                        modifier = Modifier.clickable { onPick(s.audioUrl, s.title, s.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
