package com.example.data.database

import kotlinx.coroutines.flow.Flow

class MusicRepository(private val songDao: SongDao, private val playlistDao: PlaylistDao) {

    val allSongs: Flow<List<SongEntity>> = songDao.getAllSongs()
    val favoriteSongs: Flow<List<SongEntity>> = songDao.getFavoriteSongs()
    val recentlyPlayed: Flow<List<SongEntity>> = songDao.getRecentlyPlayed()
    val mostPlayed: Flow<List<SongEntity>> = songDao.getMostPlayed()
    val summonedSongs: Flow<List<SongEntity>> = songDao.getSummonedSongs()
    val allPlaylists: Flow<List<PlaylistEntity>> = playlistDao.getAllPlaylists()

    suspend fun getSongByPath(path: String): SongEntity? {
        return songDao.getSongByPath(path)
    }

    suspend fun insertSongs(songs: List<SongEntity>) {
        songDao.insertSongs(songs)
    }

    suspend fun insertSong(song: SongEntity) {
        songDao.insertSong(song)
    }

    suspend fun updateSong(song: SongEntity) {
        songDao.updateSong(song)
    }

    suspend fun updateFavorite(path: String, isFav: Boolean) {
        songDao.updateFavoriteStatus(path, isFav)
    }

    suspend fun incrementPlayStats(path: String) {
        songDao.incrementPlayStats(path, System.currentTimeMillis())
    }

    suspend fun deleteSong(path: String) {
        songDao.deleteSongByPath(path)
    }

    suspend fun clearScannedSongs() {
        songDao.clearScannedSongs()
    }

    suspend fun getPlaylistById(id: Long): PlaylistEntity? {
        return playlistDao.getPlaylistById(id)
    }

    suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
        return playlistDao.insertPlaylist(playlist)
    }

    suspend fun updatePlaylist(playlist: PlaylistEntity) {
        playlistDao.updatePlaylist(playlist)
    }

    suspend fun deletePlaylist(id: Long) {
        playlistDao.deletePlaylistById(id)
    }
}
