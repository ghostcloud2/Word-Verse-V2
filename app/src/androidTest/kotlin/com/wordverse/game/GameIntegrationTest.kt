package com.wordverse.game

import android.app.UiAutomation
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wordverse.engine.Action
import com.wordverse.engine.Economy
import com.wordverse.engine.Mode
import com.wordverse.engine.Puzzle
import com.wordverse.engine.Status
import com.wordverse.engine.solution
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    private val device: UiAutomation get() = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val appId = "com.wordverse.game.local"

    @Test fun onboardingAndPuzzleNavigation() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val ready = waitFor("Welcome to WordVerse", "The ultimate word adventure")
            if (ready == "Welcome to WordVerse") {
                if (find("Skip introduction") == null) {
                    val scroll = nodes().firstOrNull { it.isScrollable }
                    assertTrue("Welcome scroll surface is unavailable", scroll != null)
                    checkNotNull(scroll).performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                }
                click("Skip introduction")
            }
            waitFor("The ultimate word adventure")
            click("Word Connect")
            waitFor("Swipe or tap the letters")
            click("‹ Back")
            click("Resume Word Connect")
            waitFor("Swipe or tap the letters")
        }
    }

    private fun click(label: String) {
        waitFor(label)
        var node = find(label)
        while (node != null) {
            if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
            node = node.parent
        }
        error("No clickable accessibility node for $label")
    }

    private fun waitFor(vararg labels: String): String {
        val deadline = SystemClock.elapsedRealtime() + 30_000
        do {
            val tree = nodes()
            labels.firstOrNull { label -> tree.any { matches(it, label) } }?.let { return it }
            SystemClock.sleep(150)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Did not find any of ${labels.toList()} in the app accessibility tree")
    }

    private fun find(label: String) = nodes().firstOrNull { matches(it, label) }

    private fun matches(node: AccessibilityNodeInfo, label: String): Boolean =
        node.text?.toString()?.lineSequence()?.any { it.trim() == label } == true ||
            node.contentDescription?.toString() == label

    private fun nodes(): List<AccessibilityNodeInfo> {
        val root = device.rootInActiveWindow ?: return emptyList()
        if (root.packageName?.toString() != appId) return emptyList()
        val queue = ArrayDeque(listOf(root))
        val result = mutableListOf<AccessibilityNodeInfo>()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            result.add(node)
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }
        return result
    }
}

@RunWith(AndroidJUnit4::class)
class PlayerStoreTest {
    @Test fun allModesPersistAndCompletionCreditsOnce() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PlayerDatabase::class.java).build()
        try {
            val store = PlayerStore(database)
            assertEquals(Economy.starter.toLong(), store.snapshot().balance)
            Mode.entries.forEachIndexed { slot, mode ->
                var game = store.start(RunKind.ADVENTURE, "test", slot, mode, 628, 5)
                val actions = solve(game.puzzle)
                actions.dropLast(1).forEach { action ->
                    game = store.apply(game.record.id, game.record.revision, action).game
                }
                game = checkNotNull(PlayerStore(database).load(game.record.id))
                val revision = game.record.revision
                val id = game.record.id
                val last = actions.last()
                val committed = coroutineScope {
                    val first = async { store.apply(id, revision, last) }
                    val second = async { store.apply(id, revision, last) }
                    listOf(first.await(), second.await())
                }
                assertEquals(1, committed.count { it.reduction != null })
                val restored = PlayerStore(database).load(id)
                assertNotNull(restored)
                assertEquals(Status.WON, restored!!.state.status)
                assertEquals(Economy.completion, restored.coins)
            }
            assertEquals(5, store.snapshot().results.size)
            assertEquals((Economy.starter + 5 * Economy.completion).toLong(), store.snapshot().balance)
        } finally { database.close() }
    }

    @Test fun hintDebitAndRevealCommitTogether() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PlayerDatabase::class.java).build()
        try {
            val store = PlayerStore(database)
            store.snapshot()
            val game = store.start(RunKind.PRACTICE, "test", 0, Mode.GUESS, 628, 5)
            repeat(4) { revision -> store.apply(game.record.id, revision, Action.Hint) }
            val unavailable = store.apply(game.record.id, 4, Action.Hint)
            assertEquals(4, unavailable.game.state.hints)
            assertEquals(0L, store.snapshot().balance)
            assertEquals(4, store.load(game.record.id)?.record?.revision)
        } finally { database.close() }
    }

    private fun solve(puzzle: Puzzle): List<Action> = when (puzzle) {
        is Puzzle.Connect -> puzzle.entries.map { entry ->
            val remaining = puzzle.letters.indices.toMutableList()
            Action.Connect(entry.answer.map { letter ->
                remaining.first { puzzle.letters[it] == letter }.also { remaining.remove(it) }
            })
        }
        is Puzzle.Guess -> listOf(Action.Guess(puzzle.answer))
        is Puzzle.Search -> puzzle.placements.distinctBy { it.word }.map { Action.Find(it.cells.first(), it.cells.last()) }
        is Puzzle.Crossword -> solution(puzzle.entries).map { (key, value) -> Action.Write(key, value) } + Action.Check
        is Puzzle.Connections -> puzzle.groups.map { Action.GroupTerms(it.terms) }
    }
}
