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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.spiksticker.app.ads.Ads
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** Tela inicial: buscar no catálogo de memes ou escolher um áudio do celular. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onPick: (uri: String, title: String, catalogId: String?) -> Unit) {
    val vm: SearchViewModel = viewModel()
    val st by vm.state.collectAsStateWithLifecycle()

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPick(uri.toString(), "Áudio do celular", null)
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
                value = st.query,
                onValueChange = vm::setQuery,
                label = { Text("Buscar meme (ex.: tá pegando fogo)") },
                singleLine = true,
                trailingIcon = { Icon(Icons.Default.Search, "Buscar", Modifier.clickable { vm.search() }) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.search() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Todos", "br" to "Brasil", "us" to "EUA").forEach { (code, label) ->
                    FilterChip(selected = st.region == code, onClick = { vm.setRegion(code); if (st.query.isNotBlank() || st.results.isNotEmpty()) vm.search() }, label = { Text(label) })
                }
            }
            if (st.loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(16.dp))
            st.error?.let { Text(it, Modifier.padding(vertical = 8.dp)) }
            LazyColumn {
                items(st.results, key = { it.id }) { s ->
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
