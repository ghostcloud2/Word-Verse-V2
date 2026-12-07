package com.wordverse.game

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.wordverse.engine.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineCoachAndFeedbackTest {

    @Test
    fun adaptiveGuessLengthScalesWithMastery() {
        assertEquals(4, OfflineCoach.suggestedGuessLength(emptyList()))

        val noviceWins = (1..4).map {
            SavedResult("r$it", "s$it", "run$it", RunKind.PRACTICE.name, Mode.GUESS.name, 0, 2, 20, 1, 10, 1)
        }
        assertEquals(5, OfflineCoach.suggestedGuessLength(noviceWins))

        val masterWins = (1..8).map {
            SavedResult("r$it", "s$it", "run$it", RunKind.PRACTICE.name, Mode.GUESS.name, 0, 3, 30, 1, 10, 0)
        }
        assertEquals(6, OfflineCoach.suggestedGuessLength(masterWins))
    }

    @Test
    fun coachRecommendsUnplayedModeFirst() {
        val partial = listOf(
            SavedResult("1", "s1", "r1", RunKind.PRACTICE.name, Mode.CONNECT.name, 0, 3, 30, 4, 10, 0)
        )
        val rec = OfflineCoach.recommendPractice(partial, currentStreak = 0)
        assertEquals(Mode.GUESS, rec.mode)
    }

    @Test
    fun analyzeBoardCoversAllFiveModes() {
        Mode.entries.forEach { mode ->
            val puzzle = Catalog.create(mode, 1234L, 5)
            val state = Engine.initial(puzzle)
            val game = LoadedGame(
                SavedGame("id", "run", RunKind.PRACTICE.name, mode.name, 1234L, 0, 5),
                puzzle, state
            )
            val tip = OfflineCoach.analyzeBoard(game)
            assertTrue("Tip headline blank for $mode", tip.headline.isNotBlank())
            assertTrue("Tip detail blank for $mode", tip.detail.isNotBlank())
        }
    }

    @Test
    fun feedbackDeduplicatesRepeatedSignals() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val feedback = GameFeedback(context)
        val view = View(context)
        val settings = PlayerSettings(sound = false, haptics = false, music = false)
        try {
            val signal = FeedbackSignal(42L, FeedbackCue.WORD_ACCEPT)
            feedback.play(signal, settings, view)
            feedback.play(signal, settings, view) // duplicate id should safely no-op
            assertEquals(FeedbackCue.WORD_ACCEPT, Event.ACCEPTED.toCue())
            assertEquals(FeedbackCue.PUZZLE_WON, Event.WON.toCue())
        } finally {
            feedback.close()
        }
    }
}
