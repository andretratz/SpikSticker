package com.spiksticker.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spiksticker.app.data.CatalogClient
import com.spiksticker.core.Sound
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Guarda a busca fora da tela, para os resultados continuarem lá ao voltar do editor. */
class SearchViewModel(app: Application) : AndroidViewModel(app) {
    data class State(
        val query: String = "",
        val region: String? = null,
        val results: List<Sound> = emptyList(),
        val loading: Boolean = false,
        val error: String? = null,
    )

    private val client = CatalogClient(app)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    // Mostra a lista de memes logo ao abrir o app, sem precisar buscar.
    init { search() }

    fun setQuery(q: String) = _state.update { it.copy(query = q) }
    fun setRegion(r: String?) = _state.update { it.copy(region = r) }

    fun search() {
        val s = _state.value
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { client.search(s.query.trim(), s.region) }
                .onSuccess { list ->
                    _state.update { it.copy(loading = false, results = list, error = if (list.isEmpty()) "Nada encontrado." else null) }
                }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = "Erro na busca: ${e.message}") }
                }
        }
    }
}
