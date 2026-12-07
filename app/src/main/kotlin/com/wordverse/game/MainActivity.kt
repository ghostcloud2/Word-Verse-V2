package com.wordverse.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.wordverse.engine.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val model: GameViewModel by viewModels()
    private lateinit var adOffer: AdOffer
    private lateinit var cloud: CloudStore

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        adOffer = AdOffer(this, model::adEarned)
        cloud = CloudStore(this)
        setContent {
            val ui by model.ui.collectAsStateWithLifecycle()
            val ads by adOffer.state.collectAsStateWithLifecycle()
            if (ui.screen == Screen.ADS) {
                DisposableEffect(adOffer) { onDispose { adOffer.leaveOffer() } }
            }
            val store by cloud.state.collectAsStateWithLifecycle()
            val view = LocalView.current
            val feedback = remember { GameFeedback(applicationContext) }
            DisposableEffect(Unit) { onDispose { feedback.close() } }
            LaunchedEffect(ui.settings.music) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    feedback.music(ui.settings.music)
                    try { kotlinx.coroutines.awaitCancellation() } finally { feedback.music(false) }
                }
            }
            val settings by rememberUpdatedState(ui.settings)
            LaunchedEffect(Unit) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    model.feedback.collect { feedback.play(it, settings, view) }
                }
            }
            WordVerseTheme(ui.settings) {
                WordVerse(ui, model, ads, adOffer::watch, adOffer::privacyOptions, store, cloud)
            }
        }
    }

    override fun onDestroy() {
        adOffer.close()
        cloud.close()
        super.onDestroy()
    }
}

@Composable
private fun WordVerseTheme(settings: PlayerSettings = PlayerSettings(), content: @Composable () -> Unit) {
    val scheme = if (settings.lightMode) {
        lightColorScheme(
            primary = GoldDark, onPrimary = Cream, background = Parchment, onBackground = Ink,
            surface = Cream, onSurface = Ink, secondary = Teal, onSecondary = Cream, error = Color(0xFFB3261E)
        )
    } else {
        darkColorScheme(
            primary = Gold, onPrimary = Ink, background = Ink, onBackground = Cream,
            surface = Teal, onSurface = Cream, secondary = Mist, onSecondary = Ink, error = Color(0xFFFFABAB)
        )
    }
    CompositionLocalProvider(
        LocalReducedMotion provides settings.reducedMotion,
        LocalLightTheme provides settings.lightMode
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = WordVerseTypography,
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WordVerse(
    ui: GameUi, model: GameViewModel, ads: AdState, watch: () -> Unit, privacy: () -> Unit, storefront: Storefront, cloud: CloudStore
) {
    val reduced = LocalReducedMotion.current
    var showCoachSheet by rememberSaveable { mutableStateOf(false) }

    val world = when {
        ui.screen == Screen.WELCOME -> 2
        ui.screen in listOf(Screen.GAME, Screen.HINT, Screen.RESULT) -> when (ui.game?.puzzle?.mode) {
            Mode.SEARCH -> 1
            Mode.GUESS -> 2
            Mode.CROSSWORD -> 4
            Mode.CONNECTIONS -> 5
            else -> 0
        }
        else -> 0
    }
    val back = {
        when (ui.screen) {
            Screen.HINT -> model.navigate(Screen.GAME)
            Screen.PLUS, Screen.ADS -> model.navigate(Screen.SHOP)
            Screen.ACHIEVEMENTS -> model.navigate(Screen.HOME)
            Screen.HELP -> model.navigate(Screen.SETTINGS)
            Screen.GAME, Screen.RESULT -> model.navigate(when (ui.game?.record?.kind) {
                RunKind.ADVENTURE.name -> Screen.ADVENTURE
                RunKind.DAILY.name -> Screen.DAILY
                RunKind.MARATHON.name -> Screen.MARATHON
                else -> Screen.HOME
            })
            else -> model.navigate(Screen.HOME)
        }
    }
    val showBottomBar = ui.screen in listOf(
        Screen.HOME, Screen.DAILY, Screen.ADVENTURE, Screen.PROFILE, Screen.SHOP,
        Screen.SETTINGS, Screen.ACHIEVEMENTS, Screen.LEADERBOARD, Screen.MARATHON
    )

    BackHandler(ui.ready && ui.screen != Screen.HOME && ui.screen != Screen.WELCOME, onBack = back)

    Box(Modifier.fillMaxSize().background(Ink)) {
        Landscape(Modifier.matchParentSize(), world)
        Column(
            Modifier.fillMaxHeight().widthIn(max = 760.dp).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .imePadding()
                .padding(horizontal = 14.dp)
                .align(Alignment.TopCenter)
        ) {
            if (!ui.ready) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Heading("WordVerse", ui.message)
                    if (ui.loadFailed) ActionButton("Try again", model::initialize)
                    else CircularProgressIndicator(modifier = Modifier.size(28.dp), color = GoldLight)
                }
                return@Column
            }

            if (ui.screen != Screen.WELCOME && ui.screen != Screen.HOME) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircleIconButton(onClick = back, description = "Back", size = 42.dp, modifier = Modifier.testTag("back_button")) {
                        Text("←", color = GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    }
                    Text(
                        "WordVerse",
                        modifier = Modifier.weight(1f),
                        color = GoldLight,
                        textAlign = TextAlign.Center,
                        fontFamily = PlayfairFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp
                    )
                    CoinPill(ui.snapshot.balance, onClick = { model.navigate(Screen.SHOP) })
                }
            }

            ui.message?.let { message ->
                Text(
                    message,
                    color = Cream,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .background(Navy.copy(alpha = 0.92f), CardShape)
                        .border(1.dp, Gold.copy(alpha = 0.7f), CardShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            AnimatedContent(
                targetState = ui.screen,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(180)) + scaleIn(initialScale = 0.97f, animationSpec = tween(180))) togetherWith fadeOut(tween(120))
                },
                label = "screenTransition"
            ) { screen ->
                when (screen) {
                    Screen.ADVENTURE -> Column(Modifier.fillMaxSize()) { AdventureMapScreen(ui, model::adventure) }
                    Screen.GAME -> Box(
                        Modifier.fillMaxSize()
                            .navigationBarsPadding()
                            .padding(vertical = 4.dp)
                    ) {
                        ui.game?.let { game ->
                            PlayBoard(
                                game = game,
                                settings = ui.settings,
                                subtitleText = subtitle(game.record),
                                shakeNonce = ui.shakeNonce,
                                onAction = model::action,
                                onCue = model::signal,
                                onLength = { model.practice(Mode.GUESS, it) },
                                onCoach = { showCoachSheet = true },
                                onModeSwitch = if (game.record.kind == RunKind.PRACTICE.name) {
                                    { targetMode -> model.practice(targetMode) }
                                } else null
                            )
                        }
                    }
                    else -> Column(
                        Modifier.fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .then(if (!showBottomBar) Modifier.navigationBarsPadding() else Modifier)
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (screen) {
                            Screen.WELCOME -> WelcomeScreen(model::welcome)
                            Screen.HOME -> HomeDashboard(ui, model)
                            Screen.HINT -> Hints(ui, model)
                            Screen.RESULT -> ResultScreen(ui, model)
                            Screen.DAILY, Screen.MARATHON -> Challenge(ui, model)
                            Screen.ACHIEVEMENTS -> Achievements(ui)
                            Screen.PROFILE -> Profile(ui, model)
                            Screen.SETTINGS -> Settings(ui, model, ads, privacy)
                            Screen.SHOP -> Shop(model, storefront, cloud)
                            Screen.PLUS -> Plus()
                            Screen.ADS -> Ads(ads, watch)
                            Screen.LEADERBOARD -> Leaderboard(ui)
                            Screen.HELP -> Help()
                            Screen.ADVENTURE, Screen.GAME -> Unit
                        }
                    }
                }
            }

            if (showBottomBar) {
                BottomNavBar(ui.screen, model::navigate)
            }
        }
    }

    if (showCoachSheet && ui.game != null) {
        val game = ui.game!!
        val tip = remember(game) { OfflineCoach.analyzeBoard(game) }
        val hintEligible = remember(game) { Engine.reduce(game.puzzle, game.state, Action.Hint).event == Event.HINT }
        ModalBottomSheet(
            onDismissRequest = { showCoachSheet = false },
            containerColor = DeepTeal,
            contentColor = Cream
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WordVerseHeaderBanner("Offline Coach", game.puzzle.mode.label, Violet)
                Panel(tip.headline, tip.detail, "✦", Navy)
                if (hintEligible) {
                    ActionButton(
                        title = "Reveal Hint (${Economy.hint} coins)",
                        onClick = { showCoachSheet = false; model.action(Action.Hint) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ActionButton("Back to puzzle", { showCoachSheet = false }, Modifier.fillMaxWidth(), primary = false)
            }
        }
    }
}

@Composable
private fun Challenge(ui: GameUi, model: GameViewModel) {
    val daily = ui.screen == Screen.DAILY
    val run = if (daily) "daily/${today()}" else "marathon/${today()}"
    val slot = nextSlot(ui.snapshot.results, run)
    WordVerseHeaderBanner(ui.screen.title, if (daily) "${today()} UTC · Offline practice" else "Five puzzles. One adventure.", Berry)
    if (daily) Panel("${streak(ui.snapshot.results)} day streak", "Complete all five today to continue your streak.", "★", Berry)

    // Connected 5-stage progress ribbon
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Mode.entries.forEachIndexed { idx, _ ->
            val stateColor = when {
                idx < slot -> EmeraldBright
                idx == slot -> Gold
                else -> Color(0xFF2B3A4E)
            }
            Box(
                Modifier.weight(1f).height(34.dp)
                    .background(stateColor, PillShape)
                    .border(1.5.dp, if (idx <= slot) Cream else SlateTile, PillShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (idx < slot) "✓" else "${idx + 1}",
                    color = if (idx == slot) Ink else Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }
        }
    }

    Mode.entries.forEachIndexed { index, mode ->
        Panel(
            mode.label,
            when {
                index < slot -> "Completed"
                index == slot -> "Ready"
                else -> "Upcoming"
            },
            (index + 1).toString(),
            if (index % 2 == 0) Teal else Navy
        )
    }
    ActionButton(
        if (slot == 5) "All five complete" else if (slot == 0) "Start challenge" else "Continue challenge",
        if (daily) model::daily else model::marathon,
        Modifier.fillMaxWidth(),
        slot < 5 && !ui.busy
    )
    ActionButton("Leaderboard", { model.navigate(Screen.LEADERBOARD) }, Modifier.fillMaxWidth(), primary = false)
}

@Composable
private fun ResultScreen(ui: GameUi, model: GameViewModel) {
    val game = ui.game ?: return
    val won = game.state.status == Status.WON
    val result = Engine.result(game.puzzle, game.state)
    val reduced = LocalReducedMotion.current
    val streakDays = streak(ui.snapshot.results)

    WordVerseHeaderBanner(if (won) "Level Complete!" else "Puzzle ended", game.puzzle.mode.label, if (won) Grass else Berry)
    if (won) {
        // Sequential animated star reveal
        Row(
            Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { idx ->
                val earned = idx < result.stars
                val starScale = remember(game.record.id, idx) { Animatable(if (reduced) 1f else 0.2f) }
                LaunchedEffect(game.record.id, idx) {
                    if (!reduced) {
                        delay(idx * 180L)
                        starScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                    } else {
                        starScale.snapTo(1f)
                    }
                }
                Box(
                    Modifier.size(56.dp)
                        .graphicsLayer { scaleX = starScale.value; scaleY = starScale.value }
                        .shadow(if (earned) 10.dp else 2.dp, CircleShape)
                        .background(
                            Brush.verticalGradient(
                                if (earned) listOf(GoldLight, Gold, GoldDark) else listOf(Color(0xFF313B4D), Color(0xFF1D2430))
                            ),
                            CircleShape
                        )
                        .border(2.dp, if (earned) Cream else SlateTile, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("★", color = if (earned) Color(0xFF5A3700) else Mist.copy(alpha = 0.3f), fontSize = 28.sp)
                }
            }
        }

        ui.celebration?.let { cel ->
            val title = buildString {
                cel.leveledUpTo?.let { append("Level $it Reached! ") }
                cel.unlockedChapter?.let { append("Chapter $it Unlocked!") }
            }.trim()
            if (title.isNotEmpty()) {
                Panel(title, "Milestone celebration", "✦", Violet)
            }
        }

        val animatedCoins by animateIntAsState(game.coins, if (reduced) snap() else tween(500), label = "rewardCoins")
        val animatedXp by animateIntAsState(result.xp, if (reduced) snap() else tween(500), label = "rewardXp")
        Panel("${result.words} words solved", OfflineCoach.encouragementForWin(result, streakDays), "✓", Grass)
        Panel(
            if (game.coins > 0) "+$animatedCoins coins" else "0 coins earned",
            if (game.coins > 0) "Saved to your wallet" else "First clears award coins in eligible modes",
            "◉",
            Navy
        )
        Panel("+$animatedXp XP", "Total XP: ${ui.snapshot.results.sumOf { it.xp }}", "✦")
    } else {
        when (val puzzle = game.puzzle) {
            is Puzzle.Guess -> Panel("The word was ${puzzle.answer}")
            is Puzzle.Connections -> puzzle.groups.forEach { Panel(it.name, it.terms.sorted().joinToString(" · ")) }
            else -> Unit
        }
    }
    ActionButton(if (won) "Continue" else "Try again", if (won) model::next else model::retry, Modifier.fillMaxWidth(), !ui.busy)
    ActionButton("Home", { model.navigate(Screen.HOME) }, Modifier.fillMaxWidth(), primary = false)
}

@Composable
private fun Hints(ui: GameUi, model: GameViewModel) {
    val game = ui.game ?: return
    val tip = remember(game) { OfflineCoach.analyzeBoard(game) }
    val effect = when (game.puzzle.mode) {
        Mode.CONNECT, Mode.CROSSWORD -> "Reveal one letter"
        Mode.GUESS -> "Reveal a letter and its position"
        Mode.SEARCH -> "Show where a hidden word starts"
        Mode.CONNECTIONS -> "Reveal two related words"
    }
    val eligible = Engine.reduce(game.puzzle, game.state, Action.Hint).event == Event.HINT
    WordVerseHeaderBanner("Need a Hint?", "Choose a little help", Violet)
    Panel("Offline Coach · ${tip.headline}", tip.detail, "✦", Navy)
    Panel(
        effect,
        if (eligible) "${Economy.hint} coins" else "No further hint is available",
        "?",
        onClick = if (eligible && !ui.busy) ({ model.action(Action.Hint) }) else null
    )
    ActionButton("Back to puzzle", { model.navigate(Screen.GAME) }, Modifier.fillMaxWidth(), primary = false)
}

@Composable
private fun Achievements(ui: GameUi) {
    WordVerseHeaderBanner("Achievements", "Celebrate your milestones", Violet)
    val results = ui.snapshot.results
    val milestones = listOf(
        Triple("First steps", results.size, 1),
        Triple("Word wizard", results.sumOf { it.words }, 100),
        Triple("Dedicated explorer", streak(results), 7),
        Triple(
            "Marathon master",
            results.filter { it.kind == RunKind.MARATHON.name }.groupingBy { it.runId }
                .eachCount().values.maxOrNull() ?: 0,
            5
        ),
        Triple("Unaided solve", results.count { it.hints == 0 }, 1)
    ) + Mode.entries.map { Triple("First ${it.label} win", results.count { result -> result.mode == it.name }, 1) }
    milestones.forEachIndexed { index, (title, count, target) ->
        Panel(
            title,
            if (count >= target) "Earned" else "$count / $target",
            if (count >= target) "★" else "○",
            if (index % 2 == 0) Teal else Navy
        )
    }
}

@Composable
private fun Profile(ui: GameUi, model: GameViewModel) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf(ui.settings.name) }
    val results = ui.snapshot.results
    val xp = results.sumOf { it.xp.toLong() }
    val coach = remember(results) { OfflineCoach.recommendPractice(results, streak(results)) }
    WordVerseHeaderBanner("Player Profile", "${ui.settings.name} · Level ${1 + xp / 100}", Violet)
    Panel("Puzzles solved", results.size.toString(), "✓")
    Panel("Words discovered", results.sumOf { it.words }.toString(), "W", Navy)
    Panel("Current streak", "${streak(results)} days", "★")
    Panel("Total XP", xp.toString(), "✦", Navy)
    Panel("Recommended mode", "${coach.title} · ${coach.reason}", "▶", Grass,
        onClick = { model.practice(coach.mode, if (coach.mode == Mode.GUESS) coach.suggestedGuessLength else 5) })
    ActionButton("Edit profile", { name = ui.settings.name; editing = true }, Modifier.fillMaxWidth())
    ActionButton("Achievements", { model.navigate(Screen.ACHIEVEMENTS) }, Modifier.fillMaxWidth(), primary = false)
    ActionButton("Settings", { model.navigate(Screen.SETTINGS) }, Modifier.fillMaxWidth(), primary = false)
    if (editing) AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Edit profile") },
        text = { OutlinedTextField(name, { name = it.take(24) }, singleLine = true, label = { Text("Display name") }) },
        confirmButton = { TextButton(onClick = { model.rename(name); editing = false }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
    )
}

@Composable
private fun Settings(ui: GameUi, model: GameViewModel, ads: AdState, privacy: () -> Unit) {
    WordVerseHeaderBanner("Settings", "Make WordVerse yours", Teal)
    val values = listOf(
        ui.settings.music,
        ui.settings.sound,
        ui.settings.haptics,
        ui.settings.reducedMotion,
        ui.settings.lightMode
    )
    Preference.entries.forEachIndexed { index, preference ->
        val active = values[index]
        Panel(
            preference.title,
            if (active) "On" else "Off",
            if (active) "✓" else "○",
            onClick = { model.toggle(preference, !active) }
        )
    }
    Panel("Language", "English", "EN")
    Panel("Privacy & support", "Offline saves and how to play", "?", onClick = { model.navigate(Screen.HELP) })
    if (ads.showPrivacy) ActionButton("Ad privacy options", privacy, Modifier.fillMaxWidth())
    ActionButton("Replay introduction", { model.navigate(Screen.WELCOME) }, Modifier.fillMaxWidth(), primary = false)
}

@Composable
private fun Shop(model: GameViewModel, shop: Storefront, cloud: CloudStore) {
    WordVerseHeaderBanner("Coin Shop", "Use coins for puzzle hints", Violet)
    if (shop.enabled) {
        Text(shop.message, color = Mist, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (shop.signedIn) {
            shop.offers.forEach { offer ->
                ActionButton("${offer.title} · ${offer.price}", { cloud.buy(offer.id) }, Modifier.fillMaxWidth(), !shop.busy)
            }
            ActionButton("Restore purchases", cloud::restore, Modifier.fillMaxWidth(), !shop.busy, false)
        } else {
            ActionButton("Sign in with Google", cloud::signIn, Modifier.fillMaxWidth(), !shop.busy)
        }
    } else Panel("Offline Wallet Mode", "Earn coins by completing puzzles and discovering bonus words.")
    if (BuildConfig.DEBUG) Panel(
        "Optional test video",
        "Test mode · 50 local coins",
        "▶",
        onClick = { model.navigate(Screen.ADS) }
    )
    Panel("WordVerse Plus", "Subscription unavailable", "✦", onClick = { model.navigate(Screen.PLUS) })
}

@Composable
private fun Plus() {
    WordVerseHeaderBanner("WordVerse Plus", null, Violet)
    Panel("Subscription unavailable", "Play purchase verification is required before subscriptions can be offered.")
}

@Composable
private fun Ads(ads: AdState, watch: () -> Unit) {
    WordVerseHeaderBanner("Bonus Rewards", "Optional test video", Violet)
    Panel(
        "50 local coins",
        "Google test ads only. Coins are credited when Google reports that you earned the reward.",
        "▶"
    )
    Text(ads.message, color = Mist, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    ActionButton("Watch test video", watch, Modifier.fillMaxWidth(), !ads.busy && BuildConfig.DEBUG)
}

@Composable
private fun Leaderboard(ui: GameUi) {
    WordVerseHeaderBanner("Leaderboard", "Local records", Teal)
    val groups = ui.snapshot.results.filter { it.kind == RunKind.MARATHON.name }.groupBy { it.runId }
    val best = groups.values.filter { it.size == 5 }.maxOfOrNull { result -> result.sumOf { it.xp } }
    Panel("Your best marathon", best?.let { "$it XP" } ?: "Complete all five stages to set a record.")
    Panel("Offline records", "All scores are computed and saved locally on this device.")
}

@Composable
private fun Help() {
    WordVerseHeaderBanner("Privacy & support", null, Teal)
    Panel("Local guest profile", "This build saves your puzzles, preferences and coins on this device. Clearing app storage removes them.")
    Panel("Play offline", "All five modes, adventure, daily challenge, marathon and coaching run 100% offline.")
    Panel("Help with puzzles", "Tap Tip during any puzzle for local strategy, or use Hint to reveal a clue.")
}

private fun subtitle(record: SavedGame): String = when (record.kind) {
    RunKind.ADVENTURE.name -> "Level ${record.slot} · ${Catalog.worlds[(record.slot - 1) / 5]}"
    RunKind.DAILY.name -> "Daily challenge · ${record.slot + 1}/5"
    RunKind.MARATHON.name -> "Marathon · ${record.slot + 1}/5"
    else -> "Practice"
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun WelcomePreview() = WordVerseTheme {
    Column(Modifier.background(Ink).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        WelcomeScreen {}
    }
}
