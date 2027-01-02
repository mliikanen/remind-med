package com.mikonoma.remindmed.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.core.net.toUri
import com.mikonoma.remindmed.R
import java.io.IOException

/** The sound of the alarm and its vibration. */
class AlarmSound(private val context: Context) {
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private var player: MediaPlayer? = null
    private var isOn = false

    fun start() {
        if (isOn) return
        isOn = true
        // The chosen sound may be missing, set to none or, before the phone is first unlocked, unreadable.
        val chosen = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
        player = chosen?.let(::play) ?: play("android.resource://${context.packageName}/${R.raw.alarm}".toUri())
        vibrator.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, VIBRATE_MS, VIBRATE_MS), 0),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
    }

    fun stop() {
        isOn = false
        player?.release()
        player = null
        vibrator.cancel()
    }

    private fun play(sound: Uri): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(ALARM_AUDIO)
            player.setDataSource(context, sound)
            player.isLooping = true
            player.prepare()
            player.start()
            player
        } catch (e: IOException) {
            player.abandon(e)
        } catch (e: SecurityException) {
            player.abandon(e)
        } catch (e: IllegalStateException) {
            player.abandon(e)
        }
    }

    private fun MediaPlayer.abandon(cause: Exception): MediaPlayer? {
        Log.w("RemindMed", "can't play the alarm sound", cause)
        release()
        return null
    }

    private companion object {
        const val VIBRATE_MS = 800L
        val ALARM_AUDIO: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
