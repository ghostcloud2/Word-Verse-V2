package com.wordverse.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.wordverse.engine.Event

enum class FeedbackCue {
    TILE_TAP,
    UI_POP,
    SHUFFLE,
    WORD_ACCEPT,
    WORD_BONUS,
    HINT_REVEAL,
    WORD_INCORRECT,
    PUZZLE_WON,
    PUZZLE_LOST,
    LEVEL_UP
}

data class FeedbackSignal(val id: Long, val cue: FeedbackCue)

fun Event.toCue(): FeedbackCue = when (this) {
    Event.ACCEPTED -> FeedbackCue.WORD_ACCEPT
    Event.BONUS -> FeedbackCue.WORD_BONUS
    Event.HINT -> FeedbackCue.HINT_REVEAL
    Event.INCORRECT -> FeedbackCue.WORD_INCORRECT
    Event.WON -> FeedbackCue.PUZZLE_WON
    Event.LOST -> FeedbackCue.PUZZLE_LOST
    Event.UPDATED -> FeedbackCue.TILE_TAP
}

class GameFeedback(context: Context) {
    private val app = context.applicationContext
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()

    private val soundIds = mutableMapOf<Int, Int>()
    private val loaded = mutableSetOf<Int>()
    private var player: ExoPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var musicDesired = false
    private var hasFocus = false
    private var closed = false
    private var lastHandledSignalId = -1L

    init {
        pool.setOnLoadCompleteListener { _, sample, status -> if (status == 0) loaded.add(sample) }
        listOf(
            R.raw.accepted,
            R.raw.bonus,
            R.raw.hint,
            R.raw.incorrect,
            R.raw.completed
        ).forEach { resId ->
            soundIds[resId] = pool.load(app, resId, 1)
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (closed) return@OnAudioFocusChangeListener
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                player?.volume = 0.22f
                if (musicDesired) player?.play()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                player?.volume = 0.06f
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasFocus = false
                player?.pause()
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasFocus = false
                player?.pause()
            }
        }
    }

    fun music(enabled: Boolean) {
        if (closed) return
        musicDesired = enabled
        if (!enabled) {
            player?.pause()
            abandonFocus()
            return
        }
        if (!requestFocus()) return
        val audio = player ?: ExoPlayer.Builder(app).build().also {
            player = it
            it.setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_GAME)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                false
            )
            it.volume = 0.22f
            it.repeatMode = Player.REPEAT_MODE_ONE
            it.setMediaItem(MediaItem.fromUri("android.resource://${app.packageName}/${R.raw.ambience}"))
            it.prepare()
        }
        audio.play()
    }

    private fun requestFocus(): Boolean {
        if (hasFocus) return true
        val manager = audioManager ?: return true
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
            .also { focusRequest = it }
        val result = manager.requestAudioFocus(request)
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        hasFocus = false
    }

    fun play(signal: FeedbackSignal, settings: PlayerSettings, view: View) {
        if (closed || signal.id <= lastHandledSignalId) return
        lastHandledSignalId = signal.id
        playCue(signal.cue, settings, view)
    }

    fun playCue(cue: FeedbackCue, settings: PlayerSettings, view: View) {
        if (closed || !view.isAttachedToWindow) return
        if (settings.sound) {
            val (resId, volume, rate) = when (cue) {
                FeedbackCue.TILE_TAP -> Triple(R.raw.accepted, 0.16f, 1.38f)
                FeedbackCue.UI_POP -> Triple(R.raw.accepted, 0.20f, 1.25f)
                FeedbackCue.SHUFFLE -> Triple(R.raw.hint, 0.24f, 1.22f)
                FeedbackCue.WORD_ACCEPT -> Triple(R.raw.accepted, 0.42f, 1.0f)
                FeedbackCue.WORD_BONUS -> Triple(R.raw.bonus, 0.46f, 1.04f)
                FeedbackCue.HINT_REVEAL -> Triple(R.raw.hint, 0.44f, 1.0f)
                FeedbackCue.WORD_INCORRECT -> Triple(R.raw.incorrect, 0.38f, 1.0f)
                FeedbackCue.PUZZLE_WON -> Triple(R.raw.completed, 0.50f, 1.0f)
                FeedbackCue.PUZZLE_LOST -> Triple(R.raw.incorrect, 0.42f, 0.85f)
                FeedbackCue.LEVEL_UP -> Triple(R.raw.completed, 0.52f, 1.12f)
            }
            soundIds[resId]?.takeIf { it in loaded }?.let { sampleId ->
                pool.play(sampleId, volume, volume, 1, 0, rate)
            }
        }
        if (settings.haptics) {
            val haptic = when (cue) {
                FeedbackCue.PUZZLE_WON, FeedbackCue.WORD_ACCEPT, FeedbackCue.WORD_BONUS, FeedbackCue.LEVEL_UP ->
                    if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK
                FeedbackCue.PUZZLE_LOST, FeedbackCue.WORD_INCORRECT ->
                    if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CLOCK_TICK
                FeedbackCue.TILE_TAP, FeedbackCue.UI_POP ->
                    HapticFeedbackConstants.KEYBOARD_TAP
                FeedbackCue.SHUFFLE, FeedbackCue.HINT_REVEAL ->
                    HapticFeedbackConstants.CONTEXT_CLICK
            }
            view.performHapticFeedback(haptic)
        }
    }

    fun close() {
        if (closed) return
        closed = true
        abandonFocus()
        pool.release()
        player?.release()
        player = null
    }
}
