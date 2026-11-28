package bd.vidmax.app.ui.search

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType
import bd.vidmax.app.data.model.SourceSearchResult
import bd.vidmax.app.data.repository.SearchRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val selectedType: MediaType = MediaType.ALL,
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val items: List<MediaItem> = emptyList(),
    val sources: List<SourceSearchResult> = emptyList(),
    val error: String? = null
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("vidmax_settings", Context.MODE_PRIVATE)
    private val repository = SearchRepository {
        prefs.getString("own_catalog_url", "").orEmpty()
    }
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    fun updateQuery(value: String) {
        _state.value = _state.value.copy(query = value)
    }

    fun selectType(type: MediaType) {
        _state.value = _state.value.copy(selectedType = type)
        if (_state.value.hasSearched && _state.value.query.isNotBlank()) search()
    }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isBlank()) {
            _state.value = _state.value.copy(error = "Enter a song or video name to search.")
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, hasSearched = true, error = null, items = emptyList(), sources = emptyList())
            runCatching { repository.search(query, _state.value.selectedType) }
                .onSuccess { (items, sources) ->
                    _state.value = _state.value.copy(isLoading = false, items = items, sources = sources)
                }
                .onFailure {
                    _state.value = _state.value.copy(isLoading = false, error = it.message ?: "Search failed.")
                }
        }
    }
}
