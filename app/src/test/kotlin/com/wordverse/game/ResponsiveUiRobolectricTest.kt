package com.wordverse.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.wordverse.engine.Catalog
import com.wordverse.engine.Engine
import com.wordverse.engine.Mode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponsiveUiRobolectricTest {

    @get:Rule
    val compose = createComposeRule()

    private fun verifyModeAcrossViewports(mode: Mode, verifyTags: List<String>) {
        val puzzle = Catalog.create(mode, 777L, 5)
        val state = Engine.initial(puzzle)
        val game = LoadedGame(
            SavedGame("s-$mode", "practice/$mode", RunKind.PRACTICE.name, mode.name, 777L, 0, 5),
            puzzle, state
        )
        var viewport by mutableStateOf(320.dp to 568.dp)
        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                MaterialTheme(typography = WordVerseTypography) {
                    Box(Modifier.size(viewport.first, viewport.second)) {
                        PlayBoard(
                            game = game,
                            settings = PlayerSettings(reducedMotion = true),
                            subtitleText = "Practice",
                            shakeNonce = 0L,
                            onAction = {},
                            onCue = {},
                            onLength = {},
                            onCoach = {}
                        )
                    }
                }
            }
        }
        listOf(320.dp to 568.dp, 393.dp to 851.dp, 800.dp to 1280.dp).forEach { size ->
            viewport = size
            compose.waitForIdle()
            verifyTags.forEach { tag ->
                compose.onNodeWithTag(tag).assertIsDisplayed()
            }
        }
    }

    @Test
    fun connectBoardFitsAllViewports() = verifyModeAcrossViewports(Mode.CONNECT, listOf("connect_shuffle", "connect_hint"))

    @Test
    fun guessBoardFitsAllViewports() = verifyModeAcrossViewports(Mode.GUESS, listOf("guess_hint", "guess_enter"))

    @Test
    fun searchBoardFitsAllViewports() = verifyModeAcrossViewports(Mode.SEARCH, listOf("search_hint"))

    @Test
    fun crosswordBoardFitsAllViewports() = verifyModeAcrossViewports(
        Mode.CROSSWORD, listOf("crossword_clear", "crossword_hint", "crossword_check")
    )

    @Test
    fun connectionsBoardFitsAllViewports() = verifyModeAcrossViewports(
        Mode.CONNECTIONS, listOf("connections_shuffle", "connections_hint", "connections_submit")
    )

    @Test
    fun welcomeContinueButtonTriggersCallback() {
        var started = false
        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                MaterialTheme(typography = WordVerseTypography) {
                    WelcomeScreen { started = true }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("continue_button").assertIsDisplayed().performClick()
        assertTrue(started)
    }

    @Test
    fun adventureMapDisplaysFirstChapterAndCurrentNode() {
        val ui = GameUi(ready = true, screen = Screen.ADVENTURE)
        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                MaterialTheme(typography = WordVerseTypography) {
                    AdventureMapScreen(ui) {}
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Adventure Map").assertIsDisplayed()
        compose.onNodeWithTag("adventure_node_1").assertIsDisplayed()
    }
}
