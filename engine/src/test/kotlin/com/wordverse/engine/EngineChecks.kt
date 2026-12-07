package com.wordverse.engine

object EngineChecks {
    private val tests = linkedMapOf<String, () -> Unit>(
        "Guess scores duplicate letters in two passes" to ::guessDuplicates,
        "Guess rejects invalid input and improves keyboard states" to ::guessValidation,
        "Guess fails after the final attempt and rejects terminal actions" to ::guessLoss,
        "Connect uses distinct repeated-letter tile IDs and separates bonus words" to ::connect,
        "Search accepts reversed diagonal paths and rejects repeat" to ::search,
        "Crossword stores one value per crossing and checks only explicit submission" to ::crossword,
        "Connections rejects repeated misses without draining the budget" to ::connectionsLoss,
        "Connections solves unordered sets and replays all four matches" to ::connectionsWin,
        "Hints change only an eligible active session per mode" to ::hints,
        "Corrupt replay, extreme coordinates and invalid layouts are rejected" to ::corruption,
        "Economy refuses an unaffordable or nonpositive debit" to ::economy,
        "All five generators validate and solve across 1,000 seeds" to ::properties
    )
    @JvmStatic
    fun main(args: Array<String>) {
        var failures = 0
        tests.forEach { (name, test) ->
            try { test(); println("PASS $name") }
            catch (error: Throwable) { failures++; System.err.println("FAIL $name"); error.printStackTrace() }
        }
        check(failures == 0) { "$failures of ${tests.size} checks failed" }
        println("${tests.size} checks passed")
    }

    fun cases(): Map<String, () -> Unit> = tests.toMap()

    private fun guessDuplicates() {
        check(scoreGuess("APPLE", "ALLEY") ==
            listOf(Mark.EXACT, Mark.PRESENT, Mark.ABSENT, Mark.PRESENT, Mark.ABSENT))
        check(scoreGuess("APPLE", "PUPPY") ==
            listOf(Mark.PRESENT, Mark.ABSENT, Mark.EXACT, Mark.ABSENT, Mark.ABSENT))
    }

    private fun guessValidation() {
        val puzzle = Puzzle.Guess("APPLE", setOf("APPLE", "ALLEY", "PEACH"))
        val start = Engine.initial(puzzle)
        check(Engine.reduce(puzzle, start, Action.Guess("APPL")).rejection == Rejection.INCOMPLETE)
        check(Engine.reduce(puzzle, start, Action.Guess("ABCDE")).rejection == Rejection.INVALID)
        val actions = listOf(Action.Guess(" alley "), Action.Guess("PEACH"), Action.Guess("apple"))
        val won = rounds(puzzle, actions)
        check(won.status == Status.WON && won.guesses.size == 3)
        val keys = keyboardMarks(won.guesses)
        check(keys['L'] == Mark.EXACT && keys['Y'] == Mark.ABSENT && keys['H'] == Mark.ABSENT)
    }

    private fun guessLoss() {
        val words = listOf("CHAIR", "ALLEY", "PEACH", "GRAPE", "CLOUD", "CRANE")
        val puzzle = Puzzle.Guess("APPLE", (words + "APPLE").toSet())
        val state = rounds(puzzle, words.map(Action::Guess))
        check(state.status == Status.LOST)
        check(Engine.reduce(puzzle, state, Action.Guess("APPLE")).rejection == Rejection.TERMINAL)
    }

    private fun connect() {
        val puzzle = Puzzle.Connect("TREEF", listOf(Entry("TREE", "Form a word", Cell(0, 0)),
            Entry("REEF", "Form a word", Cell(0, 1), true)), setOf("FREE"))
        val start = Engine.initial(puzzle)
        check(Engine.reduce(puzzle, start, Action.Connect(listOf(0, 1, 2, 2))).rejection == Rejection.INVALID)
        val bonus = Engine.reduce(puzzle, start, Action.Connect(listOf(4, 1, 2, 3)))
        check(bonus.event == Event.BONUS && bonus.session.bonus == setOf("FREE") && bonus.session.found.isEmpty())
        val won = rounds(puzzle, listOf(Action.Connect(listOf(0, 1, 2, 3)), Action.Connect(listOf(1, 2, 3, 4))))
        check(won.status == Status.WON && won.letters[Cell(0, 1)] == 'R')
    }

    private fun search() {
        val forward = listOf(Cell(0, 0), Cell(1, 1), Cell(2, 2))
        val puzzle = Puzzle.Search("Forest", listOf("OABC", "DAEF", "GHKI", "JLMN"),
            listOf(Placement("OAK", forward), Placement("JLM", path(Cell(3, 0), Cell(3, 2)))))
        val found = Engine.reduce(puzzle, Engine.initial(puzzle), Action.Find(forward.last(), forward.first()))
        check(found.event == Event.ACCEPTED && found.session.found == setOf("OAK"))
        check(Engine.reduce(puzzle, found.session, Action.Find(forward.first(), forward.last())).rejection == Rejection.REPEATED)
        check(Engine.reduce(puzzle, found.session, Action.Find(Cell(0, 0), Cell(2, 1))).rejection == Rejection.INVALID)
    }

    private fun crossword() {
        val puzzle = Puzzle.Crossword("Nature", listOf(Entry("TREE", "Tall plant", Cell(0, 0)),
            Entry("REEF", "A ridge under water", Cell(0, 1), true)))
        val actions = solution(puzzle.entries).map { (key, value) -> Action.Write(key, value) }
        val filled = rounds(puzzle, actions)
        check(filled.letters.size == 7 && filled.status == Status.ACTIVE)
        val wrong = Engine.reduce(puzzle, filled, Action.Write(Cell(0, 1), 'X')).session
        val checked = Engine.reduce(puzzle, wrong, Action.Check)
        check(checked.event == Event.INCORRECT && checked.session == wrong)
        check(rounds(puzzle, actions + Action.Check).status == Status.WON)
    }

    private fun connectionsLoss() {
        val puzzle = Catalog.create(Mode.CONNECTIONS, 8) as Puzzle.Connections
        val start = Engine.initial(puzzle)
        check(Engine.reduce(puzzle, start, Action.GroupTerms(setOf("A"))).rejection == Rejection.INCOMPLETE)
        val actions = (0..3).map { index ->
            Action.GroupTerms(puzzle.groups.mapIndexed { group, item -> item.terms.sorted()[if (group == 0) index else 0] }.toSet())
        }
        val bad = Engine.reduce(puzzle, start, actions.first())
        check(bad.session.wrongGroups.size == 1)
        check(Engine.reduce(puzzle, bad.session, actions.first()).rejection == Rejection.REPEATED)
        check(rounds(puzzle, actions).status == Status.LOST)
    }

    private fun connectionsWin() {
        val puzzle = Catalog.create(Mode.CONNECTIONS, 21) as Puzzle.Connections
        val actions = puzzle.groups.reversed().map { Action.GroupTerms(it.terms.sortedDescending().toSet()) }
        val won = rounds(puzzle, actions)
        check(won.status == Status.WON && won.groups.size == 4)
        check(Engine.result(puzzle, won) == Result(3, 30, 16))
    }

    private fun hints() {
        Mode.entries.forEach { mode ->
            val puzzle = Catalog.create(mode, 150)
            val state = rounds(puzzle, listOf(Action.Hint))
            check(state.hints == 1 && state.status == Status.ACTIVE)
            check(Engine.reduce(puzzle, state.copy(status = Status.LOST), Action.Hint).rejection == Rejection.TERMINAL)
            var current = state
            repeat(100) {
                val next = Engine.reduce(puzzle, current, Action.Hint)
                if (next.rejection == Rejection.NO_HINT) {
                    check(next.session == current)
                    return@forEach
                }
                current = next.session
            }
            error("Unbounded hint supply")
        }
    }

    private fun corruption() {
        check(path(Cell(Int.MIN_VALUE, 0), Cell(Int.MAX_VALUE, 0)).isEmpty())
        check(path(Cell(0, 0), Cell(0, 0)) == listOf(Cell(0, 0)))
        val crossword = Puzzle.Crossword("Bad", listOf(Entry("TREE", "A plant", Cell(0, 0)),
            Entry("LAKE", "A body of water", Cell(0, 1), true)))
        check(!Engine.validate(crossword))
        val guess = Puzzle.Guess("APPLE", setOf("APPLE"))
        check(runCatching { Replay.restore(guess, "x:invalid") }.isFailure)
        check(runCatching { Replay.restore(guess, "g:APPLE\ng:APPLE") }.isFailure)
    }

    private fun economy() {
        check(Economy.canSpend(25, 25))
        check(!Economy.canSpend(24, 25))
        check(!Economy.canSpend(Long.MAX_VALUE, 0))
        check(!Economy.canSpend(-1, 25))
    }

    private fun properties() {
        val fingerprints = Mode.entries.associateWith { mutableSetOf<Int>() }
        repeat(1000) { seed ->
            Mode.entries.forEach { mode ->
                val puzzle = Catalog.create(mode, seed.toLong())
                check(Engine.validate(puzzle)) { "Invalid $mode seed $seed" }
                fingerprints.getValue(mode).add(puzzle.hashCode())
                val actions = when (puzzle) {
                    is Puzzle.Guess -> listOf(Action.Guess(puzzle.answer))
                    is Puzzle.Connect -> puzzle.entries.map {
                        val ids = puzzle.letters.indices.toMutableSet()
                        Action.Connect(it.answer.map { letter -> ids.first { id -> puzzle.letters[id] == letter }.also(ids::remove) })
                    }
                    is Puzzle.Crossword -> solution(puzzle.entries).map { (cell, letter) -> Action.Write(cell, letter) } + Action.Check
                    is Puzzle.Connections -> puzzle.groups.map { Action.GroupTerms(it.terms) }
                    is Puzzle.Search -> puzzle.placements.distinctBy(Placement::word).map {
                        Action.Find(it.cells.last(), it.cells.first())
                    }
                }
                check(rounds(puzzle, actions).status == Status.WON) { "Unsolvable $mode seed $seed" }
            }
        }
        println("Distinct definition fingerprints in seeds 0–999: " + fingerprints.mapValues { it.value.size })
        check(fingerprints.all { it.value.size > 1 })
    }

    private fun rounds(puzzle: Puzzle, actions: List<Action>): Session {
        val recorded = actions.joinToString("\n", transform = Replay::encode)
        val live = actions.fold(Engine.initial(puzzle)) { state, action ->
            val reduction = Engine.reduce(puzzle, state, action)
            check(reduction.rejection == null && reduction.session != state) { "Unexpected reduction for $action: $reduction" }
            reduction.session
        }
        check(live == Replay.restore(puzzle, recorded))
        return live
    }
}
