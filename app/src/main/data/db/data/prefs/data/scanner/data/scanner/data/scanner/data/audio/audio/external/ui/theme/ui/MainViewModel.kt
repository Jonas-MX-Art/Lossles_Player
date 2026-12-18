package com.audiopuro.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.audiopuro.app.audio.PlayerFacade
import com.audiopuro.app.audio.SessionAudioBus
import com.audiopuro.app.audio.ThreeBandFftAnalyzer
import com.audiopuro.app.data.LibraryRepo
import com.audiopuro.app.data.db.TrackEntity
import com.audiopuro.app.data.prefs.PreferencesStore
import com.audiopuro.app.external.ExternalLauncher
import com.audiopuro.app.ui.theme.OledPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    app: Application,
    private val repo: LibraryRepo,
    private val prefs: PreferencesStore
) : AndroidViewModel(app) {

    private val analyzer = ThreeBandFftAnalyzer(viewModelScope)
    private val player = PlayerFacade(app, viewModelScope) { uri ->
        viewModelScope.launch { prefs.saveLastTrackUri(uri) }
    }

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning = _scanning.asStateFlow()

    private var analyzerPermitted = false

    val palette = prefs.paletteFlow.stateIn(viewModelScope, SharingStarted.Eagerly, OledPalette.PURPLE)
    val externalPkg = prefs.externalPackageFlow.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val externalUrl = prefs.externalUrlFlow.stateIn(viewModelScope, SharingStarted.Eagerly, "https://bandcamp.com")

    val folders = repo.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTracks = repo.tracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTracks = combine(allTracks, _query) { list, q ->
        val term = q.trim().lowercase()
        if (term.isEmpty()) list
        else list.filter {
            it.title.lowercase().contains(term) ||
                it.artist.lowercase().contains(term) ||
                it.album.lowercase().contains(term) ||
                it.format.lowercase().contains(term)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transport = player.state
    val bands = analyzer.bands

    val currentTrack = combine(allTracks, transport, prefs.lastTrackUriFlow) { list, tr, last ->
        val active = tr.currentUri ?: last
        list.firstOrNull { it.uri == active } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        player.connect()
        viewModelScope.launch {
            combine(SessionAudioBus.sessionId, transport) { id, tr -> id to tr.isPlaying }
                .collect { (id, playing) -> analyzer.bind(id, analyzerPermitted, playing) }
        }
    }

    fun enableAnalyzer() {
        analyzerPermitted = true
        analyzer.bind(SessionAudioBus.sessionId.value, true, transport.value.isPlaying)
    }

    fun setQuery(text: String) { _query.value = text }

    fun addSafFolder(uri: Uri) = viewModelScope.launch {
        _scanning.value = true
        repo.addAndScan(uri)
        _scanning.value = false
    }

    fun rescanAll() = viewModelScope.launch {
        _scanning.value = true
        repo.rescanAll()
        _scanning.value = false
    }

    fun removeFolder(uri: String) = viewModelScope.launch { repo.removeFolder(uri) }
    fun setPalette(p: OledPalette) = viewModelScope.launch { prefs.savePalette(p) }

    fun playTrack(track: TrackEntity) {
        val q = filteredTracks.value.ifEmpty { allTracks.value }
        val idx = q.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
        player.playQueue(q, idx)
    }

    fun togglePlayPause() {
        if (transport.value.currentUri == null) currentTrack.value?.let(::playTrack)
        else player.togglePlayPause()
    }

    fun next() = player.next()
    fun previous() = player.previous()
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun cycleRepeat() = player.cycleRepeat()
    fun toggleShuffle() = player.toggleShuffle()

    fun availableExternalApps() = ExternalLauncher.listCandidateApps(getApplication())
    fun hasSeekerInstalled() = ExternalLauncher.detectSeeker(getApplication()) != null
    fun launchExternalSearch() = ExternalLauncher.openExternal(getApplication(), externalPkg.value, externalUrl.value)
    fun saveExternalConfig(pkg: String?, url: String) = viewModelScope.launch {
        prefs.saveExternalTarget(pkg, url)
    }

    override fun onCleared() {
        analyzer.shutdown()
        player.release()
        super.onCleared()
    }

    class Factory(
        private val app: Application,
        private val repo: LibraryRepo,
        private val prefs: PreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(app, repo, prefs) as T
    }
}
