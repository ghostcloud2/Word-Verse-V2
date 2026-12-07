package com.wordverse.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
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
    Color(0x99BA7BFF),
    Color(0x9965C8FF),
    Color(0x996EE86E),
    Color(0x99FF8EC2),
    Color(0x99FFD459),
    Color(0x996BE8DC)
)

@Composable
fun SearchBoard(
    puzzle: Puzzle.Search, session: Session, subtitleText: String,
    reduced: Boolean, onAction: (Action) -> Unit, onCue: (FeedbackCue) -> Unit, onCoach: () -> Unit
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

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val availH = maxHeight
        val wordListMaxH = if (availH < 600.dp) 74.dp else 104.dp

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WordVerseHeaderBanner("Word Search", subtitleText, Violet)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.weight(1.2f)
                            .background(Brush.horizontalGradient(listOf(Teal, DeepTeal)), PillShape)
                            .border(1.5.dp, Gold, PillShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Theme: ${puzzle.theme}", color = Cream, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        Modifier.weight(0.8f)
                            .background(Brush.horizontalGradient(listOf(Color(0xFF6B1E38), Color(0xFF421022))), PillShape)
                            .border(1.5.dp, Gold, PillShape)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${session.found.size}/${targetWords.size}", color = GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                    Box(
                        Modifier.background(Navy.copy(alpha = 0.9f), PillShape)
                            .border(1.3.dp, Gold.copy(alpha = 0.7f), PillShape)
                            .clip(PillShape).clickable(onClick = onCoach)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Tip", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // Cream Parchment Letter Grid with Magnetic Direction Snapping sized from remaining viewport space
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val gridSize = minOf(maxWidth.coerceAtMost(420.dp), maxHeight).coerceAtLeast(140.dp)
                val letterFont = (gridSize.value / count * 0.56f).coerceIn(9f, 16f).sp

                Box(
                    Modifier.size(gridSize)
                        .shadow(10.dp, CardShape)
                        .background(Parchment, CardShape)
                        .border(2.5.dp, Brush.verticalGradient(listOf(GoldLight, GoldDark)), CardShape)
                        .padding(5.dp)
                        .onSizeChanged { dimension = it }
                    .boardDrag(dimension, hit, { from, to, moved ->
                        if (!moved) {
                            start = hit(from)
                            if (start != null) onCue(FeedbackCue.TILE_TAP)
                        }
                        val first = start
                        val last = hit(to)
                        val nextPreview = if (first != null && last != null) path(first, last) else emptyList()
                        if (nextPreview != preview && nextPreview.size > preview.size) {
                            onCue(FeedbackCue.TILE_TAP)
                        }
                        preview = nextPreview
                    }, { keep ->
                        if (keep && preview.size >= 2) onAction(Action.Find(preview.first(), preview.last()))
                        preview = emptyList()
                        start = null
                    })
            ) {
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
                            drawLine(Color(0x99A855F7), centerOf(preview.first()), centerOf(preview.last()), stroke, StrokeCap.Round)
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
                                            if (first == null) {
                                                start = cell
                                                onCue(FeedbackCue.TILE_TAP)
                                            } else {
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
                                        fontSize = letterFont,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            // "Find these words:" Parchment Panel with targeted internal scroll if tall
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier.background(Brush.horizontalGradient(listOf(Violet, VioletBright)), PillShape)
                        .border(1.5.dp, GoldLight, PillShape)
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text("Find these words:", color = Cream, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(max = wordListMaxH)
                        .shadow(6.dp, CardShape)
                        .background(Parchment, CardShape)
                        .border(2.dp, Gold, CardShape)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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
                                        fontSize = 11.sp,
                                        textDecoration = if (isFound) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isFound) {
                                        Spacer(Modifier.width(3.dp))
                                        Text("✓", color = EmeraldBright, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                    }
                                }
                            }
                            repeat(3 - terms.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleIconButton(
                    onClick = { onAction(Action.Hint) },
                    description = "Highlight start of a word (${Economy.hint} coins)",
                    modifier = Modifier.testTag("search_hint"),
                    size = 48.dp,
                    badge = "${Economy.hint}"
                ) {
                    HintBulbGlyph(GoldLight, 22.dp)
                }
                if (start != null) {
                    Spacer(Modifier.width(12.dp))
                    ActionButton("Clear Start", { start = null; preview = emptyList() }, primary = false)
                }
            }
        }
    }
}

@Composable
fun CrosswordBoard(
    puzzle: Puzzle.Crossword, session: Session, subtitleText: String,
    reduced: Boolean, shakeNonce: Long,
    onAction: (Action) -> Unit, onCue: (FeedbackCue) -> Unit, onCoach: () -> Unit
) {
    var entryIndex by rememberSaveable { mutableIntStateOf(0) }
    var cellIndex by rememberSaveable { mutableIntStateOf(0) }
    var cluesExpanded by rememberSaveable { mutableStateOf(false) }
    val entry = puzzle.entries[entryIndex]
    val active = entry.cells[cellIndex]
    val nums = remember(puzzle) {
        puzzle.entries.map(Entry::start).distinct().sorted().withIndex().associate { it.value to it.index + 1 }
    }
    val cells = remember(puzzle) { puzzle.entries.flatMap(Entry::cells).toSet() }
    val rows = remember(cells) { cells.maxOf(Cell::row) + 1 }
    val cols = remember(cells) { cells.maxOf(Cell::column) + 1 }
    val activeSet = entry.cells.toSet()
    val across = remember(puzzle) { puzzle.entries.withIndex().filter { !it.value.down }.sortedBy { nums[it.value.start] } }
    val down = remember(puzzle) { puzzle.entries.withIndex().filter { it.value.down }.sortedBy { nums[it.value.start] } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val availW = maxWidth
        val isWide = availW >= 600.dp
        val availH = maxHeight
        val keyH = (availH * 0.052f).coerceIn(28.dp, 38.dp)

        @Composable
        fun GridBox(gridModifier: Modifier) {
            ShakeContainer(shakeNonce, gridModifier) {
                Column(
                    Modifier.fillMaxWidth()
                        .shadow(10.dp, RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1D24), RoundedCornerShape(12.dp))
                        .border(2.dp, Gold, RoundedCornerShape(12.dp))
                        .padding(5.dp),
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
                                                    onCue(FeedbackCue.TILE_TAP)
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
                                                modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp)
                                            )
                                        }
                                        if (value != null) {
                                            Text(
                                                value.toString(),
                                                color = Ink,
                                                fontSize = 14.sp,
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
            }
        }

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    WordVerseHeaderBanner("Crossword", "${puzzle.theme} · $subtitleText", Berry)
                }
                Box(
                    Modifier.background(Navy.copy(alpha = 0.9f), PillShape)
                        .border(1.3.dp, Gold.copy(alpha = 0.7f), PillShape)
                        .clip(PillShape).clickable(onClick = onCoach)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Tip", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            if (isWide) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        GridBox(Modifier.widthIn(max = 380.dp))
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ClueColumnCard("» Across", across, nums, entryIndex, Modifier.weight(1f).fillMaxHeight()) { idx ->
                                entryIndex = idx; cellIndex = 0; onCue(FeedbackCue.TILE_TAP)
                            }
                            ClueColumnCard("↓ Down", down, nums, entryIndex, Modifier.weight(1f).fillMaxHeight()) { idx ->
                                entryIndex = idx; cellIndex = 0; onCue(FeedbackCue.TILE_TAP)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.fillMaxWidth()
                                .background(Color(0xDD10343E), RoundedCornerShape(14.dp))
                                .border(1.2.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .padding(5.dp)
                        ) {
                            Keyboard(reduced = reduced, keyHeight = 38) { letter ->
                                onAction(Action.Write(active, letter))
                                onCue(FeedbackCue.TILE_TAP)
                                if (cellIndex < entry.cells.lastIndex) cellIndex++
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val safeRatio = cols.coerceAtLeast(1).toFloat() / rows.coerceAtLeast(1).toFloat()
                    val gridWidth = minOf(maxWidth * 0.92f, maxHeight * safeRatio).coerceIn(136.dp, 360.dp)
                    GridBox(Modifier.width(gridWidth))
                }

                // Expandable active clue strip + side-by-side Across/Down clue cards
                val clueHeight = if (cluesExpanded) (availH * 0.23f).coerceIn(100.dp, 172.dp) else (availH * 0.14f).coerceIn(66.dp, 110.dp)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(DeepTeal.copy(alpha = 0.9f), PillShape)
                            .border(1.dp, Gold.copy(alpha = 0.65f), PillShape)
                            .clip(PillShape)
                            .clickable { cluesExpanded = !cluesExpanded; onCue(FeedbackCue.UI_POP) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${nums[entry.start]} ${if (entry.down) "Down" else "Across"}: ${entry.clue} (${entry.answer.length})",
                            color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (cluesExpanded) "▴" else "▾",
                            color = Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    Row(Modifier.fillMaxWidth().height(clueHeight), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClueColumnCard("» Across", across, nums, entryIndex, Modifier.weight(1f).fillMaxHeight()) { idx ->
                            entryIndex = idx; cellIndex = 0; onCue(FeedbackCue.TILE_TAP)
                        }
                        ClueColumnCard("↓ Down", down, nums, entryIndex, Modifier.weight(1f).fillMaxHeight()) { idx ->
                            entryIndex = idx; cellIndex = 0; onCue(FeedbackCue.TILE_TAP)
                        }
                    }
                }

                Box(
                    Modifier.fillMaxWidth()
                        .background(Color(0xDD10343E), RoundedCornerShape(14.dp))
                        .border(1.2.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    Keyboard(reduced = reduced, keyHeight = keyH.value.toInt()) { letter ->
                        onAction(Action.Write(active, letter))
                        onCue(FeedbackCue.TILE_TAP)
                        if (cellIndex < entry.cells.lastIndex) cellIndex++
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionButton(
                    title = "⌫ Clear",
                    onClick = {
                        if (active !in session.letters && cellIndex > 0) cellIndex--
                        onAction(Action.Write(entry.cells[cellIndex], null))
                        onCue(FeedbackCue.TILE_TAP)
                    },
                    modifier = Modifier.weight(1f).testTag("crossword_clear"),
                    primary = false
                )
                ActionButton(
                    title = "💡 ${Economy.hint}",
                    onClick = { onAction(Action.Hint) },
                    modifier = Modifier.weight(1f).testTag("crossword_hint"),
                    accent = VioletBright
                )
                ActionButton(
                    title = "✓ Check",
                    onClick = { onAction(Action.Check) },
                    modifier = Modifier.weight(1f).testTag("crossword_check"),
                    accent = EmeraldBright
                )
            }
        }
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
        modifier
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .background(Parchment, RoundedCornerShape(12.dp))
            .border(1.5.dp, Gold, RoundedCornerShape(12.dp))
    ) {
        Box(
            Modifier.fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(Violet, VioletBright)),
                    RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(header, color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(3.dp)) {
            items.forEach { indexed ->
                val isSelected = indexed.index == selectedIdx
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) Color(0xFFFFE588) else Color.Transparent)
                        .clickable { onSelect(indexed.index) }
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("${nums[indexed.value.start]}.", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Text(
                        "${indexed.value.clue} (${indexed.value.answer.length})",
                        color = Ink,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun GroupsBoard(
    puzzle: Puzzle.Connections, session: Session, subtitleText: String,
    reduced: Boolean, shakeNonce: Long,
    onAction: (Action) -> Unit, onCue: (FeedbackCue) -> Unit, onCoach: () -> Unit
) {
    var order by remember { mutableStateOf(puzzle.order) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    val solved = session.groups.flatMap { puzzle.groups[it].terms }.toSet()

    LaunchedEffect(session.groups.size, session.wrongGroups.size) { picked = emptySet() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val availH = maxHeight
        val tileHeight = ((availH - 210.dp) / 4f).coerceIn(42.dp, 66.dp)

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WordVerseHeaderBanner("Word Connections", subtitleText, Violet)
                Text("Group 16 words into 4 categories of 4.", color = Mist, fontSize = 12.sp, textAlign = TextAlign.Center)

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1.2f)
                            .background(Color(0xCC1B1F44), PillShape)
                            .border(1.2.dp, Gold.copy(alpha = 0.65f), PillShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("Mistakes:", color = Cream, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        repeat(4) { idx ->
                            val used = idx < session.wrongGroups.size
                            val markScale by animateFloatAsState(
                                if (used && !reduced) 1.15f else 1f,
                                if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy),
                                label = "mistakeScale"
                            )
                            Text(
                                "✕",
                                color = if (used) Color(0xFFFF5C77) else Mist.copy(alpha = 0.35f),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                modifier = Modifier.graphicsLayer { scaleX = markScale; scaleY = markScale }
                            )
                        }
                    }

                    Box(
                        Modifier.weight(0.85f)
                            .background(
                                if (session.groups.size == 4) Brush.horizontalGradient(listOf(EmeraldBright, Grass))
                                else Brush.horizontalGradient(listOf(Color(0xCC1B1F44), Color(0xCC1B1F44))),
                                PillShape
                            )
                            .border(1.2.dp, if (session.groups.size == 4) GoldLight else Gold.copy(alpha = 0.65f), PillShape)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (session.groups.size == 4) "✓ All Found!" else "${session.groups.size}/4 Found",
                            color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp
                        )
                    }

                    Box(
                        Modifier.background(Navy.copy(alpha = 0.9f), PillShape)
                            .border(1.2.dp, Gold.copy(alpha = 0.7f), PillShape)
                            .clip(PillShape).clickable(onClick = onCoach)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Tip", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            val groupGradients = listOf(
                listOf(Color(0xFFFFD86B), Color(0xFFE0A422)),
                listOf(Color(0xFF9DF069), Color(0xFF47B347)),
                listOf(Color(0xFF8BE2FF), Color(0xFF399FE0)),
                listOf(Color(0xFFD7A8FF), Color(0xFF9147B8))
            )

            ShakeContainer(shakeNonce, Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    session.groups.forEach { index ->
                        val group = puzzle.groups[index]
                        val colors = groupGradients[index % groupGradients.size]
                        AnimatedVisibility(
                            visible = true,
                            enter = if (reduced) fadeIn(snap()) else fadeIn() + expandVertically(spring(Spring.DampingRatioMediumBouncy))
                        ) {
                            Column(
                                Modifier.fillMaxWidth().heightIn(min = tileHeight)
                                    .shadow(6.dp, RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(colors), RoundedCornerShape(14.dp))
                                    .border(1.5.dp, Cream, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(group.name.uppercase(), color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                Text(
                                    group.terms.sorted().joinToString("  ·  "),
                                    color = Ink,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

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
                                val tileScale by animateFloatAsState(
                                    targetValue = if (isSelected && !reduced) 1.04f else 1f,
                                    animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy),
                                    label = "connTileScale"
                                )
                                Tile(
                                    label = term,
                                    color = fill,
                                    click = {
                                        picked = when {
                                            term in picked -> picked - term
                                            picked.size < 4 -> picked + term
                                            else -> picked
                                        }
                                        onCue(FeedbackCue.TILE_TAP)
                                    },
                                    textColor = textCol,
                                    reduced = reduced,
                                    minHeight = tileHeight.value.toInt(),
                                    borderColor = borderCol,
                                    modifier = Modifier
                                        .graphicsLayer { scaleX = tileScale; scaleY = tileScale }
                                        .semantics { selected = isSelected }
                                )
                            }
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (session.connectionHint.isNotEmpty()) {
                    Text(
                        "Hint pair: " + session.connectionHint.sorted().joinToString(" · "),
                        color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ActionButton(
                        "Shuffle",
                        { order = order.shuffled(); onCue(FeedbackCue.SHUFFLE) },
                        Modifier.weight(1f).testTag("connections_shuffle"),
                        primary = false
                    )
                    ActionButton(
                        "Clear",
                        { picked = emptySet(); onCue(FeedbackCue.TILE_TAP) },
                        Modifier.weight(0.85f),
                        picked.isNotEmpty(),
                        false
                    )
                    ActionButton(
                        "💡 ${Economy.hint}",
                        { onAction(Action.Hint) },
                        Modifier.weight(0.85f).testTag("connections_hint"),
                        accent = Violet
                    )
                    ActionButton(
                        "Submit",
                        { onAction(Action.GroupTerms(picked)) },
                        Modifier.weight(1.1f).testTag("connections_submit"),
                        enabled = picked.size == 4,
                        accent = if (picked.size == 4) EmeraldBright else null
                    )
                }
            }
        }
    }
}
