package com.nexus.music.desktop.audio

import javafx.scene.media.EqualizerBand
import javafx.scene.media.MediaPlayer

data class EqPreset(val name: String, val gains: List<Double>)

/**
 * Ten-band equaliser over JavaFX's built-in [javafx.scene.media.AudioEqualizer].
 *
 * The bands belong to a MediaPlayer instance, not to the engine, so they have to be
 * rebuilt every time a track starts.
 */
object Equalizer {

    /** Standard ISO octave centres. */
    val FREQUENCIES = listOf(
        32.0, 64.0, 125.0, 250.0, 500.0, 1_000.0, 2_000.0, 4_000.0, 8_000.0, 16_000.0,
    )

    const val MIN_GAIN = -12.0
    const val MAX_GAIN = 12.0
    val BAND_COUNT = FREQUENCIES.size

    val flat: List<Double> = List(BAND_COUNT) { 0.0 }

    val presets = listOf(
        EqPreset("Flat", flat),
        EqPreset("Bass boost", listOf(7.0, 6.0, 4.0, 2.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
        EqPreset("Treble boost", listOf(0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 3.0, 5.0, 6.0, 6.0)),
        EqPreset("Vocal", listOf(-3.0, -2.0, 0.0, 2.0, 4.0, 4.0, 3.0, 1.0, 0.0, -1.0)),
        EqPreset("Rock", listOf(5.0, 4.0, 2.0, 0.0, -1.0, 0.0, 2.0, 3.0, 4.0, 4.0)),
        EqPreset("Jazz", listOf(3.0, 2.0, 1.0, 2.0, -1.0, -1.0, 0.0, 1.0, 2.0, 3.0)),
        EqPreset("Electronic", listOf(5.0, 4.0, 1.0, 0.0, -2.0, 2.0, 1.0, 1.0, 4.0, 5.0)),
        EqPreset("Acoustic", listOf(4.0, 3.0, 2.0, 1.0, 1.0, 1.0, 2.0, 3.0, 3.0, 2.0)),
        EqPreset("Loudness", listOf(6.0, 4.0, 0.0, 0.0, -2.0, 0.0, 1.0, 3.0, 5.0, 6.0)),
    )

    fun presetNamed(name: String): EqPreset? = presets.firstOrNull { it.name == name }

    /** The preset these gains correspond to, or null if the user has moved a slider. */
    fun matchPreset(gains: List<Double>): EqPreset? =
        presets.firstOrNull { preset ->
            preset.gains.size == gains.size &&
                preset.gains.indices.all { kotlin.math.abs(preset.gains[it] - gains[it]) < 0.01 }
        }

    /** Must run on the JavaFX thread, since it mutates a live player. */
    fun apply(player: MediaPlayer, gains: List<Double>, enabled: Boolean) {
        runCatching {
            val equalizer = player.audioEqualizer
            equalizer.isEnabled = enabled
            equalizer.bands.clear()
            FREQUENCIES.forEachIndexed { index, frequency ->
                val gain = gains.getOrElse(index) { 0.0 }.coerceIn(MIN_GAIN, MAX_GAIN)
                // Roughly one octave wide, which is what the band spacing implies.
                equalizer.bands.add(EqualizerBand(frequency, frequency * 0.7, gain))
            }
        }
    }

    fun label(frequency: Double): String = when {
        frequency >= 1000 -> "${(frequency / 1000).toInt()}k"
        else -> frequency.toInt().toString()
    }
}
