package com.wordverse.engine

object Engine {
    fun initial(puzzle: Puzzle): Session {
        require(validate(puzzle)) { "Invalid puzzle" }
        return Session()
    }

    fun validate(puzzle: Puzzle): Boolean = when (puzzle) {
        is Puzzle.Connect -> puzzle.letters.isWord() && puzzle.letters.length in 3..10 &&
            validLayout(puzzle.entries) &&
            (puzzle.entries.map(Entry::answer) + puzzle.bonus).all { it.length >= 3 && fits(it, puzzle.letters) } &&
            puzzle.entries.none { it.answer in puzzle.bonus }
        is Puzzle.Guess -> puzzle.answer in puzzle.dictionary && puzzle.answer.length in 4..7 &&
            puzzle.attempts in 4..8 && puzzle.dictionary.all(String::isWord)
        is Puzzle.Search -> puzzle.grid.size in 4..16 &&
            puzzle.grid.all { it.length == puzzle.grid.size && it.isWord() } &&
            puzzle.placements.isNotEmpty() && puzzle.placements.distinctBy { it.word to it.cells.toSet() }.size == puzzle.placements.size &&
            puzzle.placements.all { placement ->
                placement.word.length >= 2 && placement.word.isWord() &&
                    placement.cells.size == placement.word.length && placement.cells == path(placement.cells.first(), placement.cells.last()) &&
                    placement.cells.mapNotNull { cell -> puzzle.grid.getOrNull(cell.row)?.getOrNull(cell.column) }
                        .joinToString("") == placement.word
            }
        is Puzzle.Crossword -> puzzle.theme.isNotBlank() && validLayout(puzzle.entries)
        is Puzzle.Connections -> puzzle.groups.size == 4 && puzzle.groups.map(Group::name).toSet().size == 4 &&
            puzzle.groups.all { it.name.isNotBlank() && it.explanation.isNotBlank() && it.terms.size == 4 &&
                it.terms.all { term -> term == normalized(term) && term.isWord() } } &&
            puzzle.order.size == 16 && puzzle.order.toSet().size == 16 &&
            puzzle.order.toSet() == puzzle.groups.flatMap(Group::terms).toSet()
    }

    fun reduce(puzzle: Puzzle, state: Session, action: Action): Reduction {
        if (state.status != Status.ACTIVE) return reject(state, Rejection.TERMINAL)
        return when {
            action == Action.Hint -> hint(puzzle, state)
            puzzle is Puzzle.Connect && action is Action.Connect -> connect(puzzle, state, action)
            puzzle is Puzzle.Guess && action is Action.Guess -> guess(puzzle, state, action)
            puzzle is Puzzle.Search && action is Action.Find -> find(puzzle, state, action)
            puzzle is Puzzle.Crossword && action is Action.Write -> write(puzzle, state, action)
            puzzle is Puzzle.Crossword && action == Action.Check -> {
                if (state.letters == solution(puzzle.entries)) finish(state, Event.WON)
                else Reduction(state, Event.INCORRECT)
            }
            puzzle is Puzzle.Connections && action is Action.GroupTerms -> group(puzzle, state, action)
            else -> reject(state, Rejection.INVALID)
        }
    }

    private fun connect(puzzle: Puzzle.Connect, state: Session, action: Action.Connect): Reduction {
        val ids = action.tileIds
        if (ids.size < 3) return reject(state, Rejection.INCOMPLETE)
        if (ids.size > puzzle.letters.length || ids.distinct().size != ids.size ||
            ids.any { it !in puzzle.letters.indices }) return reject(state, Rejection.INVALID)
        val word = ids.map { puzzle.letters[it] }.joinToString("")
        if (word in state.found || word in state.bonus) return reject(state, Rejection.REPEATED)
        val entry = puzzle.entries.firstOrNull { it.answer == word }
        if (entry == null) {
            return if (word in puzzle.bonus) Reduction(state.copy(bonus = state.bonus + word), Event.BONUS)
            else reject(state, Rejection.INVALID)
        }
        val updated = state.copy(found = state.found + word, letters = state.letters + entry.cells.zip(word.toList()))
        return finish(updated, if (updated.found.size == puzzle.entries.size) Event.WON else Event.ACCEPTED)
    }

    private fun guess(puzzle: Puzzle.Guess, state: Session, action: Action.Guess): Reduction {
        val word = normalized(action.word)
        if (word.length != puzzle.answer.length) return reject(state, Rejection.INCOMPLETE)
        if (word !in puzzle.dictionary) return reject(state, Rejection.INVALID)
        if (state.guesses.any { it.word == word }) return reject(state, Rejection.REPEATED)
        val updated = state.copy(guesses = state.guesses + GuessRow(word, scoreGuess(puzzle.answer, word)))
        return finish(updated, when {
            word == puzzle.answer -> Event.WON
            updated.guesses.size >= puzzle.attempts -> Event.LOST
            else -> Event.UPDATED
        })
    }

    private fun find(puzzle: Puzzle.Search, state: Session, action: Action.Find): Reduction {
        val selection = path(action.start, action.end)
        val placement = puzzle.placements.firstOrNull { it.cells == selection || it.cells == selection.reversed() }
            ?: return reject(state, Rejection.INVALID)
        if (placement.word in state.found) return reject(state, Rejection.REPEATED)
        val updated = state.copy(found = state.found + placement.word,
            searchPaths = state.searchPaths + (placement.word to placement.cells))
        return finish(updated, if (updated.found.size == puzzle.placements.map(Placement::word).toSet().size)
            Event.WON else Event.ACCEPTED)
    }

    private fun write(puzzle: Puzzle.Crossword, state: Session, action: Action.Write): Reduction {
        val key = action.cell
        if (puzzle.entries.none { key in it.cells }) return reject(state, Rejection.INVALID)
        val value = action.value?.uppercaseChar()
        if (value != null && value !in 'A'..'Z') return reject(state, Rejection.INVALID)
        val next = if (value == null) state.letters - key else state.letters + (key to value)
        return if (next == state.letters) reject(state, Rejection.REPEATED)
        else Reduction(state.copy(letters = next), Event.UPDATED)
    }

    private fun group(puzzle: Puzzle.Connections, state: Session, action: Action.GroupTerms): Reduction {
        if (action.terms.size != 4) return reject(state, Rejection.INCOMPLETE)
        val terms = action.terms.map(::normalized).toSet()
        val available = puzzle.groups.indices.filter { it !in state.groups }.flatMap { puzzle.groups[it].terms }
        if (terms.size != 4 || !available.containsAll(terms)) return reject(state, Rejection.INVALID)
        val matched = puzzle.groups.indexOfFirst { it.terms == terms }
        if (matched >= 0) {
            val updated = state.copy(groups = state.groups + matched, connectionHint = emptySet())
            return finish(updated, if (updated.groups.size == 4) Event.WON else Event.ACCEPTED)
        }
        if (terms in state.wrongGroups) return reject(state, Rejection.REPEATED)
        val updated = state.copy(wrongGroups = state.wrongGroups + setOf(terms))
        return finish(updated, if (updated.wrongGroups.size == 4) Event.LOST else Event.INCORRECT)
    }

    private fun hint(puzzle: Puzzle, state: Session): Reduction {
        val updated = when (puzzle) {
            is Puzzle.Connect -> revealCell(puzzle.entries, state)
            is Puzzle.Crossword -> revealCell(puzzle.entries, state)
            is Puzzle.Guess -> puzzle.answer.indices.firstOrNull { index ->
                index !in state.guessReveals && state.guesses.none { it.marks[index] == Mark.EXACT }
            }?.let { state.copy(guessReveals = state.guessReveals + (it to puzzle.answer[it])) }
            is Puzzle.Search -> puzzle.placements.firstOrNull {
                it.word !in state.found && it.cells.first() !in state.searchStarts
            }?.let { state.copy(searchStarts = state.searchStarts + it.cells.first()) }
            is Puzzle.Connections -> if (state.connectionHint.isEmpty()) {
                puzzle.groups.indices.firstOrNull { it !in state.groups }?.let {
                    state.copy(connectionHint = puzzle.groups[it].terms.sorted().take(2).toSet())
                }
            } else null
        } ?: return reject(state, Rejection.NO_HINT)
        return Reduction(updated.copy(hints = state.hints + 1), Event.HINT)
    }

    private fun revealCell(entries: List<Entry>, state: Session): Session? {
        val cell = solution(entries).entries.sortedBy { it.key }.firstOrNull { state.letters[it.key] != it.value }
        return cell?.let { state.copy(letters = state.letters + (it.key to it.value)) }
    }

    private fun finish(state: Session, event: Event) = Reduction(state.copy(status = when (event) {
        Event.WON -> Status.WON
        Event.LOST -> Status.LOST
        else -> Status.ACTIVE
    }), event)
    private fun reject(state: Session, reason: Rejection) = Reduction(state, rejection = reason)

    fun result(puzzle: Puzzle, state: Session): Result {
        if (state.status != Status.WON) return Result(0, 0, 0)
        val errors = state.wrongGroups.size + (state.guesses.size - 1).coerceAtLeast(0)
        val stars = (3 - state.hints.coerceAtMost(2) - if (errors >= 3) 1 else 0).coerceAtLeast(1)
        val words = when (puzzle) {
            is Puzzle.Connect, is Puzzle.Search -> state.found.size + state.bonus.size
            is Puzzle.Crossword -> puzzle.entries.size
            is Puzzle.Connections -> 16
            is Puzzle.Guess -> 1
        }
        return Result(stars, 10 * stars, words)
    }
}

internal fun fits(word: String, letters: String): Boolean = word.isWord() &&
    word.groupingBy { it }.eachCount().all { (letter, count) -> letters.count { it == letter } >= count }

private fun validLayout(entries: List<Entry>): Boolean {
    if (entries.isEmpty() || entries.map(Entry::answer).distinct().size != entries.size ||
        entries.any { !it.answer.isWord() || it.answer.length < 2 || it.clue.isBlank() ||
            it.start.row !in 0..20 || it.start.column !in 0..20 ||
            it.cells.any { cell -> cell.row > 20 || cell.column > 20 } }) return false
    val occupied = entries.flatMap { entry -> entry.cells.mapIndexed { index, cell -> cell to (entry to entry.answer[index]) } }
        .groupBy({ it.first }, { it.second })
    if (occupied.values.any { matches ->
            matches.size > 2 || matches.map { it.second }.distinct().size != 1 ||
                matches.map { it.first.down }.distinct().size != matches.size
        }) return false
    for (entry in entries) {
        val end = entry.cells.last()
        val before = Cell(entry.start.row - if (entry.down) 1 else 0, entry.start.column - if (entry.down) 0 else 1)
        val after = Cell(end.row + if (entry.down) 1 else 0, end.column + if (entry.down) 0 else 1)
        if (before in occupied || after in occupied) return false
        for (cell in entry.cells.filter { occupied.getValue(it).size == 1 }) {
            val crossNeighbors = if (entry.down) listOf(cell.copy(column = cell.column - 1), cell.copy(column = cell.column + 1))
            else listOf(cell.copy(row = cell.row - 1), cell.copy(row = cell.row + 1))
            if (crossNeighbors.any { it in occupied }) return false
        }
    }
    val seen = mutableSetOf(entries.first())
    val queue = ArrayDeque(seen)
    while (queue.isNotEmpty()) {
        queue.removeFirst().cells.flatMap { occupied.getValue(it) }.forEach { (entry, _) ->
            if (seen.add(entry)) queue.addLast(entry)
        }
    }
    return seen.size == entries.size
}

