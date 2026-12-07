package com.wordverse.engine

import kotlin.random.Random

object Catalog {
    const val version = 1
    const val campaignSize = 30
    val worlds = listOf("Forest", "Island", "Mountains", "Desert", "Garden", "Space")

    private val connectPacks = listOf(
        "TREEF" to listOf("TREE", "REEF", "FREE", "FEET", "FRET", "TEE", "REF"),
        "STONE" to listOf("STONE", "NOTES", "TONE", "NOTE", "NEST", "SENT", "SET", "ONE", "TEN", "TON", "NET"),
        "PLANE" to listOf("PLANE", "PANEL", "LANE", "LEAN", "PLAN", "PALE", "LEAP", "APE", "PAN", "PEN"),
        "CRATE" to listOf("CRATE", "TRACE", "REACT", "CARE", "RACE", "TEAR", "RATE", "ACE", "ART", "CAT", "EAR", "TEA"),
        "SHORE" to listOf("SHORE", "HORSE", "SHOE", "ROSE", "HOSE", "HERO", "HER", "ORE", "ROE", "SHE"),
        "HEART" to listOf("HEART", "EARTH", "HATER", "HARE", "HEAT", "HATE", "TEAR", "RATE", "ART", "EAR", "TEA")
    )
    private val guessAnswers = listOf("APPLE", "CHAIR", "CLOUD", "PEACH", "RIVER", "SLATE", "STONE", "TIGER",
        "PLANE", "SHORE", "HEART", "CRATE", "GRAPE", "ALLEY", "BERRY", "TRAIL", "SHELL", "OCEAN", "LIGHT",
        "ROSE", "TREE", "REEF", "WAVE", "SAND", "LAKE", "MINT", "POND", "LEAF",
        "GARDEN", "FOREST", "ISLAND", "VALLEY", "DESERT", "PLANET", "FLOWER", "MARBLE",
        "MORNING", "CANYONS", "LANTERN", "PATHWAY", "GARDENS", "ORCHARD")
    private val dictionary = (guessAnswers + connectPacks.flatMap { it.second } +
        listOf("CRANE", "RAISE", "ROAST", "LEAST", "SNAKE", "AUDIO", "ADIEU", "ARISE", "ABOUT",
            "SPARE", "STARE", "STORE", "BOARD", "BREAD", "MOUSE", "MUSIC", "WORLD", "WORDS")).toSet()
    private val searchPacks = listOf(
        "Tropical Island" to listOf("OCEAN", "ISLAND", "CORAL", "REEF", "BEACH", "PALM", "SHELL", "BOAT", "DIVE", "SUNSET"),
        "Woodland" to listOf("FOREST", "ACORN", "MOSS", "FERN", "OWL", "PINE", "TRAIL", "BROOK", "DEER", "BIRCH"),
        "Mountain Lake" to listOf("SUMMIT", "VALLEY", "LAKE", "RIDGE", "TRAIL", "CLIFF", "PINE", "SNOW", "CLOUD", "STONE"),
        "Night Sky" to listOf("ORBIT", "PLANET", "COMET", "MOON", "STAR", "NOVA", "DUST", "LUNAR", "SOLAR", "RING")
    )
    private val crossPacks = listOf(
        "Garden" to linkedMapOf("ROSE" to "Thorny plant with fragrant blooms", "SEED" to "Plant this to grow a flower",
            "DEW" to "Morning drops on grass", "STEM" to "Part that supports a flower",
            "MOSS" to "Soft green covering on a damp stone", "IRIS" to "Flower that shares its name with part of the eye"),
        "Tropical Island" to linkedMapOf("CORAL" to "Reef-building marine animal", "OCEAN" to "Expanse of salt water",
            "REEF" to "Ridge of rock or coral near the surface", "PALM" to "Tree with fronds",
            "SHELL" to "Hard covering of a mollusk", "ISLAND" to "Land surrounded by water"),
        "Night Sky" to linkedMapOf("ORBIT" to "Path around a celestial body", "COMET" to "Icy body that can form a bright tail",
            "STAR" to "Luminous ball of plasma", "MOON" to "Earth's natural satellite",
            "SOLAR" to "Relating to the Sun", "PLANET" to "Major body that orbits a star"),
        "Woodland" to linkedMapOf("ACORN" to "Nut of an oak", "PINE" to "Conifer with needles",
            "MOSS" to "Small green plant that grows in mats", "FERN" to "Plant that reproduces with spores and has fronds",
            "BIRCH" to "Tree often recognized by papery bark", "DEER" to "Hoofed woodland animal often with antlers")
    )
    private val groups = listOf(
        listOf(group("Planets", "Orbit the Sun", "MERCURY VENUS EARTH MARS"),
            group("Big cats", "Wild cats in the genus Panthera", "LION TIGER LEOPARD JAGUAR"),
            group("Musical instruments", "Played to make music", "PIANO GUITAR VIOLIN DRUMS"),
            group("Flowers", "Common garden flowers", "ROSE TULIP LILY ORCHID")),
        listOf(group("Citrus fruits", "Fruits with segmented flesh", "LEMON LIME ORANGE GRAPEFRUIT"),
            group("Hand tools", "Used to build or repair things", "HAMMER WRENCH CHISEL PLIERS"),
            group("Sea birds", "Birds associated with the sea", "TERN GULL PUFFIN ALBATROSS"),
            group("Gemstones", "Minerals valued in jewelry", "RUBY SAPPHIRE EMERALD DIAMOND")),
        listOf(group("Chess pieces", "Movable pieces on a chessboard", "BISHOP KNIGHT ROOK PAWN"),
            group("Cloud types", "Names used to classify clouds", "CIRRUS STRATUS CUMULUS NIMBUS"),
            group("Kitchen utensils", "Tools for preparing or serving food", "LADLE WHISK SPATULA TONGS"),
            group("Building materials", "Common materials used to build", "BRICK CONCRETE TIMBER STEEL")),
        listOf(group("Bread styles", "Types of bread", "BAGUETTE CIABATTA PITA NAAN"),
            group("Classical elements", "The classical Greek set", "EARTH WATER AIR FIRE"),
            group("Winter sports", "Sports featured at the Winter Olympics", "CURLING LUGE BIATHLON BOBSLEIGH"),
            group("Punctuation", "Marks that structure written text", "COMMA COLON PERIOD APOSTROPHE"))
    )

    fun create(mode: Mode, seed: Long, guessLength: Int = 5): Puzzle {
        val random = Random(seed)
        return when (mode) {
            Mode.CONNECT -> {
                val pack = connectPacks.random(random)
                val entries = layout(pack.second.filter { it.length >= 4 }.associateWith { "Form this word" }, random)
                Puzzle.Connect(pack.first.toList().shuffled(random).joinToString(""), entries,
                    pack.second.toSet() - entries.map(Entry::answer).toSet())
            }
            Mode.GUESS -> Puzzle.Guess(guessAnswers.filter { it.length == guessLength }.ifEmpty {
                guessAnswers.filter { it.length == 5 }
            }.random(random), dictionary)
            Mode.SEARCH -> {
                val pack = searchPacks.random(random)
                search(pack.first, pack.second, random)
            }
            Mode.CROSSWORD -> crossPacks.random(random).let { Puzzle.Crossword(it.first, layout(it.second, random)) }
            Mode.CONNECTIONS -> groups.random(random).let {
                Puzzle.Connections(it, it.flatMap(Group::terms).shuffled(random))
            }
        }
    }

    fun campaignMode(level: Int): Mode {
        require(level in 1..campaignSize)
        return Mode.entries[(level - 1) % Mode.entries.size]
    }

    private fun group(name: String, explanation: String, terms: String) =
        Group(name, explanation, terms.split(' ').toSet())

    private fun layout(words: Map<String, String>, random: Random): List<Entry> {
        val order = words.keys.shuffled(random)
        for (anchor in order) {
            var placed = listOf(Entry(anchor, words.getValue(anchor), Cell(8, 8)))
            for (word in order - anchor) {
                val candidates = placed.flatMap { old ->
                    old.cells.flatMapIndexed { i, cell ->
                        word.indices.filter { word[it] == old.answer[i] }.map { offset ->
                            val down = !old.down
                            Entry(word, words.getValue(word),
                                Cell(cell.row - if (down) offset else 0, cell.column - if (down) 0 else offset), down)
                        }
                    }
                }.shuffled(random)
                val next = candidates.firstOrNull { Engine.validate(Puzzle.Crossword("Layout", placed + it)) }
                if (next != null) placed = placed + next
                if (placed.size == 4) break
            }
            if (placed.size >= 2) {
                val top = placed.minOf { it.start.row }
                val left = placed.minOf { it.start.column }
                return placed.map { it.copy(start = Cell(it.start.row - top, it.start.column - left)) }
            }
        }
        error("Starter pack has no intersecting entries")
    }

    private fun search(theme: String, words: List<String>, random: Random): Puzzle.Search {
        val size = 10
        val directions = (-1..1).flatMap { row -> (-1..1).map { col -> Cell(row, col) } }
            .filter { it != Cell(0, 0) }
        val origins = (0 until size).flatMap { row -> (0 until size).map { col -> Cell(row, col) } }
        fun candidates(word: String): List<List<Cell>> = origins.flatMap { start ->
            directions.mapNotNull { direction ->
                val end = Cell(start.row + direction.row * (word.length - 1), start.column + direction.column * (word.length - 1))
                if (end.row in 0 until size && end.column in 0 until size) path(start, end) else null
            }
        }
        val options = words.associateWith(::candidates)
        repeat(24) {
            val board = Array(size) { CharArray(size) }
            val targets = words.sortedByDescending(String::length).mapNotNull { word ->
                val cells = options.getValue(word).shuffled(random).firstOrNull { cells ->
                    cells.zip(word.toList()).all { (cell, letter) ->
                        board[cell.row][cell.column].let { it == '\u0000' || it == letter }
                    }
                } ?: return@mapNotNull null
                cells.zip(word.toList()).forEach { (cell, letter) -> board[cell.row][cell.column] = letter }
                Placement(word, cells)
            }
            if (targets.size == words.size) {
                val filler = "AAAAABBCCDDDEEEEEFGGHIIIIJKLLMMNNNOOOOPQRRRSSSSTTTTUUVWWXYYZ"
                val grid = board.map { row -> row.map { if (it == '\u0000') filler.random(random) else it }.joinToString("") }
                val allPaths = words.flatMap { word ->
                    options.getValue(word).filter { cells ->
                        cells.map { grid[it.row][it.column] }.joinToString("") == word
                    }.distinctBy { it.toSet() }.map { Placement(word, it) }
                }
                return Puzzle.Search(theme, grid, allPaths)
            }
        }
        error("Could not generate starter word search")
    }
}

