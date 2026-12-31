package hu.csalad.golvaros

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.VibrationEffect
import android.os.Vibrator

/** Sípszó és rezgés. Ha a telefon nem tudja lejátszani, a játék attól még megy. */
class Signals(private val context: Context) {
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** A rövid hangok előre betöltve, hogy késés nélkül szóljanak. */
    private val pool = runCatching { SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build() }.getOrNull()
    private val clips = pool?.let { p -> Sound.entries.associateWith { p.load(context, it.file, 1) } }.orEmpty()

    fun play(sound: Sound, volume: Float = 1f, rate: Float = 1f) {
        runCatching { clips[sound]?.let { pool?.play(it, volume, volume, 1, 0, rate) } }
    }

    fun whistle() {
        runCatching {
            MediaPlayer.create(context, R.raw.sipszo, attributes, 0)?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        }
    }

    fun longBuzz() = buzz(VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 700), -1))

    fun shortBuzz() = buzz(VibrationEffect.createWaveform(longArrayOf(0, 120, 90, 120), -1))

    private fun buzz(effect: VibrationEffect) {
        runCatching { if (vibrator?.hasVibrator() == true) vibrator.vibrate(effect) }
    }
}
