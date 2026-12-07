package com.wordverse.game

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.wordverse.engine.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerStoreRegressionTest {

    @Test
    fun transactionalCoinIntegrityAndSaveRestoreAcrossAllModes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PlayerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val store = PlayerStore(db)
            assertEquals(Economy.starter.toLong(), store.snapshot().balance)

            Mode.entries.forEachIndexed { slot, mode ->
                var game = store.start(RunKind.ADVENTURE, "adventure/v1", slot + 1, mode, 17_820L + (slot + 1) * 73, 5)
                val actions = solve(game.puzzle)
                actions.dropLast(1).forEach { action ->
                    game = store.apply(game.record.id, game.record.revision, action).game
                }
                // Simulate app restart restore
                val restoredStore = PlayerStore(db)
                game = checkNotNull(restoredStore.load(game.record.id))
                val rev = game.record.revision
                val last = actions.last()
                val committed = coroutineScope {
                    val a = async { restoredStore.apply(game.record.id, rev, last) }
                    val b = async { restoredStore.apply(game.record.id, rev, last) }
                    listOf(a.await(), b.await())
                }
                assertEquals(1, committed.count { it.reduction != null })
                val won = restoredStore.load(game.record.id)
                assertNotNull(won)
                assertEquals(Status.WON, won!!.state.status)
                assertEquals(Economy.completion, won.coins)
            }

            assertEquals((Economy.starter + 5 * Economy.completion).toLong(), store.snapshot().balance)
            assertEquals(5, store.snapshot().results.size)
        } finally {
            db.close()
        }
    }

    @Test
    fun hintsStopAtZeroBalanceWithoutCorruptingRevision() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PlayerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val store = PlayerStore(db)
            store.snapshot()
            val game = store.start(RunKind.PRACTICE, "practice/hint-test", 0, Mode.GUESS, 99L, 5)
            repeat(4) { rev ->
                store.apply(game.record.id, rev, Action.Hint)
            }
            val blocked = store.apply(game.record.id, 4, Action.Hint)
            assertEquals(4, blocked.game.state.hints)
            assertEquals(0L, store.snapshot().balance)
            assertEquals(4, store.load(game.record.id)?.record?.revision)
        } finally {
            db.close()
        }
    }

    private fun solve(puzzle: Puzzle): List<Action> = when (puzzle) {
        is Puzzle.Connect -> puzzle.entries.map { entry ->
            val remaining = puzzle.letters.indices.toMutableList()
            Action.Connect(entry.answer.map { ch ->
                remaining.first { puzzle.letters[it] == ch }.also { remaining.remove(it) }
            })
        }
        is Puzzle.Guess -> listOf(Action.Guess(puzzle.answer))
        is Puzzle.Search -> puzzle.placements.distinctBy { it.word }.map { Action.Find(it.cells.first(), it.cells.last()) }
        is Puzzle.Crossword -> solution(puzzle.entries).map { (cell, ch) -> Action.Write(cell, ch) } + Action.Check
        is Puzzle.Connections -> puzzle.groups.map { Action.GroupTerms(it.terms) }
    }
}
