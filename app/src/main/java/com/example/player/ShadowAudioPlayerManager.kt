package com.example.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.database.SongEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Timer
import java.util.TimerTask

@OptIn(UnstableApi::class)
class ShadowAudioPlayerManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private var exoPlayer: ExoPlayer? = null

    // Audio Effects
    private var androidEq: Equalizer? = null
    private var androidBass: BassBoost? = null
    private var androidVirt: Virtualizer? = null
    private var androidReverb: PresetReverb? = null

    // Player Reactive State
    private val _currentSong = MutableStateFlow<SongEntity?>(null)
    val currentSong = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition = _currentPosition.asStateFlow()

    private val _songDuration = MutableStateFlow(0L)
    val songDuration = _songDuration.asStateFlow()

    private val _playQueue = MutableStateFlow<List<SongEntity>>(emptyList())
    val playQueue = _playQueue.asStateFlow()

    private val _queueIndex = MutableStateFlow(-1)
    val queueIndex = _queueIndex.asStateFlow()

    private val _shuffleMode = MutableStateFlow(false)
    val shuffleMode = _shuffleMode.asStateFlow()

    private val _repeatMode = MutableStateFlow(false)
    val repeatMode = _repeatMode.asStateFlow()

    // Extra System States
    private val _sleepMinutesLeft = MutableStateFlow(0)
    val sleepMinutesLeft = _sleepMinutesLeft.asStateFlow()

    private val _activeEqPreset = MutableStateFlow("Normal")
    val activeEqPreset = _activeEqPreset.asStateFlow()

    private val _bassStrength = MutableStateFlow(0) // 0 to 100%
    val bassStrength = _bassStrength.asStateFlow()

    private val _virtStrength = MutableStateFlow(0) // 0 to 100%
    val virtStrength = _virtStrength.asStateFlow()

    private val _activeReverb = MutableStateFlow("None")
    val activeReverb = _activeReverb.asStateFlow()

    // 10-Band EQ level simulation / configurations (5 standard or 10 if allowed)
    private val _eqBandLevels = MutableStateFlow<Map<Int, Int>>(emptyMap()) // mapping: bandIndex -> leveldB (-15 to +15)
    val eqBandLevels = _eqBandLevels.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null
    private var sleepTimer: Timer? = null

    init {
        initializePlayer()
    }

    private fun initializePlayer() {
        if (exoPlayer != null) return

        exoPlayer = ExoPlayer.Builder(appContext).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            
            // Periodically post progress updates to flow state
            progressRunnable = object : Runnable {
                override fun run() {
                    _currentPosition.value = currentPosition
                    if (duration > 0) _songDuration.value = duration
                    handler.postDelayed(this, 100)
                }
            }

            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    _isPlaying.value = playing
                    if (playing) {
                        progressRunnable?.let { handler.post(it) }
                    } else {
                        progressRunnable?.let { handler.removeCallbacks(it) }
                    }
                }

                override fun onPlaybackStateChanged(state: Int) {
                    when (state) {
                        Player.STATE_READY -> {
                            _songDuration.value = duration
                        }
                        Player.STATE_ENDED -> {
                            handlePlaybackEnded()
                        }
                        else -> {}
                    }
                }

                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    Log.d("ShadowAudioPlayerManager", "Audio Session ID changed: $audioSessionId")
                    setupAudioEffects(audioSessionId)
                }
            })
        }
    }

    private fun setupAudioEffects(sessionId: Int) {
        if (sessionId == 0) return
        try {
            // Equalizer Setup
            androidEq = Equalizer(0, sessionId).apply {
                enabled = true
                // Initialize flat levels
                val bandCount = numberOfBands.toInt()
                val levels = mutableMapOf<Int, Int>()
                for (b in 0 until bandCount) {
                    levels[b] = 0
                }
                _eqBandLevels.value = levels
            }
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Failed to setup hardware Equalizer. Using simulated equalizer: ${e.message}")
            androidEq = null
        }

        try {
            androidBass = BassBoost(0, sessionId).apply {
                if (strengthSupported) {
                    enabled = true
                    setStrength(0)
                }
            }
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Failed to setup hardware BassBoost: ${e.message}")
            androidBass = null
        }

        try {
            androidVirt = Virtualizer(0, sessionId).apply {
                if (strengthSupported) {
                    enabled = true
                    setStrength(0)
                }
            }
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Failed to setup hardware Virtualizer: ${e.message}")
            androidVirt = null
        }

        try {
            androidReverb = PresetReverb(0, sessionId).apply {
                enabled = true
                preset = PresetReverb.PRESET_NONE
            }
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Failed to setup hardware PresetReverb: ${e.message}")
            androidReverb = null
        }

        // Apply any active preset
        applyEqualizerPreset(_activeEqPreset.value)
        setBassBoostStrength(_bassStrength.value)
        setVirtualizerStrength(_virtStrength.value)
        applyReverbPreset(_activeReverb.value)
    }

    fun playSong(song: SongEntity, newQueue: List<SongEntity> = emptyList()) {
        initializePlayer()
        if (newQueue.isNotEmpty()) {
            _playQueue.value = newQueue
            _queueIndex.value = newQueue.indexOfFirst { it.path == song.path }.coerceAtLeast(0)
        } else {
            // If queue doesn't contain the song, insert or create solo queue
            val currentQ = _playQueue.value.toMutableList()
            val existingIdx = currentQ.indexOfFirst { it.path == song.path }
            if (existingIdx != -1) {
                _queueIndex.value = existingIdx
            } else {
                currentQ.add(song)
                _playQueue.value = currentQ
                _queueIndex.value = currentQ.size - 1
            }
        }

        _currentSong.value = song
        
        exoPlayer?.let { player ->
            player.stop()
            player.clearMediaItems()
            val mediaItem = MediaItem.fromUri(song.path)
            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        }
    }

    fun togglePlayPause() {
        exoPlayer?.let {
            if (it.isPlaying) {
                it.pause()
            } else {
                // If we stopped or finished a song, and queue is not empty, resume
                if (_currentSong.value == null && _playQueue.value.isNotEmpty()) {
                    _currentSong.value = _playQueue.value[0]
                    playSong(_playQueue.value[0])
                } else if (_currentSong.value != null) {
                    it.play()
                }
            }
        }
    }

    fun next() {
        val q = _playQueue.value
        val currentIndex = _queueIndex.value
        if (q.isEmpty()) return

        val nextIdx = if (_shuffleMode.value) {
            (0 until q.size).random()
        } else {
            if (currentIndex < q.size - 1) currentIndex + 1 else 0
        }

        _queueIndex.value = nextIdx
        val nextSong = q[nextIdx]
        playSong(nextSong)
    }

    fun previous() {
        val q = _playQueue.value
        val currentIndex = _queueIndex.value
        if (q.isEmpty()) return

        val prevIdx = if (currentIndex > 0) currentIndex - 1 else q.size - 1
        _queueIndex.value = prevIdx
        val prevSong = q[prevIdx]
        playSong(prevSong)
    }

    fun seekTo(ms: Long) {
        exoPlayer?.seekTo(ms)
    }

    fun setShuffle(enabled: Boolean) {
        _shuffleMode.value = enabled
    }

    fun setRepeat(enabled: Boolean) {
        _repeatMode.value = enabled
        exoPlayer?.repeatMode = if (enabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    private fun handlePlaybackEnded() {
        if (_repeatMode.value) {
            // Repeat mode is ONE handled directly by ExoPlayer
            return
        }
        val currentIndex = _queueIndex.value
        val q = _playQueue.value
        if (q.isEmpty()) return

        if (currentIndex < q.size - 1) {
            next()
        } else {
            // Ended last track, stop or loop back to start depending on player logic
            _isPlaying.value = false
            _currentPosition.value = 0L
            exoPlayer?.stop()
        }
    }

    // Audio Effects API
    fun applyEqualizerPreset(presetName: String) {
        _activeEqPreset.value = presetName
        val eq = androidEq ?: return

        try {
            val bandCount = eq.numberOfBands.toInt()
            val presetLevels = when (presetName) {
                "Shadow Mode" -> { // Heavy Bass + Subtle Mids for shadow strength
                    mapOf(0 to 1200, 1 to 900, 2 to 400, 3 to -100, 4 to 200)
                }
                "Dungeon Mode" -> { // Cavernous scoop
                    mapOf(0 to 600, 1 to -300, 2 to -600, 3 to 200, 4 to 800)
                }
                "Boss Battle Mode" -> { // Intense V-Shape high octane energy
                    mapOf(0 to 1400, 1 to 800, 2 to -400, 3 to 600, 4 to 1200)
                }
                "Monarch Mode" -> { // Majestic premium balanced crisp highs
                    mapOf(0 to 1000, 1 to 500, 2 to 400, 3 to 800, 4 to 1000)
                }
                else -> { // Flat standard
                    mapOf(0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0)
                }
            }

            val currentMap = mutableMapOf<Int, Int>()
            for (b in 0 until bandCount) {
                val value = presetLevels[b] ?: 0
                // Match bounds of standard mid-to-high equalizer band gains (-15dB to +15dB, typically represented in milliBels as -1500 to 1500)
                eq.setBandLevel(b.toShort(), value.toShort())
                currentMap[b] = value / 100 // Convert back to dB to express elegantly on UI
            }
            _eqBandLevels.value = currentMap

            // Adjust companion effects to fit the preset profile perfectly
            when (presetName) {
                "Shadow Mode" -> {
                    setBassBoostStrength(80)
                    setVirtualizerStrength(40)
                    applyReverbPreset("Medium Hall")
                }
                "Dungeon Mode" -> {
                    setBassBoostStrength(30)
                    setVirtualizerStrength(20)
                    applyReverbPreset("Cave")
                }
                "Boss Battle Mode" -> {
                    setBassBoostStrength(90)
                    setVirtualizerStrength(80)
                    applyReverbPreset("Small Room")
                }
                "Monarch Mode" -> {
                    setBassBoostStrength(60)
                    setVirtualizerStrength(70)
                    applyReverbPreset("Large Hall")
                }
                else -> {
                    setBassBoostStrength(0)
                    setVirtualizerStrength(0)
                    applyReverbPreset("None")
                }
            }

        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Error setting Equalizer attributes: ${e.message}")
        }
    }

    fun setBandGain(bandIndex: Int, levelDb: Int) {
        val eq = androidEq ?: return
        try {
            val mB = (levelDb * 100).coerceIn(-1500, 1500)
            eq.setBandLevel(bandIndex.toShort(), mB.toShort())

            val map = _eqBandLevels.value.toMutableMap()
            map[bandIndex] = levelDb
            _eqBandLevels.value = map
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Error updating direct EQ band level: ${e.message}")
        }
    }

    fun setBassBoostStrength(percent: Int) {
        _bassStrength.value = percent
        val bass = androidBass ?: return
        try {
            if (bass.strengthSupported) {
                val strength = (percent * 10).coerceIn(0, 1000) // Percentage [0-100] map to milliBels strength [0-1000]
                bass.setStrength(strength.toShort())
            }
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Bass modifier crash: ${e.message}")
        }
    }

    fun setVirtualizerStrength(percent: Int) {
        _virtStrength.value = percent
        val virt = androidVirt ?: return
        try {
            if (virt.strengthSupported) {
                val strength = (percent * 10).coerceIn(0, 1000)
                virt.setStrength(strength.toShort())
            }
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Virtualizer modifier crash: ${e.message}")
        }
    }

    fun applyReverbPreset(reverbPreset: String) {
        _activeReverb.value = reverbPreset
        val reverb = androidReverb ?: return
        try {
            val rCode = when (reverbPreset) {
                "Small Room" -> PresetReverb.PRESET_SMALLROOM
                "Medium Room" -> PresetReverb.PRESET_MEDIUMROOM
                "Medium Hall" -> PresetReverb.PRESET_MEDIUMHALL
                "Large Hall" -> PresetReverb.PRESET_LARGEHALL
                "Plate" -> PresetReverb.PRESET_PLATE
                "Cave" -> PresetReverb.PRESET_LARGEHALL // Emulate Cave with Large Hall
                else -> PresetReverb.PRESET_NONE
            }
            reverb.preset = rCode
        } catch (e: Exception) {
            Log.e("ShadowAudioPlayerManager", "Reverb preset change crash: ${e.message}")
        }
    }

    // Sleep Timer Controls
    fun startSleepTimer(minutes: Int) {
        stopSleepTimer()
        _sleepMinutesLeft.value = minutes
        sleepTimer = Timer().apply {
            scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    val left = _sleepMinutesLeft.value
                    if (left > 1) {
                        _sleepMinutesLeft.value = left - 1
                    } else {
                        _sleepMinutesLeft.value = 0
                        handler.post {
                            pauseAudioSilent()
                        }
                        cancel()
                    }
                }
            }, 60000, 60000) // update state every minute
        }
    }

    fun stopSleepTimer() {
        sleepTimer?.cancel()
        sleepTimer = null
        _sleepMinutesLeft.value = 0
    }

    private fun pauseAudioSilent() {
        exoPlayer?.let {
            if (it.isPlaying) {
                it.pause()
            }
        }
    }

    fun release() {
        progressRunnable?.let { handler.removeCallbacks(it) }
        exoPlayer?.release()
        exoPlayer = null
        androidEq?.release()
        androidEq = null
        androidBass?.release()
        androidBass = null
        androidVirt?.release()
        androidVirt = null
        androidReverb?.release()
        androidReverb = null
    }

    companion object {
        @Volatile
        private var INSTANCE: ShadowAudioPlayerManager? = null

        fun getInstance(context: Context): ShadowAudioPlayerManager {
            return INSTANCE ?: synchronized(this) {
                val instance = ShadowAudioPlayerManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
