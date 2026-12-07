package com.wordverse.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordverse.engine.Mode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

val Ink = Color(0xFF0A1720)
val Teal = Color(0xFF103F48)
val DeepTeal = Color(0xFF0A2B33)
val Navy = Color(0xFF1D2944)
val Gold = Color(0xFFE7BA4E)
val GoldLight = Color(0xFFFFE596)
val GoldDark = Color(0xFFA37620)
val Cream = Color(0xFFFFF4DC)
val Parchment = Color(0xFFF6E7C4)
val Mist = Color(0xFFCDE4DF)
val Violet = Color(0xFF6B2D8B)
val VioletBright = Color(0xFF9147B8)
val Grass = Color(0xFF217A42)
val EmeraldBright = Color(0xFF2FA852)
val Berry = Color(0xFF9C3559)
val AmberTile = Color(0xFFE0A422)
val SlateTile = Color(0xFF56606E)
val Line = Color(0xFF7B5A2C)

val CardShape = RoundedCornerShape(20.dp)
val PillShape = RoundedCornerShape(50)

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalLightTheme = staticCompositionLocalOf { false }

val PlayfairFont = FontFamily(Font(R.font.playfair_display, FontWeight.Bold))
val NunitoFont = FontFamily(Font(R.font.nunito, FontWeight.Normal))

val WordVerseTypography = Typography(
    displayMedium = TextStyle(fontFamily = PlayfairFont, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = PlayfairFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = PlayfairFont, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = NunitoFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = NunitoFont, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = NunitoFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = NunitoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp)
)

fun Modifier.bubblePress(enabled: Boolean = true, reduced: Boolean? = null): Modifier = composed {
    val isReduced = reduced ?: LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed && !isReduced) 0.94f else 1f,
        animationSpec = if (isReduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "bubbleScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun ShakeContainer(shakeNonce: Long, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduced = LocalReducedMotion.current
    val offset = remember { Animatable(0f) }
    LaunchedEffect(shakeNonce) {
        if (shakeNonce > 0L && !reduced) {
            offset.snapTo(0f)
            val pattern = listOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)
            pattern.forEach { target ->
                offset.animateTo(target, tween(38))
            }
        }
    }
    Box(modifier.graphicsLayer { translationX = offset.value }) {
        content()
    }
}

@Composable
fun Heading(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            title, color = Cream, style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center, fontFamily = PlayfairFont, fontWeight = FontWeight.Bold
        )
        if (subtitle != null) {
            Text(
                subtitle, color = Mist, style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun Panel(
    title: String, subtitle: String? = null, icon: String? = null,
    color: Color = Teal, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier
) {
    val light = LocalLightTheme.current
    val surfaceTop = if (light && color == Teal) Color(0xFFFAF0D8) else color
    val surfaceBot = if (light && color == Teal) Color(0xFFEAD9B3) else DeepTeal
    val titleColor = if (light && color == Teal) Ink else Cream
    val subColor = if (light && color == Teal) Color(0xFF3A4B54) else Mist

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed && !reduced) 0.97f else 1f,
        animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "panelScale"
    )
    val clickable = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onClick
    )

    Box(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(6.dp, CardShape)
            .background(GoldDark.copy(alpha = 0.7f), CardShape)
            .padding(bottom = 3.dp)
    ) {
        Row(
            Modifier.fillMaxWidth()
                .border(1.5.dp, Brush.verticalGradient(listOf(GoldLight, GoldDark)), CardShape)
                .background(Brush.verticalGradient(listOf(surfaceTop, surfaceBot)), CardShape)
                .clip(CardShape)
                .then(clickable)
                .heightIn(min = 52.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Box(
                    Modifier.size(34.dp)
                        .background(Brush.verticalGradient(listOf(GoldLight, Gold)), CircleShape)
                        .border(1.dp, Cream, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(icon, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = titleColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) Text(subtitle, color = subColor, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun ActionButton(
    title: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, primary: Boolean = true, accent: Color? = null
) {
    val reduced = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed && !reduced) 0.94f else 1f,
        animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "btnScale"
    )
    val lipHeight = if (enabled && pressed) 1.dp else 4.dp

    val top = accent ?: when {
        !enabled -> Color(0xFF283448)
        primary -> VioletBright
        else -> Color(0xFF1A616E)
    }
    val bottom = if (accent != null) accent.copy(alpha = 0.78f) else when {
        !enabled -> Color(0xFF172030)
        primary -> Color(0xFF471963)
        else -> DeepTeal
    }
    val lipColor = if (!enabled) Color(0xFF0E141E) else bottom.copy(alpha = 1f)

    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (enabled) 6.dp else 1.dp, PillShape)
            .background(lipColor, PillShape)
            .padding(bottom = lipHeight)
    ) {
        Box(
            Modifier.fillMaxWidth()
                .border(1.5.dp, if (enabled) GoldLight else Line.copy(alpha = 0.55f), PillShape)
                .background(Brush.verticalGradient(listOf(top, bottom)), PillShape)
                .clip(PillShape)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title,
                color = if (enabled) Cream else Mist.copy(alpha = 0.55f),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RowScope.Tile(
    label: String, color: Color, click: (() -> Unit)? = null, textColor: Color = Cream,
    reduced: Boolean = false, modifier: Modifier = Modifier, minHeight: Int = 38, borderColor: Color = Gold.copy(alpha = 0.75f)
) {
    val shape = RoundedCornerShape(10.dp)
    val animated by animateColorAsState(color, if (reduced) snap() else tween(140), label = "tile fill")
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (click != null && pressed && !reduced) 0.92f else 1f,
        animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "tileScale"
    )

    Box(
        Modifier.weight(1f).then(modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = minHeight.dp)
            .shadow(3.dp, shape)
            .background(animated.copy(alpha = 0.6f), shape)
            .padding(bottom = if (click != null && pressed) 1.dp else 2.5.dp)
    ) {
        Box(
            Modifier.matchParentSize()
                .border(1.3.dp, borderColor, shape)
                .background(Brush.verticalGradient(listOf(animated, animated.copy(alpha = 0.88f))), shape)
                .clip(shape)
                .then(
                    if (click == null) Modifier
                    else Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = click
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label, color = textColor, textAlign = TextAlign.Center,
                fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1
            )
        }
    }
}

@Composable
fun CircleIconButton(
    onClick: () -> Unit, description: String, modifier: Modifier = Modifier,
    size: Dp = 48.dp, fill: Color = DeepTeal, borderColor: Color = Gold,
    enabled: Boolean = true, badge: String? = null, content: @Composable BoxScope.() -> Unit
) {
    val reduced = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed && !reduced) 0.90f else 1f,
        animationSpec = if (reduced) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "circleBtnScale"
    )
    Box(modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize()
                .shadow(6.dp, CircleShape)
                .background(Brush.verticalGradient(listOf(fill.copy(alpha = 0.96f), Ink)), CircleShape)
                .border(2.dp, Brush.verticalGradient(listOf(GoldLight, borderColor)), CircleShape)
                .clip(CircleShape)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
            content = content
        )
        if (badge != null) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp)
                    .background(Color(0xFFD9383A), CircleShape)
                    .border(1.dp, GoldLight, CircleShape)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun CoinPill(balance: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val animatedBalance by animateIntAsState(
        targetValue = balance.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
        animationSpec = if (reduced) snap() else tween(450),
        label = "coinCounter"
    )
    Row(
        modifier.heightIn(min = 48.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.shadow(5.dp, PillShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF17454D), DeepTeal)), PillShape)
                .border(1.5.dp, Brush.horizontalGradient(listOf(Gold, GoldLight, GoldDark)), PillShape)
                .clip(PillShape).clickable(onClick = onClick)
                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                Modifier.size(24.dp).background(Brush.radialGradient(listOf(GoldLight, Gold, GoldDark)), CircleShape)
                    .border(1.dp, Cream, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("$", color = Color(0xFF5C3B00), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
            Text("%,d".format(animatedBalance), color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Box(
                Modifier.size(22.dp).background(Brush.verticalGradient(listOf(EmeraldBright, Grass)), CircleShape)
                    .border(1.dp, GoldLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun WordVerseHeaderBanner(title: String, subtitle: String? = null, accent: Color = Violet) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.shadow(8.dp, PillShape)
                .background(Brush.verticalGradient(listOf(Teal, DeepTeal)), PillShape)
                .border(2.dp, Brush.horizontalGradient(listOf(GoldDark, GoldLight, GoldDark)), PillShape)
                .padding(horizontal = 22.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title, color = GoldLight, fontFamily = PlayfairFont, fontWeight = FontWeight.Bold,
                fontSize = 20.sp, textAlign = TextAlign.Center
            )
        }
        if (subtitle != null) {
            Box(
                Modifier.offset(y = (-3).dp)
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.9f), accent, accent.copy(alpha = 0.9f))), PillShape)
                    .border(1.dp, Gold.copy(alpha = 0.85f), PillShape)
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text(subtitle, color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ModeSwitcherRibbon(current: Mode, onSelect: (Mode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Mode.entries.forEach { mode ->
            val active = mode == current
            val shortLabel = when (mode) {
                Mode.CONNECT -> "Connect"
                Mode.GUESS -> "Guess"
                Mode.SEARCH -> "Search"
                Mode.CROSSWORD -> "Cross"
                Mode.CONNECTIONS -> "Groups"
            }
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .padding(vertical = 2.dp)
                    .shadow(if (active) 6.dp else 2.dp, RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            if (active) listOf(VioletBright, Violet) else listOf(Color(0xCC1B3A4B), Color(0xCC0D2330))
                        ),
                        RoundedCornerShape(12.dp)
                    )
                    .border(
                        if (active) 2.dp else 1.dp,
                        if (active) GoldLight else Gold.copy(alpha = 0.45f),
                        RoundedCornerShape(12.dp)
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ModeMiniGlyph(mode, active)
                    Text(
                        shortLabel, color = if (active) GoldLight else Mist,
                        fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ModeMiniGlyph(mode: Mode, active: Boolean) {
    val tint = if (active) GoldLight else Cream
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        when (mode) {
            Mode.CONNECT -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.2f, h * 0.8f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.8f, h * 0.8f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.8f, h * 0.8f), 1.5.dp.toPx())
                drawCircle(tint, 2.2.dp.toPx(), Offset(w * 0.5f, h * 0.2f))
                drawCircle(tint, 2.2.dp.toPx(), Offset(w * 0.2f, h * 0.8f))
                drawCircle(tint, 2.2.dp.toPx(), Offset(w * 0.8f, h * 0.8f))
            }
            Mode.GUESS -> {
                drawRoundRect(
                    tint, Offset(w * 0.12f, h * 0.12f), Size(w * 0.76f, h * 0.76f),
                    CornerRadius(3.dp.toPx()), style = Stroke(1.6.dp.toPx())
                )
                drawLine(tint, Offset(w * 0.3f, h * 0.32f), Offset(w * 0.42f, h * 0.7f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.42f, h * 0.7f), Offset(w * 0.5f, h * 0.45f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.5f, h * 0.45f), Offset(w * 0.58f, h * 0.7f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.58f, h * 0.7f), Offset(w * 0.7f, h * 0.32f), 1.5.dp.toPx())
            }
            Mode.SEARCH -> {
                repeat(3) { r ->
                    repeat(3) { c ->
                        drawCircle(tint, 1.5.dp.toPx(), Offset(w * (0.22f + c * 0.28f), h * (0.22f + r * 0.28f)))
                    }
                }
            }
            Mode.CROSSWORD -> {
                drawRect(tint, Offset(w * 0.15f, h * 0.15f), Size(w * 0.3f, h * 0.3f))
                drawRect(tint, Offset(w * 0.55f, h * 0.15f), Size(w * 0.3f, h * 0.3f))
                drawRect(tint, Offset(w * 0.15f, h * 0.55f), Size(w * 0.3f, h * 0.3f))
                drawRect(tint.copy(alpha = 0.45f), Offset(w * 0.55f, h * 0.55f), Size(w * 0.3f, h * 0.3f))
            }
            Mode.CONNECTIONS -> {
                repeat(3) { i ->
                    drawRoundRect(
                        tint, Offset(w * 0.12f, h * (0.14f + i * 0.28f)),
                        Size(w * 0.76f, h * 0.2f), CornerRadius(2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
fun BottomNavBar(current: Screen, onNavigate: (Screen) -> Unit) {
    val items = listOf(
        Triple("Shop", Screen.SHOP, 0),
        Triple("Daily", Screen.DAILY, 1),
        Triple("Home", Screen.HOME, 2),
        Triple("Adventure", Screen.ADVENTURE, 3),
        Triple("Trophies", Screen.ACHIEVEMENTS, 4)
    )
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 4.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp)
                .shadow(10.dp, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 16.dp, bottomEnd = 16.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF283A4E), Color(0xFF142130))),
                    RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                )
                .border(
                    1.5.dp, Brush.horizontalGradient(listOf(GoldDark, GoldLight, GoldDark)),
                    RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                )
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (label, screen, idx) ->
                val active = current == screen
                if (idx == 2) {
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(role = Role.Tab) { onNavigate(screen) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(44.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            if (active) listOf(GoldLight, Gold, GoldDark) else listOf(VioletBright, Violet)
                                        ),
                                        CircleShape
                                    )
                                    .border(2.dp, if (active) Cream else Gold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                NavVectorIcon(idx, if (active) Ink else Cream)
                            }
                            Text(label, color = if (active) GoldLight else Mist, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Tab) { onNavigate(screen) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            Modifier.size(30.dp)
                                .background(if (active) Gold.copy(alpha = 0.22f) else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            NavVectorIcon(idx, if (active) GoldLight else Mist)
                        }
                        Text(label, color = if (active) GoldLight else Mist, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun NavVectorIcon(index: Int, tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (index) {
            0 -> {
                drawRoundRect(tint, Offset(w * 0.16f, h * 0.42f), Size(w * 0.68f, h * 0.44f), CornerRadius(2.dp.toPx()), style = stroke)
                val roof = Path().apply {
                    moveTo(w * 0.1f, h * 0.42f); lineTo(w * 0.22f, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.18f); lineTo(w * 0.9f, h * 0.42f); close()
                }
                drawPath(roof, tint, style = stroke)
            }
            1 -> {
                drawRoundRect(tint, Offset(w * 0.15f, h * 0.22f), Size(w * 0.7f, h * 0.64f), CornerRadius(3.dp.toPx()), style = stroke)
                drawLine(tint, Offset(w * 0.15f, h * 0.42f), Offset(w * 0.85f, h * 0.42f), 1.6.dp.toPx())
                drawLine(tint, Offset(w * 0.34f, h * 0.12f), Offset(w * 0.34f, h * 0.28f), 1.8.dp.toPx(), StrokeCap.Round)
                drawLine(tint, Offset(w * 0.66f, h * 0.12f), Offset(w * 0.66f, h * 0.28f), 1.8.dp.toPx(), StrokeCap.Round)
                drawLine(tint, Offset(w * 0.35f, h * 0.62f), Offset(w * 0.47f, h * 0.74f), 1.8.dp.toPx(), StrokeCap.Round)
                drawLine(tint, Offset(w * 0.47f, h * 0.74f), Offset(w * 0.68f, h * 0.52f), 1.8.dp.toPx(), StrokeCap.Round)
            }
            2 -> {
                val house = Path().apply {
                    moveTo(w * 0.15f, h * 0.48f); lineTo(w * 0.5f, h * 0.16f); lineTo(w * 0.85f, h * 0.48f)
                    lineTo(w * 0.75f, h * 0.48f); lineTo(w * 0.75f, h * 0.84f); lineTo(w * 0.25f, h * 0.84f)
                    lineTo(w * 0.25f, h * 0.48f); close()
                }
                drawPath(house, tint, style = stroke)
            }
            3 -> {
                val map = Path().apply {
                    moveTo(w * 0.12f, h * 0.26f); lineTo(w * 0.38f, h * 0.16f); lineTo(w * 0.62f, h * 0.28f)
                    lineTo(w * 0.88f, h * 0.18f); lineTo(w * 0.88f, h * 0.76f); lineTo(w * 0.62f, h * 0.86f)
                    lineTo(w * 0.38f, h * 0.74f); lineTo(w * 0.12f, h * 0.84f); close()
                }
                drawPath(map, tint, style = stroke)
                drawLine(tint, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.38f, h * 0.74f), 1.3.dp.toPx())
                drawLine(tint, Offset(w * 0.62f, h * 0.28f), Offset(w * 0.62f, h * 0.86f), 1.3.dp.toPx())
            }
            4 -> {
                drawRoundRect(tint, Offset(w * 0.28f, h * 0.18f), Size(w * 0.44f, h * 0.42f), CornerRadius(6.dp.toPx()), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.60f), Offset(w * 0.5f, h * 0.80f), 1.8.dp.toPx())
                drawLine(tint, Offset(w * 0.32f, h * 0.82f), Offset(w * 0.68f, h * 0.82f), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
fun ShuffleGlyph(tint: Color = Cream, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 2.dp.toPx()
        drawLine(tint, Offset(w * 0.15f, h * 0.3f), Offset(w * 0.45f, h * 0.3f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.45f, h * 0.3f), Offset(w * 0.65f, h * 0.7f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.65f, h * 0.7f), Offset(w * 0.85f, h * 0.7f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.15f, h * 0.7f), Offset(w * 0.45f, h * 0.7f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.45f, h * 0.7f), Offset(w * 0.65f, h * 0.3f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.65f, h * 0.3f), Offset(w * 0.85f, h * 0.3f), s, StrokeCap.Round)
    }
}

@Composable
fun HintBulbGlyph(tint: Color = GoldLight, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        drawCircle(tint, w * 0.28f, Offset(w * 0.5f, h * 0.38f))
        drawRoundRect(tint, Offset(w * 0.36f, h * 0.58f), Size(w * 0.28f, h * 0.16f), CornerRadius(2.dp.toPx()))
        drawLine(tint, Offset(w * 0.4f, h * 0.82f), Offset(w * 0.6f, h * 0.82f), 2.dp.toPx(), StrokeCap.Round)
    }
}

private data class ParticleSeed(val nx: Float, val ny: Float, val radiusDp: Float, val speed: Float, val phase: Float)

@Composable
fun Landscape(modifier: Modifier, world: Int = 0) {
    val reduced = LocalReducedMotion.current
    val light = LocalLightTheme.current
    val skies = remember(light) {
        if (light) listOf(
            listOf(Color(0xFF4CA57D), Color(0xFF287D6A), Color(0xFF174F4D)),
            listOf(Color(0xFF39AEE0), Color(0xFF2BB5BD), Color(0xFF196E80)),
            listOf(Color(0xFF5FA6D8), Color(0xFF3E83AE), Color(0xFF1E5372)),
            listOf(Color(0xFFC58459), Color(0xFF9C5B48), Color(0xFF5D3439)),
            listOf(Color(0xFFB56E90), Color(0xFF81497E), Color(0xFF44315F)),
            listOf(Color(0xFF38307E), Color(0xFF48338B), Color(0xFF1E1F4E))
        ) else listOf(
            listOf(Color(0xFF285C46), Color(0xFF184A4B), Color(0xFF0A272D), Ink),
            listOf(Color(0xFF1C7BA8), Color(0xFF1A919C), Color(0xFF135061), Color(0xFF0C2B33)),
            listOf(Color(0xFF3E84B8), Color(0xFF2B688E), Color(0xFF17455E), Color(0xFF0B2536)),
            listOf(Color(0xFF8C5A3C), Color(0xFF6B3E33), Color(0xFF3E222B), Ink),
            listOf(Color(0xFF8A4C6B), Color(0xFF563259), Color(0xFF2D2246), Color(0xFF14182E)),
            listOf(Color(0xFF1A164A), Color(0xFF2E1E63), Color(0xFF141538), Color(0xFF07091C))
        )
    }
    val colors = skies[world.coerceIn(skies.indices)]
    val skyBrush = remember(colors) { Brush.verticalGradient(colors) }

    val particles = remember(world) {
        val random = Random(701 + world * 31)
        List(if (world == 5) 48 else 24) {
            ParticleSeed(
                nx = random.nextFloat(),
                ny = random.nextFloat(),
                radiusDp = 1.2f + random.nextFloat() * 2.2f,
                speed = 0.5f + random.nextFloat() * 0.8f,
                phase = random.nextFloat() * (2f * PI.toFloat())
            )
        }
    }

    val mountainOffsets = remember(world) {
        val random = Random(584 + world * 17)
        List(3) { layer ->
            val peakJitter = if (world == 2 && layer == 0) 0.21f else 0.14f
            List(9) { 0.35f + layer * 0.13f + random.nextFloat() * peakJitter }
        }
    }

    val driftProgress = if (reduced) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "ambientParticles")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "particlePhase"
        )
        value
    }

    val pathScratch = remember { Path() }

    Canvas(modifier.background(skyBrush)) {
        val w = size.width
        val h = size.height

        val glowCenter = when (world) {
            5 -> Offset(w * 0.5f, h * 0.24f)
            4 -> Offset(w * 0.78f, h * 0.18f)
            else -> Offset(w * 0.68f, h * 0.15f)
        }
        val glowColor = when (world) {
            4 -> Color(0xFFFFB2D0)
            5 -> Color(0xFF896BFF)
            1 -> Color(0xFFFFE599)
            else -> Gold
        }
        drawCircle(glowColor.copy(alpha = 0.18f), w * 0.45f, glowCenter)
        drawCircle(glowColor.copy(alpha = 0.12f), w * 0.25f, glowCenter)

        if (world == 5) {
            val p1 = Offset(w * 0.16f, h * 0.22f)
            drawCircle(Color(0xFF5D48B8), w * 0.11f, p1)
            drawOval(
                Color(0xFFD5B8FF).copy(alpha = 0.42f),
                Offset(p1.x - w * 0.18f, p1.y - w * 0.035f),
                Size(w * 0.36f, w * 0.07f),
                style = Stroke(2.5.dp.toPx())
            )
            drawCircle(Color(0xFF56CCF2).copy(alpha = 0.22f), w * 0.65f, Offset(w * 0.5f, h * 1.05f))
        }

        mountainOffsets.forEachIndexed { layer, points ->
            pathScratch.reset()
            pathScratch.moveTo(0f, h)
            pathScratch.lineTo(0f, h * (0.36f + layer * 0.13f))
            points.forEachIndexed { idx, ny ->
                pathScratch.lineTo(w * idx / 8f, h * ny)
            }
            pathScratch.lineTo(w, h)
            pathScratch.close()
            val layerColor = when (world) {
                2 -> listOf(Color(0xFF476C8A), Color(0xFF20485C), Color(0xFF102A38))[layer]
                4 -> listOf(Color(0xFF4F2B4B), Color(0xFF311E3D), Color(0xFF1C142B))[layer]
                5 -> listOf(Color(0xFF221A4A), Color(0xFF151238), Color(0xFF0A0920))[layer]
                else -> Color(0xFF0B272D).copy(alpha = 0.25f + layer * 0.16f)
            }
            drawPath(pathScratch, layerColor)
        }

        if (world in listOf(0, 1, 2, 4)) {
            val waterColor = when (world) {
                1 -> Color(0xFF38D4D8).copy(alpha = 0.28f)
                4 -> Color(0xFF7FA8D6).copy(alpha = 0.18f)
                else -> Color(0xFF5CE1D3).copy(alpha = 0.17f)
            }
            pathScratch.reset()
            pathScratch.moveTo(w * 0.45f, h * 0.50f)
            pathScratch.cubicTo(w * 0.52f, h * 0.66f, w * 0.94f, h * 0.70f, w * 0.80f, h)
            pathScratch.lineTo(w * 0.14f, h)
            pathScratch.cubicTo(w * 0.68f, h * 0.74f, w * 0.36f, h * 0.64f, w * 0.45f, h * 0.50f)
            pathScratch.close()
            drawPath(pathScratch, waterColor)
            if (world in listOf(0, 1)) {
                drawRect(Color.White.copy(alpha = 0.22f), Offset(w * 0.78f, h * 0.38f), Size(w * 0.06f, h * 0.22f))
            }
        }

        if (world == 1) {
            drawOval(Color(0xFFE7C582).copy(alpha = 0.22f), Offset(-w * 0.1f, h * 0.82f), Size(w * 1.2f, h * 0.32f))
        }

        val particleTint = when (world) {
            4 -> Color(0xFFFFB7D5)
            5 -> Color.White
            else -> GoldLight
        }
        particles.forEach { p ->
            val yShift = (p.ny - driftProgress * p.speed * 0.25f + 1f) % 1f
            val xWobble = p.nx + sin(driftProgress * 2f * PI.toFloat() + p.phase) * 0.02f
            val alpha = 0.22f + 0.35f * (0.5f + 0.5f * sin(driftProgress * 2f * PI.toFloat() + p.phase))
            drawCircle(
                particleTint.copy(alpha = alpha),
                p.radiusDp.dp.toPx(),
                Offset(xWobble.coerceIn(0f, 1f) * w, yShift * h)
            )
        }
    }
}
