package com.wordverse.game

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.wordverse.engine.Action
import com.wordverse.engine.Catalog
import com.wordverse.engine.Event
import com.wordverse.engine.Mode
import com.wordverse.engine.Rejection
import com.wordverse.engine.Status
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class Screen(val title: String) {
    WELCOME("Welcome"), HOME("Home"), ADVENTURE("Adventure Map"), GAME("Game"), DAILY("Daily Challenge"),
    MARATHON("Word Marathon"), RESULT("Level Complete!"), HINT("Need a Hint?"), ADS("Bonus Rewards"),
    SHOP("Coin Shop"), PLUS("WordVerse Plus"), LEADERBOARD("Leaderboard"), ACHIEVEMENTS("Achievements"),
    PROFILE("Player Profile"), SETTINGS("Settings"), HELP("Privacy & support")
}

data class WinCelebration(
    val leveledUpTo: Int? = null,
    val unlockedChapter: Int? = null
)

data class GameUi(
    val ready: Boolean = false,
    val screen: Screen = Screen.HOME,
    val settings: PlayerSettings = PlayerSettings(),
    val snapshot: PlayerSnapshot = PlayerSnapshot(0, emptyList(), null),
    val game: LoadedGame? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val loadFailed: Boolean = false,
    val shakeNonce: Long = 0L,
    val celebration: WinCelebration? = null
)

class GameViewModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val database = PlayerDatabase.open(application)
    private val store = PlayerStore(database)
    private val preferences = Preferences(application)
    private val model = MutableStateFlow(GameUi())
    val ui: StateFlow<GameUi> = model
    private val signalSeq = AtomicLong(0L)
    private val events = MutableSharedFlow<FeedbackSignal>(extraBufferCapacity = 16)
    val feedback: SharedFlow<FeedbackSignal> = events

    private data class PendingMove(val sessionId: String, val screen: Screen, val action: Action)
    private val pending = ArrayDeque<PendingMove>()

    init {
        viewModelScope.launch {
            try {
                preferences.state.collect { settings -> model.value = model.value.copy(settings = settings) }
            } catch (_: IOException) {
                model.value = model.value.copy(message = "Could not read settings.")
            }
        }
        initialize()
    }

    fun signal(cue: FeedbackCue) {
        events.tryEmit(FeedbackSignal(signalSeq.incrementAndGet(), cue))
    }

    fun initialize() = perform {
        val destination = saved.get<String>("screen")?.let { name -> Screen.entries.firstOrNull { it.name == name } }
        val settings = preferences.state.firstValue()
        val game = saved.get<String>("session")?.let { store.load(it) }
        val snapshot = store.snapshot()
        val initial = when {
            settings.onboarding == 0 -> Screen.WELCOME
            destination in listOf(Screen.GAME, Screen.HINT, Screen.RESULT) && game == null -> Screen.HOME
            else -> destination ?: Screen.HOME
        }
        model.value = model.value.copy(
            ready = true, loadFailed = false, screen = initial, game = game,
            snapshot = snapshot, settings = settings
        )
    }

    fun navigate(screen: Screen) {
        saved["screen"] = screen.name
        model.value = model.value.copy(
            screen = screen,
            message = null,
            celebration = if (screen == Screen.RESULT) model.value.celebration else null
        )
    }

    fun welcome() = perform {
        preferences.welcome(1)
        signal(FeedbackCue.UI_POP)
        navigate(Screen.HOME)
    }

    fun rename(value: String) = perform { preferences.rename(value) }
    fun toggle(preference: Preference, value: Boolean) = perform { preferences.toggle(preference, value) }

    fun practice(mode: Mode, length: Int = 5) = perform {
        val previous = model.value.snapshot.resume
        if (previous?.kind == RunKind.PRACTICE.name && previous.mode == mode.name && previous.length == length) {
            open(checkNotNull(store.load(previous.id)))
        } else {
            val id = UUID.randomUUID()
            start(RunKind.PRACTICE, "practice/$id", 0, mode, id.mostSignificantBits, length)
        }
    }

    fun resume() = perform { model.value.snapshot.resume?.let { store.load(it.id) }?.let { open(it) } }

    fun adventure(level: Int) = perform {
        require(level in 1..Catalog.campaignSize)
        val unlocked = nextAdventure(model.value.snapshot.results)
        if (level <= unlocked) start(
            RunKind.ADVENTURE, "adventure/v1", level, Catalog.campaignMode(level),
            17_820L + level * 73
        )
    }

    fun daily() = perform {
        val date = today()
        val id = "daily/$date"
        val slot = nextSlot(model.value.snapshot.results, id)
        if (slot < Mode.entries.size) start(RunKind.DAILY, id, slot, Mode.entries[slot], date.toEpochDay() * 19 + slot)
    }

    fun marathon() = perform {
        val id = "marathon/${today()}"
        val slot = nextSlot(model.value.snapshot.results, id)
        if (slot < Mode.entries.size) start(RunKind.MARATHON, id, slot, Mode.entries[slot], today().toEpochDay() * 47 + slot)
    }

    fun retry() = perform {
        val record = model.value.game?.record ?: return@perform
        start(RunKind.valueOf(record.kind), record.runId, record.slot, Mode.valueOf(record.mode), record.seed, record.length)
    }

    fun next() {
        val record = model.value.game?.record ?: return navigate(Screen.HOME)
        when (RunKind.valueOf(record.kind)) {
            RunKind.PRACTICE -> practice(Mode.valueOf(record.mode), record.length)
            RunKind.ADVENTURE -> if (record.slot < Catalog.campaignSize) adventure(record.slot + 1) else navigate(Screen.ADVENTURE)
            RunKind.DAILY -> navigate(Screen.DAILY)
            RunKind.MARATHON -> navigate(Screen.MARATHON)
        }
    }

    fun action(action: Action) {
        val game = model.value.game ?: return
        if (model.value.busy && action !is Action.Write || pending.size >= 64) return
        pending.addLast(PendingMove(game.record.id, model.value.screen, action))
        drainMoves()
    }

    private fun drainMoves() {
        if (pending.isEmpty() || model.value.busy) return
        perform {
            while (pending.isNotEmpty()) {
                val move = pending.removeFirst()
                val game = model.value.game
                if (game?.record?.id == move.sessionId && model.value.screen == move.screen) {
                    applyMove(game, move)
                }
            }
        }
    }

    private suspend fun applyMove(old: LoadedGame, move: PendingMove) {
        val oldSnapshot = model.value.snapshot
        val oldLevel = OfflineCoach.playerLevel(oldSnapshot.results)
        val oldAdventure = nextAdventure(oldSnapshot.results)

        val commit = store.apply(old.record.id, old.record.revision, move.action)
        val newSnapshot = store.snapshot()
        val newLevel = OfflineCoach.playerLevel(newSnapshot.results)
        val newAdventure = nextAdventure(newSnapshot.results)

        val event = commit.reduction?.event
        val rejection = commit.reduction?.rejection

        val celebration = if (event == Event.WON) {
            val chapterUnlocked = if (newAdventure > oldAdventure && (newAdventure - 1) % 5 == 0) {
                (newAdventure - 1) / 5 + 1
            } else null
            val levelUp = if (newLevel > oldLevel) newLevel else null
            if (levelUp != null || chapterUnlocked != null) WinCelebration(levelUp, chapterUnlocked) else null
        } else null

        val shouldShake = event == Event.INCORRECT || rejection == Rejection.INVALID
        model.value = model.value.copy(
            game = commit.game,
            snapshot = newSnapshot,
            shakeNonce = if (shouldShake) model.value.shakeNonce + 1 else model.value.shakeNonce,
            celebration = celebration ?: model.value.celebration
        )

        if (model.value.screen == move.screen) {
            if (event == Event.WON || event == Event.LOST) navigate(Screen.RESULT)
            else if (event == Event.HINT) navigate(Screen.GAME)
        }

        model.value = model.value.copy(
            message = commit.notice ?: when (rejection) {
                Rejection.INVALID -> if (old.puzzle.mode == Mode.GUESS) "This word is outside the starter dictionary." else "That selection does not match."
                Rejection.REPEATED -> "You already tried that."
                Rejection.INCOMPLETE -> "Finish the selection first."
                Rejection.TERMINAL -> "This puzzle has ended."
                Rejection.NO_HINT -> "All available clues for this puzzle have been revealed."
                null -> when (event) {
                    Event.INCORRECT -> if (old.puzzle.mode == Mode.CROSSWORD) "Some letters are missing or incorrect." else "These words do not form a group."
                    Event.BONUS -> if (commit.game.state.bonus.size <= 5 && old.record.kind != RunKind.DAILY.name)
                        "Bonus word discovered" else "Extra word discovered"
                    else -> null
                }
            }
        )

        when {
            celebration?.leveledUpTo != null -> signal(FeedbackCue.LEVEL_UP)
            event != null -> signal(event.toCue())
            rejection == Rejection.INVALID || rejection == Rejection.INCOMPLETE -> signal(FeedbackCue.WORD_INCORRECT)
        }
    }

    fun adEarned(id: String) {
        if (!BuildConfig.DEBUG) return
        viewModelScope.launch {
            try {
                store.grantConfirmedTestAd(id)
                model.value = model.value.copy(snapshot = store.snapshot(), message = "Test ad reward credited.")
                signal(FeedbackCue.WORD_BONUS)
            } catch (_: SQLiteException) {
                model.value = model.value.copy(message = "Could not save the test ad reward.")
            }
        }
    }

    private suspend fun start(kind: RunKind, run: String, slot: Int, mode: Mode, seed: Long, length: Int = 5) {
        open(store.start(kind, run, slot, mode, seed, length))
    }

    private suspend fun open(game: LoadedGame) {
        saved["session"] = game.record.id
        model.value = model.value.copy(game = game, snapshot = store.snapshot(), celebration = null)
        navigate(if (game.state.status == Status.ACTIVE) Screen.GAME else Screen.RESULT)
    }

    private fun perform(operation: suspend () -> Unit) {
        if (model.value.busy) return
        model.value = model.value.copy(busy = true, message = null)
        viewModelScope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (_: SQLiteException) {
                unavailable("Storage is unavailable. Check available space and try again.")
            } catch (_: IOException) {
                unavailable("Could not read or write local data. Try again.")
            } catch (_: IllegalArgumentException) {
                recoverSave()
            } catch (_: IllegalStateException) {
                recoverSave()
            } finally {
                model.value = model.value.copy(busy = false)
                drainMoves()
            }
        }
    }

    private fun recoverSave() {
        saved.remove<String>("session")
        saved.remove<String>("screen")
        unavailable("This save could not be restored. A new puzzle can be started.")
    }

    private fun unavailable(message: String) {
        model.value = model.value.copy(message = message, loadFailed = !model.value.ready)
    }
}

private suspend fun <T> kotlinx.coroutines.flow.Flow<T>.firstValue() = first()
fun today(): LocalDate = LocalDate.now(ZoneOffset.UTC)
fun nextSlot(results: List<SavedResult>, run: String): Int =
    (0 until Mode.entries.size).firstOrNull { slot -> results.none { it.runId == run && it.slot == slot } }
        ?: Mode.entries.size

fun nextAdventure(results: List<SavedResult>): Int =
    (1..Catalog.campaignSize).firstOrNull { slot -> results.none { it.runId == "adventure/v1" && it.slot == slot } }
        ?: Catalog.campaignSize

fun streak(results: List<SavedResult>, date: LocalDate = today()): Int {
    val days = results.filter { it.kind == RunKind.DAILY.name }.groupingBy { it.runId }.eachCount()
        .filterValues { it == Mode.entries.size }.keys
    var cursor = if ("daily/$date" in days) date else date.minusDays(1)
    var length = 0
    while ("daily/$cursor" in days) {
        length++
        cursor = cursor.minusDays(1)
    }
    return length
}
