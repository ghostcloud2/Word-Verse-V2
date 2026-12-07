package com.wordverse.engine

import java.util.Locale
import kotlin.math.abs

enum class Mode(val label: String) {
    CONNECT("Word Connect"), GUESS("Word Guess"), SEARCH("Word Search"),
    CROSSWORD("Crossword"), CONNECTIONS("Word Connections")
}
enum class Status { ACTIVE, WON, LOST }
enum class Mark(val symbol: String) { ABSENT("×"), PRESENT("~"), EXACT("✓") }
enum class Event { ACCEPTED, BONUS, HINT, INCORRECT, WON, LOST, UPDATED }
enum class Rejection { INVALID, REPEATED, INCOMPLETE, TERMINAL, NO_HINT }
data class Cell(val row: Int, val column: Int) : Comparable<Cell> {
    override fun compareTo(other: Cell) = compareValuesBy(this, other, Cell::row, Cell::column)
}
data class Entry(val answer: String, val clue: String, val start: Cell, val down: Boolean = false) {
    val cells get() = answer.indices.map {
        Cell(start.row + if (down) it else 0, start.column + if (down) 0 else it)
    }
}
data class Group(val name: String, val explanation: String, val terms: Set<String>)
data class Placement(val word: String, val cells: List<Cell>)
data class GuessRow(val word: String, val marks: List<Mark>)

sealed interface Puzzle {
    val mode: Mode
    data class Connect(val letters: String, val entries: List<Entry>, val bonus: Set<String>) : Puzzle {
        override val mode = Mode.CONNECT
    }
    data class Guess(val answer: String, val dictionary: Set<String>, val attempts: Int = 6) : Puzzle {
        override val mode = Mode.GUESS
    }
    data class Search(val theme: String, val grid: List<String>, val placements: List<Placement>) : Puzzle {
        override val mode = Mode.SEARCH
    }
    data class Crossword(val theme: String, val entries: List<Entry>) : Puzzle {
        override val mode = Mode.CROSSWORD
    }
    data class Connections(val groups: List<Group>, val order: List<String>) : Puzzle {
        override val mode = Mode.CONNECTIONS
    }
}

sealed interface Action {
    data class Connect(val tileIds: List<Int>) : Action
    data class Guess(val word: String) : Action
    data class Find(val start: Cell, val end: Cell) : Action
    data class Write(val cell: Cell, val value: Char?) : Action
    data class GroupTerms(val terms: Set<String>) : Action
    data object Check : Action
    data object Hint : Action
}
data class Session(
    val status: Status = Status.ACTIVE,
    val found: Set<String> = emptySet(),
    val bonus: Set<String> = emptySet(),
    val guesses: List<GuessRow> = emptyList(),
    val letters: Map<Cell, Char> = emptyMap(),
    val groups: Set<Int> = emptySet(),
    val wrongGroups: Set<Set<String>> = emptySet(),
    val hints: Int = 0,
    val guessReveals: Map<Int, Char> = emptyMap(),
    val searchStarts: Set<Cell> = emptySet(),
    val searchPaths: Map<String, List<Cell>> = emptyMap(),
    val connectionHint: Set<String> = emptySet()
)
data class Reduction(val session: Session, val event: Event? = null, val rejection: Rejection? = null)
data class Result(val stars: Int, val xp: Int, val words: Int)
fun normalized(text: String): String = text.trim().uppercase(Locale.ROOT)
fun String.isWord() = isNotEmpty() && all { it in 'A'..'Z' }

fun path(start: Cell, end: Cell): List<Cell> {
    val rows = end.row.toLong() - start.row
    val columns = end.column.toLong() - start.column
    val distance = maxOf(abs(rows), abs(columns))
    if (distance > 64 || (rows != 0L && columns != 0L && abs(rows) != abs(columns))) return emptyList()
    return (0..distance.toInt()).map {
        Cell(start.row + it * rows.compareTo(0L), start.column + it * columns.compareTo(0L))
    }
}
fun solution(entries: List<Entry>): Map<Cell, Char> = entries.flatMap {
    it.cells.zip(it.answer.toList())
}.toMap()

fun scoreGuess(answer: String, guess: String): List<Mark> {
    require(answer.length == guess.length)
    val unused = mutableMapOf<Char, Int>()
    val marks = MutableList(answer.length) { Mark.ABSENT }
    for (index in answer.indices) {
        if (answer[index] == guess[index]) marks[index] = Mark.EXACT
        else unused[answer[index]] = (unused[answer[index]] ?: 0) + 1
    }
    for (index in guess.indices) {
        val remaining = unused[guess[index]] ?: 0
        if (marks[index] != Mark.EXACT && remaining > 0) {
            marks[index] = Mark.PRESENT
            unused[guess[index]] = remaining - 1
        }
    }
    return marks
}

fun keyboardMarks(rows: List<GuessRow>): Map<Char, Mark> = buildMap {
    rows.forEach { row ->
        row.word.toList().zip(row.marks).forEach { (letter, mark) ->
            if (mark > (get(letter) ?: Mark.ABSENT) || letter !in this) put(letter, mark)
        }
    }
}

