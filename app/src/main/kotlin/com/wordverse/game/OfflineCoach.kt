package com.wordverse.game

import com.wordverse.engine.*

data class CoachRecommendation(
    val mode: Mode,
    val title: String,
    val reason: String,
    val suggestedGuessLength: Int
)

data class BoardTip(
    val headline: String,
    val detail: String
)

object OfflineCoach {

    fun playerLevel(results: List<SavedResult>): Int {
        val xp = results.sumOf { it.xp.toLong() }
        return (1L + xp / 100L).toInt()
    }

    fun xpIntoLevel(results: List<SavedResult>): Int {
        val xp = results.sumOf { it.xp.toLong() }
        return (xp % 100L).toInt()
    }

    fun suggestedGuessLength(results: List<SavedResult>): Int {
        val guessWins = results.filter { it.mode == Mode.GUESS.name }
        if (guessWins.size < 2) return 4
        val avgStars = guessWins.map { it.stars }.average()
        return when {
            guessWins.size >= 8 && avgStars >= 2.6 -> 6
            guessWins.size >= 4 && avgStars >= 2.2 -> 5
            else -> 5
        }
    }

    fun recommendPractice(results: List<SavedResult>, currentStreak: Int): CoachRecommendation {
        val length = suggestedGuessLength(results)
        val counts = Mode.entries.associateWith { mode -> results.count { it.mode == mode.name } }
        val unplayed = Mode.entries.firstOrNull { counts.getValue(it) == 0 }
        if (unplayed != null) {
            return CoachRecommendation(
                mode = unplayed,
                title = "Try ${unplayed.label}",
                reason = "You haven't logged a win in ${unplayed.label} yet.",
                suggestedGuessLength = length
            )
        }
        val lowestMode = Mode.entries.minBy { mode ->
            val modeResults = results.filter { it.mode == mode.name }
            modeResults.map { it.stars }.average()
        }
        val lowestAvg = results.filter { it.mode == lowestMode.name }.map { it.stars }.average()
        if (lowestAvg < 2.5) {
            return CoachRecommendation(
                mode = lowestMode,
                title = "Master ${lowestMode.label}",
                reason = "Boost your ${"%.1f".format(lowestAvg)}★ average with a clean run.",
                suggestedGuessLength = length
            )
        }
        val balanced = Mode.entries.minBy { counts.getValue(it) }
        val note = if (currentStreak > 0) "Keep your $currentStreak-day momentum sharp." else "Great balance across all modes."
        return CoachRecommendation(
            mode = balanced,
            title = "Warm up: ${balanced.label}",
            reason = note,
            suggestedGuessLength = length
        )
    }

    fun analyzeBoard(game: LoadedGame): BoardTip {
        val state = game.state
        return when (val puzzle = game.puzzle) {
            is Puzzle.Connect -> {
                val remaining = puzzle.entries.filter { it.answer !in state.found }
                val shortest = remaining.minByOrNull { it.answer.length }
                when {
                    remaining.isEmpty() -> BoardTip("Board complete!", "All target words solved.")
                    shortest != null -> BoardTip(
                        "${remaining.size} words left",
                        "Look for a ${shortest.answer.length}-letter word. Bonus words found: ${state.bonus.size}/5."
                    )
                    else -> BoardTip("Keep connecting", "Swipe letters on the wheel to uncover hidden words.")
                }
            }
            is Puzzle.Guess -> {
                val attemptsLeft = (puzzle.attempts - state.guesses.size).coerceAtLeast(0)
                val marks = keyboardMarks(state.guesses)
                val confirmed = marks.filterValues { it == Mark.EXACT || it == Mark.PRESENT }.keys.sorted()
                val untriedVowels = listOf('A', 'E', 'I', 'O', 'U').filter { it !in marks }
                when {
                    state.guesses.isEmpty() -> BoardTip(
                        "Smart opener",
                        "Start with a ${puzzle.answer.length}-letter word rich in common vowels (${untriedVowels.joinToString(", ")})."
                    )
                    confirmed.isNotEmpty() -> BoardTip(
                        "$attemptsLeft guesses left",
                        "Active letters: ${confirmed.joinToString(" · ")}. " +
                            if (untriedVowels.isNotEmpty()) "Untried vowels: ${untriedVowels.joinToString(", ")}."
                            else "All vowels tested."
                    )
                    else -> BoardTip(
                        "$attemptsLeft guesses left",
                        if (untriedVowels.isNotEmpty()) "Try testing vowels: ${untriedVowels.joinToString(", ")}."
                        else "Focus on common consonants like R, S, T, L, N."
                    )
                }
            }
            is Puzzle.Search -> {
                val targets = puzzle.placements.map(Placement::word).distinct()
                val remaining = targets.filter { it !in state.found }.sortedBy { it.length }
                if (remaining.isEmpty()) BoardTip("All words found!", "Great scan across ${puzzle.theme}.")
                else BoardTip(
                    "${remaining.size} words remaining",
                    "Shortest target: ${remaining.first()} (${remaining.first().length} letters). Words can run diagonally or backward."
                )
            }
            is Puzzle.Crossword -> {
                val solvedChars = state.letters.size
                val totalChars = solution(puzzle.entries).size
                val pct = if (totalChars == 0) 0 else (solvedChars * 100 / totalChars)
                if (solvedChars < totalChars) BoardTip(
                    "$pct% filled ($solvedChars/$totalChars cells)",
                    "Use intersecting Across and Down letters to verify tricky clues before pressing Check."
                ) else BoardTip(
                    "Grid filled!",
                    "Tap Check to verify your crossword solution."
                )
            }
            is Puzzle.Connections -> {
                val mistakesLeft = (4 - state.wrongGroups.size).coerceAtLeast(0)
                val groupsLeft = 4 - state.groups.size
                when {
                    mistakesLeft == 1 -> BoardTip(
                        "Final life remaining",
                        "Double-check all 4 words share one exact category before submitting."
                    )
                    state.connectionHint.isNotEmpty() -> BoardTip(
                        "Hint pair active",
                        "Pair ${state.connectionHint.sorted().joinToString(" + ")} with two more matching words."
                    )
                    else -> BoardTip(
                        "$groupsLeft categories left · $mistakesLeft mistakes left",
                        "Watch for words that could fit multiple themes and lock in the clearest 4-word set first."
                    )
                }
            }
        }
    }

    fun encouragementForWin(result: Result, streakDays: Int): String = when {
        result.stars == 3 && streakDays >= 3 -> "Flawless solve! Your $streakDays-day streak is unstoppable."
        result.stars == 3 -> "3-star mastery with zero wasted moves!"
        result.stars == 2 -> "Clean victory! Fewer hints will push this to 3 stars."
        else -> "Puzzle cleared! Try a quick Practice round to sharpen this mode."
    }
}
