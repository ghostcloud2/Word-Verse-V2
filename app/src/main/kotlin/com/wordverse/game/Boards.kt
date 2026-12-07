package com.wordverse.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordverse.engine.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PlayBoard(
    game: LoadedGame, settings: PlayerSettings, subtitleText: String, shakeNonce: Long,
    onAction: (Action) -> Unit, onCue: (FeedbackCue) -> Unit, onLength: (Int) -> Unit,
    onCoach: () -> Unit, onModeSwitch: ((Mode) -> Unit)? = null
) {
    key(game.record.id) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (onModeSwitch != null && game.puzzle.mode in listOf(Mode.CROSSWORD, Mode.CONNECTIONS)) {
                ModeSwitcherRibbon(game.puzzle.mode, onModeSwitch)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val puzzle = game.puzzle) {
                    is Puzzle.Connect -> ConnectBoard(
                        puzzle, game.state, subtitleText, settings.reducedMotion, shakeNonce, onAction, onCue, onCoach
                    )
                    is Puzzle.Guess -> GuessBoard(
                        puzzle, game.state, game.record.kind == RunKind.PRACTICE.name,
                        subtitleText, settings.reducedMotion, shakeNonce, onAction, onCue, onLength, onCoach
                    )
                    is Puzzle.Search -> SearchBoard(
                        puzzle, game.state, subtitleText, settings.reducedMotion, onAction, onCue, onCoach
                    )
                    is Puzzle.Crossword -> CrosswordBoard(
                        puzzle, game.state, subtitleText, settings.reducedMotion, shakeNonce, onAction, onCue, onCoach
                    )
                    is Puzzle.Connections -> GroupsBoard(
                        puzzle, game.state, subtitleText, settings.reducedMotion, shakeNonce, onAction, onCue, onCoach
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectBoard(
    puzzle: Puzzle.Connect, session: Session, subtitleText: String,
    reduced: Boolean, shakeNonce: Long,
    onAction: (Action) -> Unit, onCue: (FeedbackCue) -> Unit, onCoach: () -> Unit
) {
    var order by remember { mutableStateOf(puzzle.letters.indices.toList()) }
    var selected by remember { mutableStateOf(emptyList<Int>()) }
    var dimension by remember { mutableStateOf(IntSize.Zero) }
    var shuffleSpin by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val centers = order.mapIndexed { position, id ->
        val angle = -PI / 2.0 + 2.0 * PI * position / order.size
        id to Offset(
            dimension.width * (0.5f + 0.34f * cos(angle).toFloat()),
            dimension.height * (0.5f + 0.34f * sin(angle).toFloat())
        )
    }.toMap()
    val radius = with(density) { 26.dp.toPx() }
    val hit = { point: Offset -> centers.entries.firstOrNull { (it.value - point).getDistance() <= radius }?.key }
    var pointer by remember { mutableStateOf<Offset?>(null) }

    fun add(id: Int) {
        val next = when {
            selected.size > 1 && id == selected[selected.lastIndex - 1] -> selected.dropLast(1)
            id in selected -> selected
            else -> selected + id
        }
        if (next != selected) {
            selected = next
            onCue(FeedbackCue.TILE_TAP)
        }
    }

    fun submit() {
        if (selected.size >= 3) onAction(Action.Connect(selected))
        selected = emptyList()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val availH = maxHeight
        val availW = maxWidth
        val wheelSize = minOf(availW - 112.dp, availH * 0.38f).coerceIn(168.dp, 244.dp)
        val nodeSize = (wheelSize * 0.22f).coerceIn(40.dp, 54.dp)
        val gridMaxH = (availH - wheelSize - 146.dp).coerceIn(104.dp, 250.dp)

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WordVerseHeaderBanner("Word Connect", subtitleText, Grass)
                ConnectLetterGrid(puzzle.entries, session.letters, reduced, gridMaxH)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.background(DeepTeal.copy(alpha = 0.85f), PillShape)
                            .border(1.dp, Gold.copy(alpha = 0.6f), PillShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "${session.found.size} / ${puzzle.entries.size} words" +
                                if (session.bonus.isNotEmpty()) "  ·  +${session.bonus.size} bonus" else "",
                            color = Mist, fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        Modifier.background(Navy.copy(alpha = 0.9f), PillShape)
                            .border(1.dp, Gold.copy(alpha = 0.6f), PillShape)
                            .clip(PillShape).clickable(onClick = onCoach)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Tip", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                val previewWord = selected.map { puzzle.letters[it] }.joinToString("")
                ShakeContainer(shakeNonce) {
                    Box(
                        Modifier.background(
                            if (previewWord.isNotEmpty()) Brush.horizontalGradient(listOf(Violet, VioletBright))
                            else Brush.horizontalGradient(listOf(DeepTeal.copy(alpha = 0.72f), DeepTeal.copy(alpha = 0.72f))),
                            PillShape
                        ).border(1.5.dp, if (previewWord.isNotEmpty()) GoldLight else Gold.copy(alpha = 0.4f), PillShape)
                            .padding(horizontal = 20.dp, vertical = 5.dp)
                    ) {
                        Text(
                            previewWord.ifBlank { "Swipe or tap letters" },
                            color = if (previewWord.isNotEmpty()) GoldLight else Mist,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (previewWord.isNotEmpty()) 17.sp else 12.sp,
                            letterSpacing = if (previewWord.isNotEmpty()) 3.sp else 0.sp
                        )
                    }
                }
            }

            // Circular Wheel + Flanking Shuffle & Hint buttons
            Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (selected.isNotEmpty()) {
                        CircleIconButton(
                            onClick = { selected = selected.dropLast(1); onCue(FeedbackCue.TILE_TAP) },
                            description = "Undo last letter",
                            size = 44.dp,
                            fill = Navy
                        ) {
                            Text("↩", color = Cream, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                    CircleIconButton(
                        onClick = {
                            selected = emptyList()
                            order = order.shuffled()
                            shuffleSpin += 180f
                            onCue(FeedbackCue.SHUFFLE)
                        },
                        description = "Shuffle letters",
                        modifier = Modifier.testTag("connect_shuffle"),
                        size = 48.dp
                    ) {
                        val angle by animateFloatAsState(
                            shuffleSpin,
                            if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy),
                            label = "shuffleSpin"
                        )
                        Box(Modifier.graphicsLayer { rotationZ = angle }) {
                            ShuffleGlyph(GoldLight, 20.dp)
                        }
                    }
                }

                Box(
                    Modifier.size(wheelSize).onSizeChanged { dimension = it }
                        .shadow(12.dp, CircleShape)
                        .background(Brush.radialGradient(listOf(Cream, Color(0xFFE5C88B))), CircleShape)
                        .border(4.dp, Brush.verticalGradient(listOf(GoldLight, GoldDark)), CircleShape)
                        .padding(3.dp)
                        .border(1.5.dp, Cream.copy(alpha = 0.7f), CircleShape)
                        .boardDrag(centers, hit, { start, end, previous ->
                            if (!previous) { selected = emptyList(); hit(start)?.let(::add) }
                            val vector = end - start
                            val steps = (vector.getDistance() / (radius / 2)).roundToInt().coerceIn(1, 100)
                            for (step in 1..steps) hit(start + vector * (step.toFloat() / steps))?.let(::add)
                            pointer = end
                        }, { keep -> if (keep) submit() else selected = emptyList(); pointer = null })
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val positions = selected.mapNotNull(centers::get)
                        val trail = positions + listOfNotNull(pointer)
                        trail.zipWithNext().forEach { (from, to) ->
                            drawLine(Gold.copy(alpha = 0.45f), from, to, 12.dp.toPx(), StrokeCap.Round)
                            drawLine(GoldLight, from, to, 6.dp.toPx(), StrokeCap.Round)
                            drawLine(Color.White, from, to, 2.5.dp.toPx(), StrokeCap.Round)
                        }
                    }
                    centers.forEach { (id, center) ->
                        val x = with(density) { center.x.toDp() } - nodeSize / 2
                        val y = with(density) { center.y.toDp() } - nodeSize / 2
                        val isSelected = id in selected
                        val nodeScale by animateFloatAsState(
                            targetValue = if (isSelected && !reduced) 1.14f else 1f,
                            animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                            label = "nodeScale"
                        )
                        Box(
                            Modifier.offset(x, y).size(nodeSize)
                                .graphicsLayer { scaleX = nodeScale; scaleY = nodeScale }
                                .shadow(if (isSelected) 8.dp else 4.dp, CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        if (isSelected) listOf(VioletBright, Violet) else listOf(Color(0xFF175E66), DeepTeal)
                                    ),
                                    CircleShape
                                )
                                .border(2.dp, if (isSelected) GoldLight else Gold, CircleShape)
                                .clip(CircleShape)
                                .clickable { add(id) }
                                .semantics {
                                    contentDescription = "${puzzle.letters[id]}, tile ${id + 1}"
                                    this.selected = isSelected
                                }
                                .testTag("wheel_letter_$id"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                puzzle.letters[id].toString(),
                                color = if (isSelected) GoldLight else Cream,
                                fontSize = (nodeSize.value * 0.44f).sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                CircleIconButton(
                    onClick = { onAction(Action.Hint) },
                    description = "Reveal a letter hint (${Economy.hint} coins)",
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 6.dp).testTag("connect_hint"),
                    size = 48.dp,
                    badge = "${Economy.hint}"
                ) {
                    HintBulbGlyph(GoldLight, 22.dp)
                }
            }

            if (selected.size >= 3) {
                ActionButton(
                    "Submit \"${selected.map { puzzle.letters[it] }.joinToString("")}\"",
                    { submit() },
                    Modifier.fillMaxWidth(0.75f).padding(bottom = 4.dp).testTag("connect_submit")
                )
            }
        }
    }
}

@Composable
private fun ConnectLetterGrid(entries: List<Entry>, letters: Map<Cell, Char>, reduced: Boolean, maxGridHeight: Dp) {
    val cells = entries.flatMap(Entry::cells).toSet()
    val cols = cells.maxOf(Cell::column) + 1
    val rows = cells.maxOf(Cell::row) + 1
    val cellHeight = ((maxGridHeight - 4.dp * (rows - 1)) / rows).coerceIn(22.dp, 40.dp)
    Column(
        Modifier.fillMaxWidth().widthIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(cols) { col ->
                    val cell = Cell(row, col)
                    if (cell in cells) {
                        val value = letters[cell]
                        val fill by animateColorAsState(
                            if (value != null) Color(0xFF0E4D52) else Cream,
                            if (reduced) snap() else tween(180),
                            label = "connect cell"
                        )
                        val popScale by animateFloatAsState(
                            targetValue = if (value != null && !reduced) 1.0f else 0.96f,
                            animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy),
                            label = "cellPop"
                        )
                        val shape = RoundedCornerShape(7.dp)
                        Box(
                            Modifier.weight(1f).height(cellHeight)
                                .graphicsLayer { scaleX = popScale; scaleY = popScale }
                                .shadow(2.dp, shape)
                                .background(fill, shape)
                                .border(1.4.dp, if (value != null) GoldLight else Gold.copy(alpha = 0.7f), shape)
                                .semantics { contentDescription = "Row ${row + 1}, column ${col + 1}, ${value ?: "empty"}" },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                value?.toString().orEmpty(),
                                color = if (value != null) GoldLight else Ink,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = (cellHeight.value * 0.48f).coerceIn(11f, 18f).sp
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GuessBoard(
    puzzle: Puzzle.Guess, session: Session, practice: Boolean, subtitleText: String,
    reduced: Boolean, shakeNonce: Long,
    onAction: (Action) -> Unit, onCue: (FeedbackCue) -> Unit, onLength: (Int) -> Unit, onCoach: () -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    var lengthMenu by remember { mutableStateOf(false) }
    var lastRevealedRow by remember { mutableIntStateOf(session.guesses.size - 1) }

    LaunchedEffect(session.guesses.size) {
        if (session.guesses.lastOrNull()?.word == input) input = ""
        if (session.guesses.size - 1 > lastRevealedRow) {
            lastRevealedRow = session.guesses.size - 1
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val availH = maxHeight
        val keyHeight = (availH * 0.068f).coerceIn(32.dp, 46.dp)
        val trayHeight = keyHeight * 3 + 26.dp
        val tileHeight = ((availH - 118.dp - trayHeight) / puzzle.attempts).coerceIn(30.dp, 54.dp)

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier.size(32.dp).shadow(4.dp, RoundedCornerShape(7.dp))
                            .background(Brush.verticalGradient(listOf(GoldLight, Gold)), RoundedCornerShape(7.dp))
                            .border(1.5.dp, Cream, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("W", color = Color(0xFF472800), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                    WordVerseHeaderBanner("Word Guess", if (practice) null else subtitleText, Grass)
                }

                // Control pills: Length | Attempt | Coach Tip | Hint
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 38.dp)
                                .background(DeepTeal.copy(alpha = 0.9f), PillShape)
                                .border(1.5.dp, Gold, PillShape)
                                .clip(PillShape)
                                .clickable(enabled = practice) { lengthMenu = true }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${puzzle.answer.length} Letters" + if (practice) " ▾" else "",
                                color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1
                            )
                        }
                        DropdownMenu(expanded = lengthMenu, onDismissRequest = { lengthMenu = false }) {
                            (4..7).forEach { length ->
                                DropdownMenuItem(
                                    text = { Text("$length Letters", fontWeight = FontWeight.Bold) },
                                    onClick = { lengthMenu = false; if (length != puzzle.answer.length) onLength(length) }
                                )
                            }
                        }
                    }

                    Box(
                        Modifier.weight(1f).heightIn(min = 38.dp)
                            .background(DeepTeal.copy(alpha = 0.9f), PillShape)
                            .border(1.5.dp, Gold, PillShape)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Try ${session.guesses.size}/${puzzle.attempts}",
                            color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1
                        )
                    }

                    Box(
                        Modifier.weight(0.65f).heightIn(min = 38.dp)
                            .background(Navy.copy(alpha = 0.9f), PillShape)
                            .border(1.3.dp, Gold.copy(alpha = 0.7f), PillShape)
                            .clip(PillShape).clickable(onClick = onCoach)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Tip", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }

                    Row(
                        Modifier.weight(0.85f).heightIn(min = 38.dp)
                            .background(Brush.verticalGradient(listOf(Teal, DeepTeal)), PillShape)
                            .border(1.5.dp, GoldLight, PillShape)
                            .clip(PillShape)
                            .clickable { onAction(Action.Hint) }
                            .testTag("guess_hint")
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HintBulbGlyph(GoldLight, 15.dp)
                        Spacer(Modifier.width(3.dp))
                        Text("${Economy.hint}", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // Guess Grid (6 x N) with sequential flip reveal and shake on error
            ShakeContainer(shakeNonce) {
                Column(
                    Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(puzzle.attempts) { index ->
                        val guess = session.guesses.getOrNull(index)
                        val isCurrentRow = index == session.guesses.size
                        val isFreshFlip = guess != null && index == lastRevealedRow && !reduced
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(puzzle.answer.length) { col ->
                                val mark = guess?.marks?.get(col)
                                val typed = if (isCurrentRow) input.getOrNull(col) else null
                                val hinted = if (isCurrentRow && typed == null) session.guessReveals[col] else null
                                val letter = guess?.word?.getOrNull(col) ?: typed ?: hinted
                                val bg = when {
                                    mark != null -> markColor(mark)
                                    typed != null -> Color(0xFF16525E)
                                    hinted != null -> Color(0xFF284F3B)
                                    else -> Color(0xCC0D3942)
                                }
                                val borderCol = when {
                                    mark != null -> GoldLight.copy(alpha = 0.85f)
                                    typed != null -> GoldLight
                                    hinted != null -> Gold
                                    else -> Color(0xFF3E7880)
                                }

                                val flipAnim = remember(index, col, guess?.word) { Animatable(0f) }
                                LaunchedEffect(guess?.word) {
                                    if (isFreshFlip) {
                                        delay(col * 85L)
                                        flipAnim.animateTo(90f, tween(110))
                                        flipAnim.snapTo(-90f)
                                        flipAnim.animateTo(0f, tween(130))
                                    } else {
                                        flipAnim.snapTo(0f)
                                    }
                                }

                                Tile(
                                    label = letter?.toString().orEmpty(),
                                    color = bg,
                                    textColor = if (hinted != null && typed == null) GoldLight else Color.White,
                                    reduced = reduced,
                                    minHeight = tileHeight.value.roundToInt(),
                                    borderColor = borderCol,
                                    modifier = Modifier
                                        .graphicsLayer {
                                            rotationX = flipAnim.value
                                            cameraDistance = 12f * density
                                        }
                                        .semantics {
                                            contentDescription = "Attempt ${index + 1}, position ${col + 1}, ${letter ?: "empty"} ${mark?.name.orEmpty()}"
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Responsive Framed QWERTY Keyboard Tray
            Box(
                Modifier.fillMaxWidth()
                    .padding(bottom = 2.dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xDD103E47), Color(0xEE08242B))), RoundedCornerShape(16.dp))
                    .border(1.5.dp, Gold.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Keyboard(
                    reduced = reduced,
                    marks = keyboardMarks(session.guesses),
                    keyHeight = keyHeight.value.roundToInt(),
                    onBackspace = {
                        if (input.isNotEmpty()) {
                            input = input.dropLast(1)
                            onCue(FeedbackCue.TILE_TAP)
                        }
                    },
                    onEnter = {
                        if (input.length == puzzle.answer.length) onAction(Action.Guess(input))
                        else onCue(FeedbackCue.WORD_INCORRECT)
                    },
                    enterEnabled = input.length == puzzle.answer.length
                ) { letter ->
                    if (input.length < puzzle.answer.length) {
                        input += letter
                        onCue(FeedbackCue.TILE_TAP)
                    }
                }
            }
        }
    }
}

@Composable
fun Keyboard(
    reduced: Boolean, marks: Map<Char, Mark> = emptyMap(),
    keyHeight: Int = 40,
    onBackspace: (() -> Unit)? = null, onEnter: (() -> Unit)? = null,
    enterEnabled: Boolean = true, press: (Char) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("QWERTYUIOP", "ASDFGHJKL").forEach { keys ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                keys.forEach { letter ->
                    val mark = marks[letter]
                    Tile(
                        label = letter.toString(),
                        color = markColor(mark),
                        click = { press(letter) },
                        textColor = Color.White,
                        reduced = reduced,
                        minHeight = keyHeight,
                        borderColor = Color(0xFF477A82),
                        modifier = Modifier.semantics { contentDescription = "$letter ${mark?.name.orEmpty()}" }
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (onBackspace != null) {
                Tile(
                    label = "⌫",
                    color = Color(0xFF1A4E59),
                    click = onBackspace,
                    textColor = Cream,
                    reduced = reduced,
                    minHeight = keyHeight,
                    borderColor = Gold.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1.3f).semantics { contentDescription = "Backspace" }
                )
            }
            "ZXCVBNM".forEach { letter ->
                val mark = marks[letter]
                Tile(
                    label = letter.toString(),
                    color = markColor(mark),
                    click = { press(letter) },
                    textColor = Color.White,
                    reduced = reduced,
                    minHeight = keyHeight,
                    borderColor = Color(0xFF477A82),
                    modifier = Modifier.semantics { contentDescription = "$letter ${mark?.name.orEmpty()}" }
                )
            }
            if (onEnter != null) {
                Tile(
                    label = "GO",
                    color = if (enterEnabled) EmeraldBright else Color(0xFF283D47),
                    click = if (enterEnabled) onEnter else null,
                    textColor = Color.White,
                    reduced = reduced,
                    minHeight = keyHeight,
                    borderColor = if (enterEnabled) GoldLight else Color(0xFF477A82),
                    modifier = Modifier.weight(1.4f).semantics { contentDescription = "Submit guess" }.testTag("guess_enter")
                )
            }
        }
    }
}

private fun markColor(mark: Mark?): Color = when (mark) {
    Mark.EXACT -> EmeraldBright
    Mark.PRESENT -> AmberTile
    Mark.ABSENT -> SlateTile
    null -> Color(0xFF134852)
}

@Composable
fun <T> Modifier.boardDrag(
    geometry: Any, hit: (Offset) -> T?, update: (Offset, Offset, Boolean) -> Unit, finish: (Boolean) -> Unit
): Modifier {
    val currentHit by rememberUpdatedState(hit)
    val currentUpdate by rememberUpdatedState(update)
    val currentFinish by rememberUpdatedState(finish)
    return pointerInput(geometry) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (currentHit(down.position) == null) return@awaitEachGesture
            var moved = false
            var completed = false
            var previous = down.position
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.any { it.id != down.id && it.pressed } || change.isConsumed) break
                    if (!change.pressed) {
                        if (moved) {
                            currentUpdate(previous, change.position, true)
                            change.consume()
                        }
                        completed = true
                        break
                    }
                    if (moved || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        currentUpdate(previous, change.position, moved)
                        previous = change.position
                        moved = true
                        change.consume()
                    }
                }
            } finally {
                if (moved) currentFinish(completed)
            }
        }
    }
}
