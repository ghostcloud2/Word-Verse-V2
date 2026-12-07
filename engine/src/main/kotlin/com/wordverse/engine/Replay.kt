package com.wordverse.engine

object Replay {
    fun encode(action: Action): String = when (action) {
        is Action.Connect -> "c:" + action.tileIds.joinToString(",")
        is Action.Guess -> "g:" + normalized(action.word)
        is Action.Find -> "f:" + listOf(action.start.row, action.start.column, action.end.row, action.end.column).joinToString(",")
        is Action.Write -> "w:" + listOf(action.cell.row, action.cell.column, action.value ?: "").joinToString(",")
        is Action.GroupTerms -> "t:" + action.terms.map(::normalized).sorted().joinToString(",")
        Action.Hint -> "h:"
        Action.Check -> "k:"
    }

    fun decode(line: String): Action {
        require(line.length in 2..128 && line[1] == ':')
        val payload = line.substring(2)
        val fields = payload.split(',')
        return when (line[0]) {
            'c' -> Action.Connect(fields.map(String::toInt))
            'g' -> Action.Guess(payload.also { require(it.isWord()) })
            'f' -> {
                require(fields.size == 4)
                Action.Find(Cell(fields[0].toInt(), fields[1].toInt()), Cell(fields[2].toInt(), fields[3].toInt()))
            }
            'w' -> {
                require(fields.size == 3 && fields[2].length <= 1)
                Action.Write(Cell(fields[0].toInt(), fields[1].toInt()), fields[2].singleOrNull())
            }
            't' -> Action.GroupTerms(fields.onEach { require(it.isWord()) }.toSet())
            'h' -> Action.Hint.also { require(payload.isEmpty()) }
            'k' -> Action.Check.also { require(payload.isEmpty()) }
            else -> error("Unknown puzzle action")
        }
    }

    fun restore(puzzle: Puzzle, log: String): Session {
        require(log.length <= 128 * 2048) { "Action log too large" }
        return log.lineSequence().filter(String::isNotEmpty).fold(Engine.initial(puzzle)) { state, line ->
            val next = Engine.reduce(puzzle, state, decode(line))
            require(next.rejection == null && next.session != state) { "Action cannot be replayed" }
            next.session
        }
    }
}

object Economy {
    const val starter = 100
    const val completion = 10
    const val bonus = 2
    const val hint = 25
    fun canSpend(balance: Long, cost: Int): Boolean = cost > 0 && balance >= cost
}

