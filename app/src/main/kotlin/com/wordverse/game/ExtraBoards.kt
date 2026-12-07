package com.wordverse.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordverse.engine.*

private val searchHighlightColors = listOf(
    Color(0x99BA7BFF), // Lavender
    Color(0x9965C8FF), // Sky Blue
    Color(0x996EE86E), // Lime Green
    Color(0x99FF8EC2), // Pink
    Color(0x99FFD459), // Yellow
    Color(0x996BE8DC)  // Mint Cyan
)

@Composable
fun SearchBoard(
    puzzle: Puzzle.Search, session: Session, subtitleText: String,
    reduced: Boolean, onAction: (Action) -> Unit
) {
    var start by remember { mutableStateOf<Cell?>(null) }
    var preview by remember { mutableStateOf(emptyList<Cell>()) }
    var dimension by remember { mutableStateOf(IntSize.Zero) }
    val count = puzzle.grid.size
    val targetWords = remember(puzzle) { puzzle.placements.map(Placement::word).distinct().sorted() }
    val found = session.searchPaths.values.flatten().toSet()

    val hit: (Offset) -> Cell? = { point ->
        if (point.x >= 0 && point.y >= 0 && point.x < dimension.width && point.y < dimension.height)
            Cell((point.y * count / dimension.height).toInt(), (point.x * count / dimension.width).toInt())
        else null
    }

    WordVerseHeaderBanner("Word Search", subtitleText, Violet)

    // Theme + Found Progress Pills (07_word_search)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.weight(1.3f)
                .background(Brush.horizontalGradient(listOf(Teal, DeepTeal)), PillShape)
                .border(1.5.dp, Gold, PillShape)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text("Theme: ${puzzle.theme}", color = Cream, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
        }
        Box(
            Modifier.weight(0.9f)
                .background(Brush.horizontalGradient(listOf(Color(0xFF6B1E38), Color(0xFF421022))), PillShape)
                .border(1.5.dp, Gold, PillShape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("${session.found.size} / ${targetWords.size} Found", color = GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
    }

    // Cream Parchment Letter Grid with Translucent Pill Highlights
    Box(
        Modifier.fillMaxWidth().widthIn(max = 420.dp).aspectRatio(1f)
            .shadow(10.dp, CardShape)
            .background(Parchment, CardShape)
            .border(2.5.dp, Brush.verticalGradient(listOf(GoldLight, GoldDark)), CardShape)
            .padding(6.dp)
            .onSizeChanged { dimension = it }
            .boardDrag(dimension, hit, { from, to, moved ->
                if (!moved) start = hit(from)
                val first = start
                val last = hit(to)
                preview = if (first != null && last != null) path(first, last) else emptyList()
            }, { keep ->
                if (keep && preview.size >= 2) onAction(Action.Find(preview.first(), preview.last()))
                preview = emptyList()
                start = null
            })
    ) {
        // Capsule highlights behind letters
        Canvas(Modifier.matchParentSize()) {
            if (dimension.width > 0 && dimension.height > 0) {
                val cellW = size.width / count
                val cellH = size.height / count
                val stroke = minOf(cellW, cellH) * 0.76f
                fun centerOf(c: Cell) = Offset((c.column + 0.5f) * cellW, (c.row + 0.5f) * cellH)

                session.searchPaths.entries.forEachIndexed { idx, (_, cells) ->
                    if (cells.size >= 2) {
                        val color = searchHighlightColors[idx % searchHighlightColors.size]
                        drawLine(color, centerOf(cells.first()), centerOf(cells.last()), stroke, StrokeCap.Round)
                    }
                }
                if (preview.size >= 2) {
                    drawLine(
                        Color(0x99A855F7),
                        centerOf(preview.first()),
                        centerOf(preview.last()),
                        stroke,
                        StrokeCap.Round
                    )
                } else if (start != null) {
                    drawCircle(Color(0x88A855F7), stroke * 0.48f, centerOf(start!!))
                }
                session.searchStarts.forEach { hintCell ->
                    drawCircle(Gold, stroke * 0.45f, centerOf(hintCell))
                }
            }
        }

        Column(Modifier.matchParentSize()) {
            puzzle.grid.forEachIndexed { row, text ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    text.forEachIndexed { col, letter ->
                        val cell = Cell(row, col)
                        val highlighted = cell in found
                        val isSelected = cell == start || cell in preview
                        val hinted = cell in session.searchStarts
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .clickable {
                                    val first = start
                                    if (first == null) start = cell
                                    else {
                                        onAction(Action.Find(first, cell))
                                        start = null
                                    }
                                }
                                .semantics {
                                    contentDescription = "$letter, row ${row + 1}, column ${col + 1}" +
                                        (if (highlighted) ", found word" else if (hinted) ", hint" else "")
                                    this.selected = isSelected
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                letter.toString(),
                                color = Ink,
                                fontWeight = if (highlighted || reduced) FontWeight.ExtraBold else FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    // "Find these words:" Parchment Panel (07_word_search)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.background(Brush.horizontalGradient(listOf(Violet, VioletBright)), PillShape)
                .border(1.5.dp, GoldLight, PillShape)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text("Find these words:", color = Cream, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Column(
            Modifier.fillMaxWidth()
                .shadow(6.dp, CardShape)
                .background(Parchment, CardShape)
                .border(2.dp, Gold, CardShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            targetWords.chunked(3).forEach { terms ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    terms.forEach { word ->
                        val isFound = word in session.found
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                word,
                                color = if (isFound) Color(0xFF4F5A54) else Ink,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                textDecoration = if (isFound) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isFound) {
                                Spacer(Modifier.width(3.dp))
                                Text("✓", color = EmeraldBright, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                    }
                    repeat(3 - terms.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    // Bottom Circular Hint & Selection Clear Controls
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircleIconButton(
            onClick = { onAction(Action.Hint) },
            description = "Highlight start of a word (${Economy.hint} coins)",
            size = 52.dp,
            badge = "${Economy.hint}"
        ) {
            HintBulbGlyph(GoldLight, 24.dp)
        }
        if (start != null) {
            Spacer(Modifier.width(16.dp))
            ActionButton("Clear Start", { start = null; preview = emptyList() }, primary = false)
        }
    }
}

@Composable
fun CrosswordBoard(
    puzzle: Puzzle.Crossword, session: Session, subtitleText: String,
    reduced: Boolean, onAction: (Action) -> Unit
) {
    var entryIndex by rememberSaveable { mutableIntStateOf(0) }
    var cellIndex by rememberSaveable { mutableIntStateOf(0) }
    val entry = puzzle.entries[entryIndex]
    val active = entry.cells[cellIndex]
    val nums = remember(puzzle) {
        puzzle.entries.map(Entry::start).distinct().sorted().withIndex().associate { it.value to it.index + 1 }
    }

    WordVerseHeaderBanner("Crossword", "${puzzle.theme} · $subtitleText", Berry)

    // Crisp White & Black Crossword Grid (08_crossword)
    val cells = remember(puzzle) { puzzle.entries.flatMap(Entry::cells).toSet() }
    val rows = remember(cells) { cells.maxOf(Cell::row) + 1 }
    val cols = remember(cells) { cells.maxOf(Cell::column) + 1 }
    val activeSet = entry.cells.toSet()

    Column(
        Modifier.fillMaxWidth().widthIn(max = 390.dp)
            .shadow(10.dp, RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1D24), RoundedCornerShape(12.dp))
            .border(2.dp, Gold, RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(cols) { col ->
                    val cell = Cell(row, col)
                    if (cell in cells) {
                        val value = session.letters[cell]
                        val number = nums[cell]
                        val isFocused = cell == active
                        val isWordSelected = cell in activeSet
                        val bg = when {
                            isFocused -> Color(0xFF7CD4F0)
                            isWordSelected -> Color(0xFFFFEE9E)
                            else -> Color(0xFFFFFDF7)
                        }
                        Box(
                            Modifier.weight(1f).aspectRatio(1f)
                                .background(bg, RoundedCornerShape(3.dp))
                                .border(
                                    if (isFocused) 2.dp else 0.8.dp,
                                    if (isFocused) Color(0xFF1976D2) else Color(0xFF998866),
                                    RoundedCornerShape(3.dp)
                                )
                                .clickable {
                                    val choices = puzzle.entries.indices.filter { cell in puzzle.entries[it].cells }
                                    if (choices.isNotEmpty()) {
                                        entryIndex = if (cell == active && choices.size > 1) choices.first { it != entryIndex }
                                        else if (entryIndex in choices) entryIndex else choices.first()
                                        cellIndex = puzzle.entries[entryIndex].cells.indexOf(cell)
                                    }
                                }
                                .semantics {
                                    contentDescription = "Row ${row + 1}, column ${col + 1}, ${value ?: "empty"}" +
                                        (number?.let { ", clue $it" } ?: "")
                                    this.selected = isFocused
                                }
                        ) {
                            if (number != null) {
                                Text(
                                    number.toString(),
                                    color = Ink,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 0.dp)
                                )
                            }
                            if (value != null) {
                                Text(
                                    value.toString(),
                                    color = Ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }
                    } else {
                        Box(
                            Modifier.weight(1f).aspectRatio(1f)
                                .background(Color(0xFF1A1D24), RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }

    // Side-by-Side Across & Down Parchment Clue Cards (08_crossword)
    val across = puzzle.entries.withIndex().filter { !it.value.down }.sortedBy { nums[it.value.start] }
    val down = puzzle.entries.withIndex().filter { it.value.down }.sortedBy { nums[it.value.start] }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ClueColumnCard("» Across", across, nums, entryIndex, Modifier.weight(1f)) { idx ->
            entryIndex = idx; cellIndex = 0
        }
        ClueColumnCard("↓ Down", down, nums, entryIndex, Modifier.weight(1f)) { idx ->
            entryIndex = idx; cellIndex = 0
        }
    }

    // Compact On-Screen Keyboard
    Box(
        Modifier.fillMaxWidth()
            .background(Color(0xDD10343E), RoundedCornerShape(14.dp))
            .border(1.2.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(5.dp)
    ) {
        Keyboard(
            reduced = reduced,
            onBackspace = {
                if (active !in session.letters && cellIndex > 0) cellIndex--
                onAction(Action.Write(entry.cells[cellIndex], null))
            }
        ) { letter ->
            onAction(Action.Write(active, letter))
            if (cellIndex < entry.cells.lastIndex) cellIndex++
        }
    }

    // Bottom 3-Button Bar: Backspace | Hint | Check (08_crossword)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionButton(
            title = "⌫ Clear",
            onClick = {
                if (active !in session.letters && cellIndex > 0) cellIndex--
                onAction(Action.Write(entry.cells[cellIndex], null))
            },
            modifier = Modifier.weight(1f),
            primary = false
        )
        ActionButton(
            title = "💡 Hint ${Economy.hint}",
            onClick = { onAction(Action.Hint) },
            modifier = Modifier.weight(1f),
            accent = VioletBright
        )
        ActionButton(
            title = "✓ Check",
            onClick = { onAction(Action.Check) },
            modifier = Modifier.weight(1f),
            accent = EmeraldBright
        )
    }
}

@Composable
private fun ClueColumnCard(
    header: String,
    items: List<IndexedValue<Entry>>,
    nums: Map<Cell, Int>,
    selectedIdx: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier.heightIn(min = 110.dp, max = 165.dp)
            .shadow(6.dp, RoundedCornerShape(14.dp))
            .background(Parchment, RoundedCornerShape(14.dp))
            .border(1.5.dp, Gold, RoundedCornerShape(14.dp))
    ) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Violet, VioletBright)),
                    RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(header, color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(4.dp)) {
            items.forEach { indexed ->
                val isSelected = indexed.index == selectedIdx
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) Color(0xFFFFE588) else Color.Transparent)
                        .clickable { onSelect(indexed.index) }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "${nums[indexed.value.start]}.",
                        color = Ink,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    )
                    Text(
                        "${indexed.value.clue} (${indexed.value.answer.length})",
                        color = Ink,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun GroupsBoard(
    puzzle: Puzzle.Connections, session: Session, subtitleText: String,
    reduced: Boolean, onAction: (Action) -> Unit
) {
    var order by remember { mutableStateOf(puzzle.order) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    val solved = session.groups.flatMap { puzzle.groups[it].terms }.toSet()

    LaunchedEffect(session.groups.size, session.wrongGroups.size) { picked = emptySet() }

    WordVerseHeaderBanner("Word Connections", subtitleText, Violet)
    Text(
        "Group the 16 words into 4 categories of 4.",
        color = Mist, fontSize = 13.sp, textAlign = TextAlign.Center
    )

    // Mistakes & Found Status Pills (09_word_connections)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1.2f)
                .background(Color(0xCC1B1F44), PillShape)
                .border(1.2.dp, Gold.copy(alpha = 0.65f), PillShape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Mistakes:", color = Cream, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            repeat(4) { idx ->
                val used = idx < session.wrongGroups.size
                Text(
                    "✕",
                    color = if (used) Color(0xFFFF5C77) else Mist.copy(alpha = 0.35f),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }

        Box(
            Modifier.weight(0.9f)
                .background(
                    if (session.groups.size == 4) Brush.horizontalGradient(listOf(EmeraldBright, Grass))
                    else Brush.horizontalGradient(listOf(Color(0xCC1B1F44), Color(0xCC1B1F44))),
                    PillShape
                )
                .border(1.2.dp, if (session.groups.size == 4) GoldLight else Gold.copy(alpha = 0.65f), PillShape)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (session.groups.size == 4) "✓ All Found!" else "${session.groups.size}/4 Found",
                color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp
            )
        }
    }

    // Solved Category Banners (Gold, Emerald, Sky Blue, Violet)
    val groupGradients = listOf(
        listOf(Color(0xFFFFD86B), Color(0xFFE0A422)),
        listOf(Color(0xFF9DF069), Color(0xFF47B347)),
        listOf(Color(0xFF8BE2FF), Color(0xFF399FE0)),
        listOf(Color(0xFFD7A8FF), Color(0xFF9147B8))
    )
    session.groups.forEach { index ->
        val group = puzzle.groups[index]
        val colors = groupGradients[index % groupGradients.size]
        Column(
            Modifier.fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(colors), RoundedCornerShape(14.dp))
                .border(1.5.dp, Cream, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                group.name.uppercase(),
                color = Ink,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            Text(
                group.explanation,
                color = Ink.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                group.terms.sorted().joinToString("  ·  "),
                color = Ink,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }

    // 4-Column Unsolved Word Tiles
    order.filter { it !in solved }.chunked(4).forEach { terms ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            terms.forEach { term ->
                val isSelected = term in picked
                val isHinted = term in session.connectionHint
                val fill = when {
                    isSelected -> VioletBright
                    isHinted -> Color(0xFFFFE596)
                    else -> Color(0xFFFBF4E4)
                }
                val textCol = if (isSelected) Color.White else Ink
                val borderCol = when {
                    isSelected -> GoldLight
                    isHinted -> GoldDark
                    else -> Color(0xFFCBB994)
                }
                Tile(
                    label = term,
                    color = fill,
                    click = {
                        picked = when {
                            term in picked -> picked - term
                            picked.size < 4 -> picked + term
                            else -> picked
                        }
                    },
                    textColor = textCol,
                    reduced = reduced,
                    minHeight = 52,
                    borderColor = borderCol,
                    modifier = Modifier.semantics { selected = isSelected }
                )
            }
        }
    }

    if (session.connectionHint.isNotEmpty()) {
        Text(
            "Hint pair: " + session.connectionHint.sorted().joinToString(" · "),
            color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp
        )
    }

    // Bottom Controls: Shuffle | Clear | Hint | Submit
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ActionButton("Shuffle", { order = order.shuffled() }, Modifier.weight(1f), primary = false)
        ActionButton("Clear", { picked = emptySet() }, Modifier.weight(0.9f), picked.isNotEmpty(), false)
        ActionButton("💡 ${Economy.hint}", { onAction(Action.Hint) }, Modifier.weight(0.9f), accent = Violet)
        ActionButton(
            "Submit",
            { onAction(Action.GroupTerms(picked)) },
            Modifier.weight(1.1f),
            enabled = picked.size == 4,
            accent = if (picked.size == 4) EmeraldBright else null
        )
    }
}
