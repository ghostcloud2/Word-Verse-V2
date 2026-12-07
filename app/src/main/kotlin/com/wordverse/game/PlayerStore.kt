package com.wordverse.game

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import com.wordverse.engine.Action
import com.wordverse.engine.Catalog
import com.wordverse.engine.Economy
import com.wordverse.engine.Engine
import com.wordverse.engine.Event
import com.wordverse.engine.Mode
import com.wordverse.engine.Puzzle
import com.wordverse.engine.Reduction
import com.wordverse.engine.Replay
import com.wordverse.engine.Session
import com.wordverse.engine.Status
import kotlinx.coroutines.flow.map
import java.util.UUID

enum class RunKind { PRACTICE, ADVENTURE, DAILY, MARATHON }

@Entity(tableName = "sessions", indices = [Index("runId"), Index("updated")])
data class SavedGame(
    @PrimaryKey val id: String,
    val runId: String,
    val kind: String,
    val mode: String,
    val seed: Long,
    val slot: Int,
    val length: Int,
    val catalogVersion: Int = Catalog.version,
    val revision: Int = 0,
    val actions: String = "",
    val status: String = Status.ACTIVE.name,
    val updated: Long = System.currentTimeMillis()
) {
    fun puzzle(): Puzzle {
        require(catalogVersion == Catalog.version) { "Unknown starter catalog version" }
        return Catalog.create(Mode.valueOf(mode), seed, length)
    }
}
@Entity(tableName = "wallet")
data class CoinEntry(@PrimaryKey val id: String, val delta: Long)

@Entity(tableName = "results",
    foreignKeys = [ForeignKey(entity = SavedGame::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index(value = ["sessionId"], unique = true), Index(value = ["runId", "slot"], unique = true)])
data class SavedResult(
    @PrimaryKey val id: String,
    val sessionId: String,
    val runId: String,
    val kind: String,
    val mode: String,
    val slot: Int,
    val stars: Int,
    val xp: Int,
    val words: Int,
    val coins: Int,
    val hints: Int
)

@Dao
interface PlayerDao {
    @Query("SELECT * FROM sessions WHERE id = :id") suspend fun session(id: String): SavedGame?
    @Query("SELECT * FROM sessions WHERE runId = :run AND slot = :slot AND status = 'ACTIVE' ORDER BY updated DESC LIMIT 1")
    suspend fun active(run: String, slot: Int): SavedGame?
    @Query("SELECT * FROM sessions WHERE status = 'ACTIVE' ORDER BY updated DESC LIMIT 1") suspend fun resume(): SavedGame?
    @Insert suspend fun insert(session: SavedGame)
    @Update suspend fun update(session: SavedGame)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun credit(entry: CoinEntry): Long
    @Query("SELECT COALESCE(SUM(delta), 0) FROM wallet") suspend fun balance(): Long
    @Query("SELECT * FROM results ORDER BY rowid") suspend fun results(): List<SavedResult>
    @Query("SELECT * FROM results WHERE runId = :run AND slot = :slot") suspend fun result(run: String, slot: Int): SavedResult?
    @Query("SELECT * FROM results WHERE sessionId = :id") suspend fun resultForSession(id: String): SavedResult?
    @Insert suspend fun insert(result: SavedResult)
}

@Database(entities = [SavedGame::class, CoinEntry::class, SavedResult::class], version = 1, exportSchema = true)
abstract class PlayerDatabase : RoomDatabase() {
    abstract fun player(): PlayerDao

    companion object {
        fun open(context: Context): PlayerDatabase =
            Room.databaseBuilder(context.applicationContext, PlayerDatabase::class.java, "wordverse.db").build()
    }
}

data class LoadedGame(val record: SavedGame, val puzzle: Puzzle, val state: Session, val coins: Int = 0)
data class PlayerSnapshot(val balance: Long, val results: List<SavedResult>, val resume: SavedGame?)
data class Commit(val game: LoadedGame, val reduction: Reduction? = null, val notice: String? = null)

class PlayerStore(private val database: PlayerDatabase) {
    private val dao = database.player()

    suspend fun snapshot(): PlayerSnapshot = database.withTransaction {
        dao.credit(CoinEntry("starter-v1", Economy.starter.toLong()))
        PlayerSnapshot(dao.balance(), dao.results(), dao.resume())
    }

    suspend fun start(kind: RunKind, runId: String, slot: Int, mode: Mode, seed: Long, length: Int): LoadedGame =
        database.withTransaction {
            val current = dao.active(runId, slot)
            if (current != null) hydrate(current)
            else {
                val record = SavedGame(UUID.randomUUID().toString(), runId, kind.name, mode.name, seed, slot, length)
                val game = hydrate(record)
                dao.insert(record)
                game
            }
        }

    suspend fun load(id: String): LoadedGame? = database.withTransaction { dao.session(id)?.let { hydrate(it) } }

    suspend fun grantConfirmedTestAd(eventId: String) = database.withTransaction {
        dao.credit(CoinEntry("test-ad/$eventId", 50))
    }

    suspend fun apply(id: String, revision: Int, action: Action): Commit = database.withTransaction {
        val game = hydrate(checkNotNull(dao.session(id)))
        if (game.record.revision != revision) return@withTransaction Commit(game, notice = "Game updated. Try again.")
        if (game.record.revision >= 2048) return@withTransaction Commit(game, notice = "This save reached its move limit.")
        val reduced = Engine.reduce(game.puzzle, game.state, action)
        if (reduced.session == game.state) return@withTransaction Commit(game, reduced)
        val record = game.record.copy(
            actions = game.record.actions + Replay.encode(action) + "\n",
            revision = game.record.revision + 1, status = reduced.session.status.name, updated = System.currentTimeMillis()
        )
        if (reduced.event == Event.HINT) {
            if (!Economy.canSpend(dao.balance(), Economy.hint)) {
                return@withTransaction Commit(game, notice = "You need ${Economy.hint} coins for a hint.")
            }
            check(dao.credit(CoinEntry("hint/${record.id}/${record.revision}", -Economy.hint.toLong())) != -1L)
        }
        if (reduced.event == Event.BONUS && reduced.session.bonus.size <= 5 && record.kind != RunKind.DAILY.name) {
            val word = (reduced.session.bonus - game.state.bonus).single()
            dao.credit(CoinEntry("bonus/${record.runId}/${record.slot}/$word", Economy.bonus.toLong()))
        }
        var earned = 0
        dao.update(record)
        if (reduced.event == Event.WON && dao.result(record.runId, record.slot) == null) {
            val result = Engine.result(game.puzzle, reduced.session)
            earned = if (record.kind == RunKind.DAILY.name) 0 else Economy.completion
            if (earned > 0) check(dao.credit(CoinEntry("completion/${record.runId}/${record.slot}", earned.toLong())) != -1L)
            dao.insert(SavedResult("${record.runId}/${record.slot}", record.id, record.runId, record.kind,
                record.mode, record.slot, result.stars, result.xp, result.words, earned, reduced.session.hints))
        }
        Commit(LoadedGame(record, game.puzzle, reduced.session, earned), reduced)
    }

    private suspend fun hydrate(record: SavedGame): LoadedGame {
        val puzzle = record.puzzle()
        val session = Replay.restore(puzzle, record.actions)
        require(session.status.name == record.status) { "Save state does not match its history" }
        return LoadedGame(record, puzzle, session, dao.resultForSession(record.id)?.coins ?: 0)
    }
}

data class PlayerSettings(
    val onboarding: Int = 0,
    val music: Boolean = true,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val reducedMotion: Boolean = false,
    val name: String = "Explorer",
    val lightMode: Boolean = false
)

enum class Preference(val title: String) {
    MUSIC("Music"),
    SOUND("Sound effects"),
    HAPTICS("Haptic feedback"),
    MOTION("Reduced motion"),
    LIGHT_THEME("Sunlit parchment theme")
}

private val Context.wordVersePreferences by preferencesDataStore("player_settings")

class Preferences(context: Context) {
    private val store = context.applicationContext.wordVersePreferences
    private val onboarding = intPreferencesKey("onboarding")
    private val name = stringPreferencesKey("name")
    private val toggles = Preference.entries.associateWith { booleanPreferencesKey(it.name) }
    val state = store.data.map { data ->
        PlayerSettings(
            onboarding = data[onboarding] ?: 0,
            music = data[toggles.getValue(Preference.MUSIC)] ?: true,
            sound = data[toggles.getValue(Preference.SOUND)] ?: true,
            haptics = data[toggles.getValue(Preference.HAPTICS)] ?: true,
            reducedMotion = data[toggles.getValue(Preference.MOTION)] ?: false,
            name = data[name] ?: "Explorer",
            lightMode = data[toggles.getValue(Preference.LIGHT_THEME)] ?: false
        )
    }
    suspend fun welcome(version: Int) { store.edit { it[onboarding] = version } }
    suspend fun rename(value: String) { store.edit { it[name] = value.trim().take(24).ifBlank { "Explorer" } } }
    suspend fun toggle(preference: Preference, value: Boolean) { store.edit { it[toggles.getValue(preference)] = value } }
}

