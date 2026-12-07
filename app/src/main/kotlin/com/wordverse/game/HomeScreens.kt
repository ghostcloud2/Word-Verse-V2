package com.wordverse.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordverse.engine.Catalog
import com.wordverse.engine.Mode
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun WelcomeScreen(start: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val bobPhase = if (reduced) 0f else {
        val inf = rememberInfiniteTransition(label = "welcomeBob")
        val v by inf.animateFloat(
            0f, (2f * PI).toFloat(),
            infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
            label = "bobPhase"
        )
        v
    }

    Spacer(Modifier.height(8.dp))
    Text(
        "Welcome to", color = Cream, fontFamily = PlayfairFont,
        fontWeight = FontWeight.Bold, fontSize = 24.sp
    )
    Box(
        Modifier.fillMaxWidth(0.9f).shadow(12.dp, RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(VioletBright, Violet, Color(0xFF3E1256))), RoundedCornerShape(24.dp))
            .border(2.5.dp, Brush.horizontalGradient(listOf(GoldDark, GoldLight, GoldDark)), RoundedCornerShape(24.dp))
            .padding(vertical = 12.dp, horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "WordVerse", color = GoldLight, fontFamily = PlayfairFont,
            fontWeight = FontWeight.Bold, fontSize = 36.sp
        )
    }

    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val bookCenter = Offset(w * 0.5f, h * 0.72f)
            drawCircle(
                Brush.radialGradient(
                    listOf(GoldLight.copy(alpha = 0.52f), Gold.copy(alpha = 0.16f), Color.Transparent),
                    Offset(w * 0.5f, h * 0.52f), w * 0.42f
                ),
                w * 0.42f, Offset(w * 0.5f, h * 0.52f)
            )
            val leftPage = Path().apply {
                moveTo(bookCenter.x, bookCenter.y + 18.dp.toPx())
                quadraticTo(bookCenter.x - 52.dp.toPx(), bookCenter.y - 4.dp.toPx(), bookCenter.x - 95.dp.toPx(), bookCenter.y + 10.dp.toPx())
                lineTo(bookCenter.x - 82.dp.toPx(), bookCenter.y - 28.dp.toPx())
                quadraticTo(bookCenter.x - 42.dp.toPx(), bookCenter.y - 36.dp.toPx(), bookCenter.x, bookCenter.y - 16.dp.toPx())
                close()
            }
            val rightPage = Path().apply {
                moveTo(bookCenter.x, bookCenter.y + 18.dp.toPx())
                quadraticTo(bookCenter.x + 52.dp.toPx(), bookCenter.y - 4.dp.toPx(), bookCenter.x + 95.dp.toPx(), bookCenter.y + 10.dp.toPx())
                lineTo(bookCenter.x + 82.dp.toPx(), bookCenter.y - 28.dp.toPx())
                quadraticTo(bookCenter.x + 42.dp.toPx(), bookCenter.y - 36.dp.toPx(), bookCenter.x, bookCenter.y - 16.dp.toPx())
                close()
            }
            drawRoundRect(
                Color(0xFF5D3A1A),
                Offset(bookCenter.x - 102.dp.toPx(), bookCenter.y + 4.dp.toPx()),
                Size(204.dp.toPx(), 20.dp.toPx()),
                androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
            )
            drawPath(leftPage, Cream)
            drawPath(rightPage, Parchment)
            drawPath(leftPage, GoldDark, style = Stroke(1.5.dp.toPx()))
            drawPath(rightPage, GoldDark, style = Stroke(1.5.dp.toPx()))
        }
        val tileLetters = listOf(
            Triple("W", (-86).dp, (-28).dp),
            Triple("O", (-28).dp, (-6).dp),
            Triple("R", 28.dp, (-42).dp),
            Triple("D", 84.dp, (-12).dp)
        )
        tileLetters.forEachIndexed { idx, (ch, dx, dy) ->
            val bobOffset = if (reduced) 0f else sin(bobPhase + idx * 1.1f) * 8f
            Box(
                Modifier.offset(x = dx, y = dy)
                    .graphicsLayer { translationY = bobOffset }
                    .size(48.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(GoldLight, Gold)), RoundedCornerShape(12.dp))
                    .border(2.dp, Cream, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(ch, color = Color(0xFF472800), fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
            }
        }
    }

    Text(
        "Five word puzzles in one adventure", color = Mist,
        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Mode.entries.forEach { mode ->
            Column(
                Modifier.weight(1f)
                    .background(DeepTeal.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ModeMiniGlyph(mode, true)
                Spacer(Modifier.height(4.dp))
                Text(
                    mode.label.removePrefix("Word "), color = Cream,
                    fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    ActionButton("Continue", start, Modifier.fillMaxWidth().testTag("continue_button"))
    TextButton(onClick = start, modifier = Modifier.testTag("skip_intro_button")) {
        Text("Skip introduction", color = Mist, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun HomeDashboard(ui: GameUi, model: GameViewModel) {
    val reduced = LocalReducedMotion.current
    val results = ui.snapshot.results
    val level = OfflineCoach.playerLevel(results)
    val xpInto = OfflineCoach.xpIntoLevel(results)
    val animatedXp by animateFloatAsState(
        targetValue = (xpInto / 100f).coerceIn(0.06f, 1f),
        animationSpec = if (reduced) snap() else tween(450),
        label = "xpBar"
    )
    val unlockedAdventure = nextAdventure(results)
    val streakDays = streak(results)
    val coachPick = remember(results, streakDays) { OfflineCoach.recommendPractice(results, streakDays) }

    // Top Player HUD Row
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(48.dp)
                .bubblePress(reduced = reduced)
                .clickable(role = Role.Button) { model.navigate(Screen.PROFILE) }
                .semantics { contentDescription = "Open player profile" }
                .testTag("profile_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(44.dp)
                    .background(Brush.verticalGradient(listOf(Teal, Ink)), CircleShape)
                    .border(2.dp, GoldLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    ui.settings.name.take(1).uppercase(), color = GoldLight,
                    fontFamily = PlayfairFont, fontWeight = FontWeight.Bold, fontSize = 18.sp
                )
            }
            Box(
                Modifier.align(Alignment.BottomEnd).background(VioletBright, CircleShape)
                    .border(1.dp, GoldLight, CircleShape).padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text("$level", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        Column(Modifier.weight(1f).clickable { model.navigate(Screen.PROFILE) }) {
            Text(
                ui.settings.name, color = Cream, fontWeight = FontWeight.Bold,
                fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Box(
                Modifier.fillMaxWidth().height(10.dp).background(Ink.copy(alpha = 0.7f), PillShape)
                    .border(1.dp, Gold.copy(alpha = 0.65f), PillShape).padding(1.5.dp)
            ) {
                Box(
                    Modifier.fillMaxWidth(animatedXp).fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(VioletBright, Color(0xFFDA7BFF))), PillShape)
                )
            }
            Text("$xpInto / 100 XP", color = Mist, fontSize = 10.sp)
        }

        CoinPill(ui.snapshot.balance, onClick = { model.navigate(Screen.SHOP) }, modifier = Modifier.testTag("coin_pill"))

        CircleIconButton(
            onClick = { model.navigate(Screen.SETTINGS) },
            description = "Settings",
            modifier = Modifier.testTag("settings_button"),
            size = 44.dp
        ) {
            Canvas(Modifier.size(20.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(GoldLight, size.minDimension * 0.24f, c, style = Stroke(2.2.dp.toPx()))
                drawCircle(GoldLight, size.minDimension * 0.1f, c)
                repeat(8) { i ->
                    val a = i * Math.PI / 4.0
                    val p1 = Offset(
                        c.x + (size.minDimension * 0.30f * kotlin.math.cos(a)).toFloat(),
                        c.y + (size.minDimension * 0.30f * kotlin.math.sin(a)).toFloat()
                    )
                    val p2 = Offset(
                        c.x + (size.minDimension * 0.43f * kotlin.math.cos(a)).toFloat(),
                        c.y + (size.minDimension * 0.43f * kotlin.math.sin(a)).toFloat()
                    )
                    drawLine(GoldLight, p1, p2, 2.4.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }

    // WordVerse Crest Banner
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("W", "W").forEach { letter ->
                Box(
                    Modifier.size(24.dp).background(Brush.verticalGradient(listOf(GoldLight, Gold)), RoundedCornerShape(5.dp))
                        .border(1.dp, Cream, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(letter, color = Color(0xFF543000), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
            }
        }
        Text(
            "WordVerse", color = GoldLight, fontFamily = PlayfairFont,
            fontWeight = FontWeight.Bold, fontSize = 30.sp
        )
        Box(
            Modifier.background(Brush.horizontalGradient(listOf(Violet, VioletBright, Violet)), PillShape)
                .border(1.dp, Gold.copy(alpha = 0.85f), PillShape)
                .padding(horizontal = 16.dp, vertical = 3.dp)
        ) {
            Text("The Ultimate Word Adventure", color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    // Daily Streak & Adventure Progress Row
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.weight(1f)
                .bubblePress(reduced = reduced)
                .shadow(6.dp, CardShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF1F3849), Ink)), CardShape)
                .border(1.5.dp, Gold.copy(alpha = 0.8f), CardShape)
                .clip(CardShape).clickable { model.navigate(Screen.DAILY) }
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(34.dp).background(Brush.radialGradient(listOf(Color(0xFFFFD059), Color(0xFFFF5E2B))), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("🔥", fontSize = 16.sp)
            }
            Column {
                Text("Daily Streak", color = Mist, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("$streakDays Days", color = Cream, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        Row(
            Modifier.weight(1f)
                .bubblePress(reduced = reduced)
                .shadow(6.dp, CardShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF1F3849), Ink)), CardShape)
                .border(1.5.dp, Gold.copy(alpha = 0.8f), CardShape)
                .clip(CardShape).clickable { model.navigate(Screen.ADVENTURE) }
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(34.dp).background(Brush.radialGradient(listOf(EmeraldBright, Grass)), CircleShape)
                    .border(1.dp, GoldLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ModeMiniGlyph(Mode.SEARCH, true)
            }
            Column(Modifier.weight(1f)) {
                Text("Adventure", color = Mist, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("Level $unlockedAdventure", color = Cream, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(3.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).background(Ink, PillShape)) {
                    Box(
                        Modifier.fillMaxWidth((unlockedAdventure.toFloat() / Catalog.campaignSize).coerceIn(0.08f, 1f))
                            .fillMaxHeight().background(EmeraldBright, PillShape)
                    )
                }
            }
        }
    }

    ui.snapshot.resume?.let { record ->
        ActionButton(
            "Resume ${Mode.valueOf(record.mode).label}",
            model::resume,
            Modifier.fillMaxWidth().testTag("resume_button")
        )
    }

    // 5 Illustrated Game Mode Cards (2x2 + 1 Wide)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ModeDashboardCard(
            mode = Mode.CONNECT,
            subtitle = "Swipe letters to form words",
            topColor = Color(0xFF8341A8),
            bottomColor = Color(0xFF471B66),
            modifier = Modifier.weight(1f).testTag("mode_card_connect"),
            onClick = { model.practice(Mode.CONNECT) }
        ) { MiniConnectIllustration() }

        ModeDashboardCard(
            mode = Mode.GUESS,
            subtitle = "Guess the hidden word",
            topColor = Color(0xFF3A9D50),
            bottomColor = Color(0xFF1A5A2B),
            modifier = Modifier.weight(1f).testTag("mode_card_guess"),
            onClick = { model.practice(Mode.GUESS, coachPick.suggestedGuessLength) }
        ) { MiniGuessIllustration() }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ModeDashboardCard(
            mode = Mode.SEARCH,
            subtitle = "Find hidden words in the grid",
            topColor = Color(0xFF2874B8),
            bottomColor = Color(0xFF123F6D),
            modifier = Modifier.weight(1f).testTag("mode_card_search"),
            onClick = { model.practice(Mode.SEARCH) }
        ) { MiniSearchIllustration() }

        ModeDashboardCard(
            mode = Mode.CROSSWORD,
            subtitle = "Solve clues to complete puzzle",
            topColor = Color(0xFFC47A2A),
            bottomColor = Color(0xFF703F11),
            modifier = Modifier.weight(1f).testTag("mode_card_crossword"),
            onClick = { model.practice(Mode.CROSSWORD) }
        ) { MiniCrosswordIllustration() }
    }

    // Wide Word Connections Card
    Row(
        Modifier.fillMaxWidth()
            .testTag("mode_card_connections")
            .bubblePress(reduced = reduced)
            .shadow(8.dp, CardShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF7E469E), Color(0xFF451C66))), CardShape)
            .border(1.8.dp, Brush.horizontalGradient(listOf(GoldDark, GoldLight, GoldDark)), CardShape)
            .clip(CardShape).clickable { model.practice(Mode.CONNECTIONS) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniConnectionsIllustration()
            Text(
                Mode.CONNECTIONS.label, color = Cream, fontFamily = PlayfairFont,
                fontWeight = FontWeight.Bold, fontSize = 18.sp
            )
            Text("Group words by their hidden relationship", color = Mist, fontSize = 12.sp)
        }
    }

    // Offline Coach Pick + Word Marathon Row
    Panel(
        title = "Coach's Pick · ${coachPick.title}",
        subtitle = coachPick.reason,
        icon = "✦",
        color = Navy,
        onClick = {
            model.practice(
                coachPick.mode,
                if (coachPick.mode == Mode.GUESS) coachPick.suggestedGuessLength else 5
            )
        },
        modifier = Modifier.testTag("coach_pick_card")
    )

    Panel(
        "Word Marathon", "5-mode challenge", "5", Berry,
        onClick = { model.navigate(Screen.MARATHON) },
        modifier = Modifier.testTag("marathon_card")
    )
}

@Composable
private fun ModeDashboardCard(
    mode: Mode, subtitle: String, topColor: Color, bottomColor: Color,
    modifier: Modifier = Modifier, onClick: () -> Unit, illustration: @Composable () -> Unit
) {
    val reduced = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.94f else 1f,
        animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "modeCardScale"
    )
    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(8.dp, CardShape)
            .background(bottomColor.copy(alpha = 0.85f), CardShape)
            .padding(bottom = if (pressed) 1.dp else 3.5.dp)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)), CardShape)
                .border(1.8.dp, Brush.verticalGradient(listOf(GoldLight, GoldDark)), CardShape)
                .clip(CardShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(Modifier.height(58.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                illustration()
            }
            Text(
                mode.label, color = Cream, fontFamily = PlayfairFont, fontWeight = FontWeight.Bold,
                fontSize = 15.sp, textAlign = TextAlign.Center, maxLines = 1
            )
            Text(
                subtitle, color = Cream.copy(alpha = 0.88f), fontSize = 11.sp,
                textAlign = TextAlign.Center, maxLines = 2, lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun MiniConnectIllustration() {
    Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val top = Offset(size.width * 0.5f, size.height * 0.22f)
            val left = Offset(size.width * 0.22f, size.height * 0.6f)
            val right = Offset(size.width * 0.78f, size.height * 0.6f)
            val bot = Offset(size.width * 0.5f, size.height * 0.82f)
            drawLine(GoldLight, top, left, 2.5.dp.toPx())
            drawLine(GoldLight, left, bot, 2.5.dp.toPx())
            drawLine(GoldLight, bot, right, 2.5.dp.toPx())
        }
        listOf(
            Triple("W", 0.dp, (-15).dp),
            Triple("O", (-17).dp, 4.dp),
            Triple("R", 17.dp, 4.dp),
            Triple("D", 0.dp, 18.dp)
        ).forEach { (ch, dx, dy) ->
            Box(
                Modifier.offset(dx, dy).size(20.dp)
                    .background(Brush.verticalGradient(listOf(GoldLight, Gold)), CircleShape)
                    .border(1.dp, Cream, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(ch, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun MiniGuessIllustration() {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("W" to EmeraldBright, "O" to AmberTile, "R" to Teal, "D" to AmberTile, "S" to SlateTile).forEach { (ch, bg) ->
            Box(
                Modifier.size(23.dp).background(bg, RoundedCornerShape(5.dp))
                    .border(1.dp, GoldLight.copy(alpha = 0.8f), RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(ch, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MiniSearchIllustration() {
    Box(
        Modifier.background(Parchment, RoundedCornerShape(8.dp))
            .border(1.5.dp, Gold, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.background(Color(0xFF9DF069), PillShape).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text("W O R D", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp)
            }
            Box(Modifier.background(Color(0xFFFFB2DA), PillShape).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text("S E A R C H", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun MiniCrosswordIllustration() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.size(15.dp).background(Cream, RoundedCornerShape(3.dp)).border(1.dp, GoldDark, RoundedCornerShape(3.dp)))
            Box(Modifier.size(15.dp).background(VioletBright, RoundedCornerShape(3.dp)).border(1.dp, GoldLight, RoundedCornerShape(3.dp)))
            Box(Modifier.size(15.dp).background(Cream, RoundedCornerShape(3.dp)).border(1.dp, GoldDark, RoundedCornerShape(3.dp)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.size(15.dp).background(Color.Transparent))
            Box(Modifier.size(15.dp).background(Cream, RoundedCornerShape(3.dp)).border(1.dp, GoldDark, RoundedCornerShape(3.dp)))
            Box(Modifier.size(15.dp).background(Color.Transparent))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.size(15.dp).background(Cream, RoundedCornerShape(3.dp)).border(1.dp, GoldDark, RoundedCornerShape(3.dp)))
            Box(Modifier.size(15.dp).background(Cream, RoundedCornerShape(3.dp)).border(1.dp, GoldDark, RoundedCornerShape(3.dp)))
            Box(Modifier.size(15.dp).background(Cream, RoundedCornerShape(3.dp)).border(1.dp, GoldDark, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
private fun MiniConnectionsIllustration() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniGroupChip("APPLE", Color(0xFFB79CFF))
                MiniGroupChip("BANANA", Color(0xFFFFF0A8))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniGroupChip("ORANGE", Color(0xFFFFC86B))
                MiniGroupChip("MANGO", Color(0xFFFFA8CE))
            }
        }
        Text("➔", color = GoldLight, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Box(
            Modifier.size(36.dp).background(Brush.radialGradient(listOf(GoldLight, Gold)), CircleShape)
                .border(1.5.dp, Cream, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("4×4", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RowScope.MiniGroupChip(label: String, bg: Color) {
    Box(
        Modifier.weight(1f).background(bg, RoundedCornerShape(6.dp)).padding(vertical = 3.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
fun AdventureMapScreen(ui: GameUi, start: (Int) -> Unit) {
    val reduced = LocalReducedMotion.current
    val unlocked = nextAdventure(ui.snapshot.results)
    val worldIdx = (unlocked - 1) / Mode.entries.size
    val levels = remember { (1..Catalog.campaignSize).toList() }
    val scroll = rememberLazyListState((unlocked - 2).coerceAtLeast(0))
    val adventureResults = remember(ui.snapshot.results) {
        ui.snapshot.results.filter { it.runId == "adventure/v1" }.associateBy { it.slot }
    }
    val totalStars = adventureResults.values.sumOf { it.stars }
    val pulseScale = if (reduced) 1f else {
        val inf = rememberInfiniteTransition(label = "nodePulse")
        val v by inf.animateFloat(
            0.96f, 1.07f,
            infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "frontierScale"
        )
        v
    }

    WordVerseHeaderBanner(
        "Adventure Map",
        "${Catalog.worlds[worldIdx]} · Level $unlocked/${Catalog.campaignSize} · ★ $totalStars",
        Grass
    )
    Spacer(Modifier.height(4.dp))

    LazyColumn(
        Modifier.fillMaxWidth().fillMaxHeight().testTag("adventure_list"),
        state = scroll,
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        itemsIndexed(levels, key = { _, slot -> slot }) { index, slot ->
            val biomeIndex = (slot - 1) / 5
            val biomeColors = listOf(
                Color(0xFF1F5D40), Color(0xFF17708B), Color(0xFF2B567C),
                Color(0xFF8C5A34), Color(0xFF7D3E63), Color(0xFF2D256B)
            )
            val completed = adventureResults[slot]
            val isCurrent = slot == unlocked && completed == null
            val isUnlocked = slot <= unlocked
            val offsetFraction = when (index % 4) {
                0 -> -0.26f
                1 -> 0.0f
                2 -> 0.26f
                else -> 0.0f
            }

            if ((slot - 1) % 5 == 0) {
                val chapterRange = slot..(slot + 4)
                val chapterCleared = chapterRange.count { it in adventureResults }
                val chapterStars = chapterRange.sumOf { adventureResults[it]?.stars ?: 0 }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, biomeColors[biomeIndex], Color.Transparent)))
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Chapter ${biomeIndex + 1} · ${Catalog.worlds[biomeIndex]}",
                        color = GoldLight, fontFamily = PlayfairFont, fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                    Text(
                        "$chapterCleared/5 · ★ $chapterStars/15",
                        color = Cream, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Box(Modifier.fillMaxWidth().height(84.dp)) {
                Canvas(Modifier.matchParentSize()) {
                    val w = size.width; val h = size.height
                    val curX = w * (0.5f + offsetFraction)
                    val nextOffset = when ((index + 1) % 4) {
                        0 -> -0.26f; 1 -> 0.0f; 2 -> 0.26f; else -> 0.0f
                    }
                    val nextX = w * (0.5f + nextOffset)
                    if (index < levels.lastIndex) {
                        drawLine(
                            color = if (isUnlocked) GoldLight.copy(alpha = 0.85f) else Mist.copy(alpha = 0.35f),
                            start = Offset(curX, h * 0.5f),
                            end = Offset(nextX, h * 1.5f),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))
                        )
                    }
                }

                Row(
                    Modifier.align(Alignment.Center).fillMaxWidth()
                        .padding(
                            start = if (offsetFraction > 0) 110.dp else 12.dp,
                            end = if (offsetFraction < 0) 110.dp else 12.dp
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val nodeFill = when {
                        completed != null -> listOf(GoldLight, Gold, GoldDark)
                        isCurrent -> listOf(EmeraldBright, Grass, DeepTeal)
                        else -> listOf(Color(0xFF425066), Color(0xFF232B3A))
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .graphicsLayer {
                                if (isCurrent) {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                }
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = isUnlocked) { start(slot) }
                            .padding(4.dp)
                            .testTag("adventure_node_$slot")
                    ) {
                        Box(
                            Modifier.size(if (isCurrent) 58.dp else 52.dp)
                                .shadow(if (isUnlocked) 8.dp else 2.dp, CircleShape)
                                .background(Brush.verticalGradient(nodeFill), CircleShape)
                                .border(if (isCurrent) 3.dp else 2.dp, if (isUnlocked) Cream else SlateTile, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                slot.toString(),
                                color = if (completed != null) Ink else Cream,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                        if (completed != null) {
                            Text("★".repeat(completed.stars), color = GoldLight, fontSize = 12.sp)
                        } else {
                            Text(
                                Catalog.campaignMode(slot).label.removePrefix("Word "),
                                color = if (isCurrent) GoldLight else Mist.copy(alpha = 0.7f),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
