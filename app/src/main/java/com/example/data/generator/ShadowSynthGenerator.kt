package com.example.data.generator

import android.content.Context
import com.example.data.database.SongEntity
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

object ShadowSynthGenerator {

    // Generates a 10-second synthesized wav loop on disk
    fun generateShadowSong(
        context: Context,
        songName: String,
        songRank: String,
        style: String // "beat", "drone", "screamer", "bell"
    ): SongEntity {
        val outputDir = File(context.filesDir, "summoned_shadows")
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }

        val sanitized = songName.lowercase().replace(" ", "_")
        val file = File(outputDir, "${sanitized}_$style.wav")
        
        // Audio generation details: 22050 Hz, 16-bit, Mono, 10 seconds
        val sampleRate = 22050
        val durationSeconds = 10
        val numSamples = sampleRate * durationSeconds
        val dataSize = numSamples * 2 // 16-bit is 2 bytes per sample
        val totalSize = 36 + dataSize

        val header = ByteArray(44)
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)

        // RIFF Header
        buffer.put("RIFF".toByteArray())
        buffer.putInt(totalSize)
        buffer.put("WAVE".toByteArray())

        // Format chunk
        buffer.put("fmt ".toByteArray())
        buffer.putInt(16) // Subchunk1Size for PCM
        buffer.putShort(1) // AudioFormat: 1 = PCM
        buffer.putShort(1) // NumChannels: 1 = Mono
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2) // ByteRate = SampleRate * NumChannels * BitsPerSample/8
        buffer.putShort(2) // BlockAlign = NumChannels * BitsPerSample/8
        buffer.putShort(16) // BitsPerSample

        // Data chunk
        buffer.put("data".toByteArray())
        buffer.putInt(dataSize)

        // Generate the wave pattern based on the selected shadow style
        val amplitude = 12000.0 // Max volume is 32767
        val samples = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            
            val sampleVal: Short = when (style.lowercase()) {
                "beat" -> { // Heavy industrial techno loop (e.g. Igris)
                    // Low bass kick punch every 0.6 seconds
                    val kickPeriod = 0.6
                    val kickTime = t % kickPeriod
                    val kickWave = if (kickTime < 0.15) {
                        // Rapid pitching down sine wave starting at 120Hz falling to 40Hz
                        val freq = 120.0 - (kickTime * 500.0).coerceIn(0.0, 80.0)
                        sin(2.0 * Math.PI * freq * kickTime) * Math.exp(-kickTime * 20.0)
                    } else {
                        0.0
                    }

                    // Sawtooth bassline notes bouncing between E2 (82.4Hz) and G2 (98.0Hz)
                    val BassTempo = 0.3
                    val bassNoteIndex = (t / BassTempo).toInt() % 4
                    val bassFreq = when (bassNoteIndex) {
                        0 -> 82.4  // E2
                        1 -> 98.0  // G2
                        2 -> 73.4  // D2
                        3 -> 110.0 // A2
                        else -> 82.4
                    }
                    var bassWave = (t * bassFreq) % 1.0 // Simple sawtooth wave [0,1)
                    bassWave = (bassWave * 2.0 - 1.0) * 0.4 // Center it around zero with 40% dampening

                    val snarePeriod = 1.2
                    val snareTime = t % snarePeriod
                    val snareWave = if (snareTime > 0.55 && snareTime < 0.65) {
                        // Noise burst snare
                        (Math.random() * 2.0 - 1.0) * 0.15 * Math.exp(-(snareTime - 0.55) * 40.0)
                    } else {
                        0.0
                    }

                    val finalWave = (kickWave + bassWave + snareWave).coerceIn(-1.0, 1.0)
                    (finalWave * amplitude).toInt().toShort()
                }

                "screamer" -> { // Fast pitch-shifting pulsing arpeggiator synth (e.g. Beru)
                    val arpStep = (t * 8.0).toInt() % 8
                    val noteFreq = when (arpStep) {
                        0 -> 164.81 // E3
                        1 -> 220.00 // A3
                        2 -> 246.94 // B3
                        3 -> 329.63 // E4
                        4 -> 440.00 // A4
                        5 -> 329.63 // E4
                        6 -> 246.94 // B3
                        7 -> 196.00 // G3
                        else -> 220.0
                    }

                    // Pulse vibration effect using low-frequency modulation (LFO) at 8Hz
                    val lfo = 0.5 + 0.5 * sin(2.0 * Math.PI * 8.0 * t)
                    
                    // Modulate sawtooth and sine
                    val rawWave = sin(2.0 * Math.PI * noteFreq * t) * 0.4 + ((t * noteFreq) % 1.0 - 0.5) * 0.3
                    val gatedWave = rawWave * lfo
                    (gatedWave * amplitude).toInt().toShort()
                }

                "drone" -> { // Resonant deep vocal monk chant (e.g. Tusk)
                    // Sub bass root (E2 = 82Hz) + major fifth harmonic (B2 = 123Hz) + octave E3 (164Hz)
                    val root = sin(2.0 * Math.PI * 82.4 * t) * 0.5
                    val fifth = sin(2.0 * Math.PI * 123.6 * t) * 0.3
                    val octave = sin(2.0 * Math.PI * 164.8 * t) * 0.2

                    // Resonating throat filter sweep (simulated with a 1.5Hz amplitude modulation)
                    val sweep = 0.6 + 0.4 * sin(2.0 * Math.PI * 1.5 * t)
                    val finalDrone = (root + fifth + octave) * sweep
                    (finalDrone * amplitude).toInt().toShort()
                }

                "bell" -> { // Heavy marching percussion with metallic magical bell accents (e.g. Bellion)
                    // Majestic slow marching war drum beat
                    val drumPeriod = 1.6
                    val drumTime = t % drumPeriod
                    val drumWave = if (drumTime < 0.25) {
                        sin(2.0 * Math.PI * 55.0 * drumTime) * Math.exp(-drumTime * 8.0) * 0.7
                    } else {
                        0.0
                    }

                    // Golden chime ring (high metallic dampening ring)
                    val chimePeriod = 3.2
                    val chimeTime = t % chimePeriod
                    val chimeWave = if (chimeTime < 1.0) {
                        val bell1 = sin(2.0 * Math.PI * 880.0 * chimeTime) * 0.4
                        val bell2 = sin(2.0 * Math.PI * 1046.5 * chimeTime) * 0.2
                        (bell1 + bell2) * Math.exp(-chimeTime * 3.5)
                    } else {
                        0.0
                    }

                    // Orchestral slow minor pads
                    val chordTime = (t / 1.6).toInt() % 2
                    val padFreq1 = if (chordTime == 0) 110.0 else 98.0 // A2 or G2
                    val padFreq2 = if (chordTime == 0) 130.8 else 123.4 // C3 or B2
                    val padWave = (sin(2.0 * Math.PI * padFreq1 * t) + sin(2.0 * Math.PI * padFreq2 * t)) * 0.15

                    val finalWave = (drumWave + chimeWave + padWave).coerceIn(-1.0, 1.0)
                    (finalWave * amplitude).toInt().toShort()
                }

                else -> { // Default normal low sine hum
                    (sin(2.0 * Math.PI * 220.0 * t) * 5000.0).toInt().toShort()
                }
            }
            samples[i] = sampleVal
        }

        // Write WAV file to internal storage
        FileOutputStream(file).use { out ->
            out.write(header)
            val byteData = ByteArray(dataSize)
            ByteBuffer.wrap(byteData).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
            out.write(byteData)
        }

        return SongEntity(
            path = file.absolutePath,
            title = songName,
            artist = "Summoned Shadow ($songRank)",
            album = "Shadow Monarch Army",
            duration = 10000L, // 10 seconds duration
            isFavorite = false,
            isSummoned = true,
            summonRank = songRank
        )
    }

    // Default system summoning presets
    fun summonFullArmy(context: Context): List<SongEntity> {
        val list = mutableListOf<SongEntity>()
        list.add(generateShadowSong(context, "Igris: Red Knight Anthem", "Knight", "beat"))
        list.add(generateShadowSong(context, "Beru: Insect Swarm Scream", "General", "screamer"))
        list.add(generateShadowSong(context, "Tusk: High Orc Chants", "Elite Status", "drone"))
        list.add(generateShadowSong(context, "Bellion: Monarch Dark Guard", "Grand Marshal", "bell"))
        list.add(generateShadowSong(context, "Kaisel: Wyvern Flight Ascent", "Elite Status", "screamer"))
        list.add(generateShadowSong(context, "Iron: Berserker High Shield", "Knight", "beat"))
        return list
    }
}
