package com.somnia.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.somnia.domain.sound.SoundGenerator
import com.somnia.domain.sound.SoundKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [untilAsleep] : s'éteint dès que le suivi vous croit endormi, au plus tard à [endsAt]. */
data class SoundState(val playing: SoundKind? = null, val endsAt: Long? = null, val untilAsleep: Boolean = false)

/**
 * Sons d'endormissement synthétisés en temps réel (aucun fichier audio) :
 * bruit rose (filtre de Paul Kellet), bruit brun (bruit blanc intégré), vagues (bruit brun
 * modulé lentement), pluie, feu et ronron (voir [SoundGenerator]). Fondu de sortie en fin de minuteur.
 */
object Soundscape {
    private const val RATE = 22050
    private val _state = MutableStateFlow(SoundState())
    val state: StateFlow<SoundState> = _state.asStateFlow()
    val isPlaying: Boolean get() = _state.value.playing != null

    @Volatile private var thread: Thread? = null
    @Volatile private var stopRequested = false
    @Volatile private var deadline = 0L

    /** Durée spéciale : jusqu'à l'endormissement. */
    const val UNTIL_ASLEEP = 0
    private const val UNTIL_ASLEEP_MAX_MIN = 90

    @Synchronized
    fun play(kind: SoundKind, minutes: Int) {
        stop()
        stopRequested = false
        val auto = minutes == UNTIL_ASLEEP
        deadline = System.currentTimeMillis() + (if (auto) UNTIL_ASLEEP_MAX_MIN else minutes) * 60_000L
        _state.value = SoundState(kind, deadline, auto)
        thread = Thread({ run(kind) }, "somnia-soundscape").apply { start() }
    }

    /** Endormissement détecté : le son s'éteint sur la dernière minute de fondu, sans coupure nette. */
    @Synchronized
    fun onAsleep() {
        val s = _state.value
        if (s.playing == null || !s.untilAsleep) return
        deadline = minOf(deadline, System.currentTimeMillis() + 60_000L)
        _state.compareAndSet(s, s.copy(endsAt = deadline))
    }

    @Synchronized
    fun stop() {
        stopRequested = true
        thread?.join(500)
        thread = null
        _state.value = SoundState()
    }

    private fun run(kind: SoundKind) {
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, RATE))
                .build()
        } catch (e: Exception) {
            _state.value = SoundState(); return
        }
        val gen = SoundGenerator(kind, RATE)
        val buf = ShortArray(RATE / 10)
        try {
            track.play()
            var fadeIn = 0f
            var fadeOut = 1f
            while (!stopRequested) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) break
                val target = (remaining / 60_000f).coerceIn(0f, 1f) // dernière minute
                for (i in buf.indices) {
                    fadeOut += (target - fadeOut) * 0.0005f // jamais de marche audible
                    fadeIn = minOf(1f, fadeIn + 1f / (RATE * 3))
                    val v = gen.next() * fadeIn * fadeOut * 0.5f
                    buf[i] = (v.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
                if (track.write(buf, 0, buf.size) < 0) break // sortie audio perdue : ne pas tourner à vide
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            track.release()
            if (!stopRequested) _state.value = SoundState()
        }
    }
}
