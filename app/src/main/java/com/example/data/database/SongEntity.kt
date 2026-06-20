package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val path: String, // Use absolute path as the unique ID for offline media
    val title: String,
    val artist: String,
    val album: String?,
    val duration: Long,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayed: Long = 0,
    val lyrics: String? = null,
    val isSummoned: Boolean = false,
    val summonRank: String? = null // For Solo Leveling style ranks (e.g., "Normal", "Knight", "Elite", "General", "Grand Marshal")
)
