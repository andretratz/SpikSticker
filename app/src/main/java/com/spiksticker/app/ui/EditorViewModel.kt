package com.spiksticker.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spiksticker.app.data.CatalogClient
import com.spiksticker.app.media.AudioSource
import com.spiksticker.app.media.StickerMaker
import com.spiksticker.core.Trim
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class EditorViewModel(app: Application) : AndroidViewModel(app) {

    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        val file: File? = null,
        val totalMs: Long = 0,
        val range: Trim.Range = Trim.Range(0, 0),
        val image: Uri? = null,
        val working: Boolean = false,
        val result: StickerMaker.Result? = null,
        val reported: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private var loadedUri: Uri? = null

    fun load(uri: Uri) {
        if (uri == loadedUri) return
        loadedUri = uri
        _state.value = State()
        viewModelScope.launch {
            runCatching { AudioSource.load(getApplication(), uri) }
                .onSuccess { l -> _state.update { it.copy(loading = false, file = l.file, totalMs = l.durationMs, range = Trim.initial(l.durationMs)) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = friendly(e)) } }
        }
    }

    private fun friendly(e: Throwable): String = when (e) {
        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException ->
            "Sem conexão para baixar o áudio. Confira a internet e tente de novo."
        is javax.net.ssl.SSLException, is java.security.cert.CertificateException ->
            "Não consegui uma conexão segura com o site do áudio. Tente outra rede."
        else -> e.message ?: "Erro ao carregar o áudio."
    }

    fun setRange(startMs: Long, endMs: Long) =
        _state.update { it.copy(range = Trim.clamp(startMs, endMs, it.totalMs), result = null) }

    fun setImage(uri: Uri?) = _state.update { it.copy(image = uri, result = null) }

    fun generate(title: String) {
        val s = _state.value
        val file = s.file ?: return
        _state.update { it.copy(working = true, error = null) }
        viewModelScope.launch {
            runCatching { StickerMaker(getApplication()).make(file, s.range, s.image, title) }
                .onSuccess { r -> _state.update { it.copy(working = false, result = r) } }
                .onFailure { e -> _state.update { it.copy(working = false, error = "Falha ao gerar: ${e.message}") } }
        }
    }

    fun report(soundId: String) {
        viewModelScope.launch {
            runCatching { CatalogClient(getApplication()).report(soundId, "denunciado pelo app") }
                .onSuccess { _state.update { it.copy(reported = true) } }
                .onFailure { e -> _state.update { it.copy(error = "Não consegui registrar a denúncia: ${e.message}") } }
        }
    }
}
