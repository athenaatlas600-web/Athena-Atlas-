package com.example.ui.views

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.MusicDatabase
import com.example.data.database.MusicRepository
import com.example.data.database.PlaylistEntity
import com.example.data.database.SongEntity
import com.example.data.generator.ShadowSynthGenerator
import com.example.player.ShadowAudioPlayerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class RpgNotification(
    val title: String,
    val subtitle: String,
    val rank: String = "SSS",
    val id: Long = System.currentTimeMillis()
)

class ShadowMusicViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MusicDatabase.getDatabase(application)
    private val repository = MusicRepository(db.songDao(), db.playlistDao())
    private val playerManager = ShadowAudioPlayerManager.getInstance(application)

    // Repository Flows
    val allSongs: StateFlow<List<SongEntity>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteSongs: StateFlow<List<SongEntity>> = repository.favoriteSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayed: StateFlow<List<SongEntity>> = repository.mostPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val summonedSongs: StateFlow<List<SongEntity>> = repository.summonedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylists: StateFlow<List<PlaylistEntity>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Player Flows (Exposed from playback manager)
    val currentSong = playerManager.currentSong
    val isPlaying = playerManager.isPlaying
    val currentPosition = playerManager.currentPosition
    val songDuration = playerManager.songDuration
    val playQueue = playerManager.playQueue
    val queueIndex = playerManager.queueIndex
    val shuffleMode = playerManager.shuffleMode
    val repeatMode = playerManager.repeatMode

    // Audio FX Flows from manager
    val activeEqPreset = playerManager.activeEqPreset
    val bassStrength = playerManager.bassStrength
    val virtStrength = playerManager.virtStrength
    val activeReverb = playerManager.activeReverb
    val eqBandLevels = playerManager.eqBandLevels
    val sleepMinutesLeft = playerManager.sleepMinutesLeft

    // Live search filter
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    // Filtered songs
    val filteredSongs = combine(allSongs, _searchQuery) { songs, query ->
        if (query.isEmpty()) songs
        else songs.filter {
            it.title.contains(query, ignoreCase = true) ||
            it.artist.contains(query, ignoreCase = true) ||
            (it.album != null && it.album.contains(query, ignoreCase = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // RPG notifications state
    private val _notification = MutableStateFlow<RpgNotification?>(null)
    val notification = _notification.asStateFlow()

    // UI Panel Overlays state
    val selectPlaylistOverlay = MutableStateFlow<SongEntity?>(null) // holds song to insert
    val activeTab = MutableStateFlow("status") // "status", "songs", "playlists", "favorites", "fx"

    init {
        // Pre-populate Database with some cool synthesized "Summoned" Shadow songs
        // immediately so that the user has a functional offline music collection on first run.
        viewModelScope.launch(Dispatchers.IO) {
            db.songDao().getAllSongs().first().let { currentList ->
                // Only generate if the database is clean of simulated shadows
                val hasSummoned = currentList.any { it.isSummoned }
                if (!hasSummoned) {
                    val summonedArmy = ShadowSynthGenerator.summonFullArmy(application)
                    repository.insertSongs(summonedArmy)
                    triggerNotification("SYSTEM ACTIVATED", "Level 100 Shadow Monarch Army Summoned!", "SSS")
                }
            }
        }
    }

    fun searchSongs(query: String) {
        _searchQuery.value = query
    }

    // Quest Notifications trigger
    fun triggerNotification(title: String, subtitle: String, rank: String = "S") {
        viewModelScope.launch {
            _notification.value = RpgNotification(title, subtitle, rank)
            delay(4000) // auto dismiss standard panel overlay alert
            if (_notification.value?.title == title) {
                _notification.value = null
            }
        }
    }

    // Media Scanning logic (on-device local scanner)
    fun scanDeviceMusic(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val songsList = mutableListOf<SongEntity>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            try {
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    "${MediaStore.Audio.Media.TITLE} ASC"
                )?.use { cursor ->
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

                    while (cursor.moveToNext()) {
                        val path = cursor.getString(dataCol)
                        val title = cursor.getString(titleCol)
                        val artist = cursor.getString(artistCol)
                        val album = cursor.getString(albumCol)
                        val duration = cursor.getLong(durationCol)

                        songsList.add(
                            SongEntity(
                                path = path,
                                title = title,
                                artist = if (artist == "<unknown>" || artist.isEmpty()) "Unknown Hunter" else artist,
                                album = if (album == "<unknown>" || album.isEmpty()) "Dungeon Crawl" else album,
                                duration = duration,
                                isFavorite = false,
                                isSummoned = false
                            )
                        )
                    }
                }
                if (songsList.isNotEmpty()) {
                    repository.insertSongs(songsList)
                    triggerNotification("QUEST COMPLETED", "Successfully Loaded ${songsList.size} Local Hunter Tracks!", "A")
                } else {
                    triggerNotification("GATE SCANNED", "0 physical tracks found in current dimensional space.", "C")
                }
            } catch (e: Exception) {
                Log.e("ShadowMusicViewModel", "Error scanning media store: ${e.message}")
                triggerNotification("QUEST FAILED", "Media scanner blocked by system restrictions.", "E")
            }
        }
    }

    // Summoning Shadow Songs synthesizers
    fun summonShadow(name: String, style: String, rank: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val song = ShadowSynthGenerator.generateShadowSong(getApplication(), name, rank, style)
            repository.insertSong(song)
            triggerNotification("QUEST COMPLETED", "\"${song.title}\" Added successfully to Shadow Legion!", rank)
        }
    }

    // Playback Wrapper Functions
    fun playSong(song: SongEntity, currentList: List<SongEntity> = emptyList()) {
        viewModelScope.launch(Dispatchers.IO) {
            // Update SQLite playCount stats
            repository.incrementPlayStats(song.path)
            
            // Dispatch and play via Media3
            launch(Dispatchers.Main) {
                playerManager.playSong(song, currentList)
            }
        }
    }

    fun togglePlayPause() {
        playerManager.togglePlayPause()
    }

    fun next() {
        playerManager.next()
    }

    fun previous() {
        playerManager.previous()
    }

    fun seekTo(ms: Long) {
        playerManager.seekTo(ms)
    }

    fun setShuffle(enabled: Boolean) {
        playerManager.setShuffle(enabled)
    }

    fun setRepeat(enabled: Boolean) {
        playerManager.setRepeat(enabled)
    }

    // Database Favorites
    fun toggleFavorite(song: SongEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextFav = !song.isFavorite
            repository.updateFavorite(song.path, nextFav)
            
            // If playManager is actively playing this track, update its playing state model to reflect favorite
            if (playerManager.currentSong.value?.path == song.path) {
                // To trigger recomposition on any Active details listener
                launch(Dispatchers.Main) {
                    playerManager.playQueue.value.find { it.path == song.path }?.let {
                        // Re-fetch locally
                        val updated = repository.getSongByPath(song.path)
                        if (updated != null) {
                            // Let the system know without altering seek frames
                        }
                    }
                }
            }
            if (nextFav) {
                triggerNotification("SHADOW SEALED", "\"${song.title}\" sealed as Favorite core asset!", "S")
            }
        }
    }

    // Playlists Methods
    fun createPlaylist(name: String, description: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val playlist = PlaylistEntity(name = name, description = description, songPaths = "")
            repository.insertPlaylist(playlist)
            triggerNotification("LEVEL UP", "New Playlist Created: \"$name\"!", "S")
        }
    }

    fun addSongToPlaylist(song: SongEntity, playlist: PlaylistEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentPaths = playlist.songPaths.split(";").filter { it.isNotEmpty() }.toMutableList()
            if (!currentPaths.contains(song.path)) {
                currentPaths.add(song.path)
                val updatedPaths = currentPaths.joinToString(";")
                repository.updatePlaylist(playlist.copy(songPaths = updatedPaths))
                triggerNotification("QUEST COMPLETED", "Added track to \"${playlist.name}\"", "A")
            } else {
                triggerNotification("SUMMONING IDLE", "Track already registered inside matrix.", "B")
            }
        }
    }

    fun removeSongFromPlaylist(songPath: String, playlist: PlaylistEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentPaths = playlist.songPaths.split(";").filter { it.isNotEmpty() }.toMutableList()
            if (currentPaths.remove(songPath)) {
                val updatedPaths = currentPaths.joinToString(";")
                repository.updatePlaylist(playlist.copy(songPaths = updatedPaths))
                triggerNotification("SHADOW RECALL", "Track recalled from \"${playlist.name}\"", "B")
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePlaylist(playlistId)
            triggerNotification("GATE CLOSED", "Playlist wiped out completely.", "B")
        }
    }

    fun deleteSong(path: String) {
        viewModelScope.launch(Dispatchers.IO) {
            // Delete synthetic files if physically on disk under summoned folder
            try {
                val file = java.io.File(path)
                if (file.exists() && path.contains("summoned_shadows")) {
                    file.delete()
                }
            } catch (e: Exception) {
                Log.e("ShadowMusicViewModel", "Failed to delete synthesized file: ${e.message}")
            }
            repository.deleteSong(path)
            triggerNotification("SHADOW DISBANDED", "Song permanently recalled from local legion", "A")
        }
    }

    // Audio Effects Presets & Manual Adjustments
    fun setEqPreset(preset: String) {
        playerManager.applyEqualizerPreset(preset)
        triggerNotification("NEW SKILL UNLOCKED", "Skill Matrix tuned to $preset preset profile!", "SSS")
    }

    fun setBandGain(bandIndex: Int, levelDb: Int) {
        playerManager.setBandGain(bandIndex, levelDb)
    }

    fun setBassBoost(percent: Int) {
        playerManager.setBassBoostStrength(percent)
    }

    fun setVirtualizer(percent: Int) {
        playerManager.setVirtualizerStrength(percent)
    }

    fun setReverb(preset: String) {
        playerManager.applyReverbPreset(preset)
    }

    fun startSleepTimer(minutes: Int) {
        playerManager.startSleepTimer(minutes)
        triggerNotification("SLEEP GATE ARMED", "Playback will shut down in $minutes minutes.", "A")
    }

    fun stopSleepTimer() {
        playerManager.stopSleepTimer()
        triggerNotification("GATE SHIELDED", "Sleep alarm deactivated safely.", "B")
    }

    // Save lyrics locally
    fun saveSongLyrics(path: String, lyricsText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val s = repository.getSongByPath(path)
            if (s != null) {
                repository.updateSong(s.copy(lyrics = lyricsText))
                triggerNotification("QUEST COMPLETED", "Offline lyrics transcribed successfully!", "A")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
