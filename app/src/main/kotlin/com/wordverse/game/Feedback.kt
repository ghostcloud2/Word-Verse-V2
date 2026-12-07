package com.wordverse.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.wordverse.engine.Event

class GameFeedback(context: Context) {
    private val app = context.applicationContext
    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val soundIds = mutableMapOf<Event, Int>()
    private val loaded = mutableSetOf<Int>()
    private var player: ExoPlayer? = null
    private var closed = false

    init {
        pool.setOnLoadCompleteListener { _, sample, status -> if (status == 0) loaded.add(sample) }
        mapOf(Event.ACCEPTED to R.raw.accepted, Event.BONUS to R.raw.bonus, Event.HINT to R.raw.hint,
            Event.INCORRECT to R.raw.incorrect, Event.WON to R.raw.completed, Event.LOST to R.raw.incorrect)
            .forEach { (event, resource) -> soundIds[event] = pool.load(app, resource, 1) }
    }

    fun music(enabled: Boolean) {
        if (closed) return
        if (!enabled) {
            player?.pause()
            return
        }
        val audio = player ?: ExoPlayer.Builder(app).build().also {
            player = it
            it.setAudioAttributes(androidx.media3.common.AudioAttributes.Builder()
                .setUsage(androidx.media3.common.C.USAGE_GAME)
                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            it.volume = 0.22f
            it.repeatMode = Player.REPEAT_MODE_ONE
            it.setMediaItem(MediaItem.fromUri("android.resource://${app.packageName}/${R.raw.ambience}"))
            it.prepare()
        }
        audio.play()
    }

    fun play(event: Event, settings: PlayerSettings, view: View) {
        if (closed || !view.isAttachedToWindow || !view.hasWindowFocus()) return
        if (settings.sound) soundIds[event]?.takeIf { it in loaded }?.let {
            pool.play(it, 0.42f, 0.42f, 0, 0, 1f)
        }
        if (!settings.haptics || event == Event.UPDATED) return
        val cue = if (Build.VERSION.SDK_INT >= 30) when (event) {
            Event.WON, Event.ACCEPTED, Event.BONUS -> HapticFeedbackConstants.CONFIRM
            Event.LOST, Event.INCORRECT -> HapticFeedbackConstants.REJECT
            else -> HapticFeedbackConstants.CLOCK_TICK
        } else HapticFeedbackConstants.CLOCK_TICK
        view.performHapticFeedback(cue)
    }

    fun close() {
        if (closed) return
        closed = true
        pool.release()
        player?.release()
    }
}
