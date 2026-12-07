package com.wordverse.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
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
            WordVerseTheme {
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
private fun WordVerseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold, onPrimary = Ink, background = Ink, onBackground = Cream,
            surface = Teal, onSurface = Cream, secondary = Mist, onSecondary = Ink, error = Color(0xFFFFABAB)
        ),
        typography = WordVerseTypography,
        content = content
    )
}

@Composable
private fun WordVerse(
    ui: GameUi, model: GameViewModel, ads: AdState, watch: () -> Unit, privacy: () -> Unit, storefront: Storefront, cloud: CloudStore
) {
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
            Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth()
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
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircleIconButton(onClick = back, description = "Back", size = 44.dp) {
                        Text("←", color = GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    }
                    Text(
                        "WordVerse",
                        modifier = Modifier.weight(1f),
                        color = GoldLight,
                        textAlign = TextAlign.Center,
                        fontFamily = PlayfairFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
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
                    modifier = Modifier.fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .background(Navy.copy(alpha = 0.92f), CardShape)
                        .border(1.dp, Gold.copy(alpha = 0.7f), CardShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            key(ui.screen) {
                when (ui.screen) {
                    Screen.ADVENTURE -> Column(Modifier.weight(1f)) { AdventureMapScreen(ui, model::adventure) }
                    else -> Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState())
                            .then(if (!showBottomBar) Modifier.navigationBarsPadding() else Modifier)
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (ui.screen) {
                            Screen.WELCOME -> WelcomeScreen(model::welcome)
                            Screen.HOME -> HomeDashboard(ui, model)
                            Screen.GAME -> ui.game?.let { game ->
                                PlayBoard(
                                    game = game,
                                    settings = ui.settings,
                                    subtitleText = subtitle(game.record),
                                    onAction = model::action,
                                    onLength = { model.practice(Mode.GUESS, it) },
                                    onModeSwitch = if (game.record.kind == RunKind.PRACTICE.name) {
                                        { targetMode -> model.practice(targetMode) }
                                    } else null
                                )
                            }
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
                            Screen.ADVENTURE -> Unit
                        }
                    }
                }
            }

            if (showBottomBar) {
                BottomNavBar(ui.screen, model::navigate)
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
    WordVerseHeaderBanner(if (won) "Level Complete!" else "Puzzle ended", game.puzzle.mode.label, if (won) Grass else Berry)
    if (won) {
        Panel("★".repeat(result.stars), "${result.words} words solved", "✓", Grass)
        Panel(
            if (game.coins > 0) "+${game.coins} coins" else "0 coins earned",
            if (game.coins > 0) "Saved to your wallet" else "First clears award coins in eligible modes",
            "◉",
            Navy
        )
        Panel("${result.xp} XP", "Puzzle score", "✦")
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
    val effect = when (game.puzzle.mode) {
        Mode.CONNECT, Mode.CROSSWORD -> "Reveal one letter"
        Mode.GUESS -> "Reveal a letter and its position"
        Mode.SEARCH -> "Show where a hidden word starts"
        Mode.CONNECTIONS -> "Reveal two related words"
    }
    val eligible = Engine.reduce(game.puzzle, game.state, Action.Hint).event == Event.HINT
    WordVerseHeaderBanner("Need a Hint?", "Choose a little help", Violet)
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
    WordVerseHeaderBanner("Player Profile", "${ui.settings.name} · Level ${1 + xp / 100}", Violet)
    Panel("Puzzles solved", results.size.toString(), "✓")
    Panel("Words discovered", results.sumOf { it.words }.toString(), "W", Navy)
    Panel("Current streak", "${streak(results)} days", "★")
    Panel("Total XP", xp.toString(), "✦", Navy)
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
    val values = listOf(ui.settings.music, ui.settings.sound, ui.settings.haptics, ui.settings.reducedMotion)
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
    Panel("Privacy & support", "Local data and how to play", "?", onClick = { model.navigate(Screen.HELP) })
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
    } else Panel("Purchases unavailable", shop.message)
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
    Panel("Online rankings unavailable", "Ranked scores require server verification.")
}

@Composable
private fun Help() {
    WordVerseHeaderBanner("Privacy & support", null, Teal)
    Panel("Local guest profile", "This build saves your puzzles, preferences and coins on this device. Clearing app storage removes them.")
    Panel("Play offline", "The five starter modes, adventure, local daily challenge and marathon work without a cloud account.")
    Panel("Help with puzzles", "Use the hint menu during a puzzle. For swipe puzzles, you can also tap the tiles.")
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
