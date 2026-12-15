package io.github.saif64.bubblephone.ring

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Rings for Android, which hands the job to the phone app (ADR-002). If a ringtone can't play, the phone's own does,
 * and if that can't either, a plain tone does: a call must never be silent by mistake.
 */
class Ringer(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private var ringing: Job? = null
    private var playing: Ringtone? = null
    private var tone: ToneGenerator? = null
    private var speech: TextToSpeech? = null
    private val flip = Flip(context) { hush() }

    val mode: RingerMode
        get() =
            when (audio.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> RingerMode.Silent
                AudioManager.RINGER_MODE_VIBRATE -> RingerMode.Vibrate
                else -> RingerMode.Normal
            }

    fun ring(
        plan: RingPlan,
        ringtone: Uri?,
        buzz: LongArray?,
        hushOnFlip: Boolean,
        say: String?,
    ) {
        stop()
        if (plan.vibrate) vibrate(buzz ?: DefaultBuzz)
        if (hushOnFlip && (plan.sound || plan.vibrate)) flip.start()
        ringing =
            scope.launch {
                if (say != null && inEarphones()) launch { speak(say) }
                if (plan.sound) sound(ringtone, plan)
            }
    }

    /** A soft beep in the ear: someone else is calling while you talk. */
    fun waiting() {
        stop()
        ringing =
            scope.launch {
                val beeps = toneOn(AudioManager.STREAM_VOICE_CALL) ?: return@launch
                repeat(WAITING_BEEPS) {
                    beeps.startTone(ToneGenerator.TONE_SUP_CALL_WAITING, WAITING_BEEP_MS)
                    delay(WAITING_EVERY_MS)
                }
            }
    }

    /** No more sound for this call. It still shows and can be answered. */
    fun hush() = stop()

    fun stop() {
        ringing?.cancel()
        ringing = null
        playing?.stop()
        playing = null
        tone?.release()
        tone = null
        speech?.shutdown()
        speech = null
        vibrator.cancel()
        flip.stop()
    }

    private suspend fun sound(
        chosen: Uri?,
        plan: RingPlan,
    ) {
        val own = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
        // "None" chosen in Android's settings is a choice too.
        if (chosen == null && own == null && !plan.loud) return
        for (uri in listOfNotNull(chosen, own, Settings.System.DEFAULT_RINGTONE_URI).distinct()) {
            if (play(uri, plan)) return
        }
        val plain = toneOn(if (plan.loud) AudioManager.STREAM_ALARM else AudioManager.STREAM_RING) ?: return
        while (true) {
            plain.startTone(ToneGenerator.TONE_SUP_RINGTONE, PLAIN_MS)
            delay(PLAIN_EVERY_MS)
        }
    }

    /** True once it is really playing. */
    private suspend fun play(
        uri: Uri,
        plan: RingPlan,
    ): Boolean {
        try {
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
            ringtone.audioAttributes =
                AudioAttributes
                    .Builder()
                    .setUsage(if (plan.loud) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            ringtone.isLooping = true
            if (plan.soft) ringtone.volume = SOFTEST
            playing = ringtone
            ringtone.play()
            delay(STARTS_WITHIN_MS)
            if (!ringtone.isPlaying) {
                ringtone.stop()
                return false
            }
            if (plan.soft) {
                for (step in 1..SOFT_STEPS) {
                    delay(SOFT_MS / SOFT_STEPS)
                    ringtone.volume = SOFTEST + (1f - SOFTEST) * step / SOFT_STEPS
                }
            }
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A ringtone file that is gone or broken. The next one is tried.
            return false
        }
    }

    private fun vibrate(pattern: LongArray) {
        val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_RINGTONE)
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), attributes)
    }

    /** Android can run out of tone generators. */
    private fun toneOn(stream: Int): ToneGenerator? = runCatching { ToneGenerator(stream, TONE_VOLUME) }.getOrNull()?.also { tone = it }

    private fun inEarphones(): Boolean = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in Earphones }

    private suspend fun speak(text: String) {
        var ready = false
        val voice = TextToSpeech(context) { status -> ready = status == TextToSpeech.SUCCESS }
        speech = voice
        repeat(SAY_TIMES) {
            delay(SAY_EVERY_MS)
            if (ready) voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "caller")
        }
    }

    private companion object {
        val DefaultBuzz = longArrayOf(0, 900, 1100)
        val Earphones =
            setOf(
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_HEARING_AID,
            )
        const val SOFTEST = 0.12f
        const val SOFT_STEPS = 24
        const val SOFT_MS = 8_000L
        const val STARTS_WITHIN_MS = 700L
        const val PLAIN_MS = 1_500
        const val PLAIN_EVERY_MS = 4_000L
        const val TONE_VOLUME = 80
        const val WAITING_BEEPS = 8
        const val WAITING_BEEP_MS = 600
        const val WAITING_EVERY_MS = 4_000L
        const val SAY_TIMES = 3
        const val SAY_EVERY_MS = 2_500L
    }
}

/** Calls [onFlip] when the phone, lying or held face up, is turned face down. */
private class Flip(
    context: Context,
    private val onFlip: () -> Unit,
) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var wasUp = false

    fun start() {
        wasUp = false
        gravity?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() = sensors.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        // A phone already face down when it rings was not turned over to hush it.
        if (event.values[2] > UP) wasUp = true
        if (wasUp && event.values[2] < DOWN) onFlip()
    }

    override fun onAccuracyChanged(
        sensor: Sensor,
        accuracy: Int,
    ) = Unit

    private companion object {
        const val UP = 2f
        const val DOWN = -8.5f
    }
}
