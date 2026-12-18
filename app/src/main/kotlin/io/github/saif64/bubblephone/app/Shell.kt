package io.github.saif64.bubblephone.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.calls.CallsScreen
import io.github.saif64.bubblephone.card.MyCardRoute
import io.github.saif64.bubblephone.card.ScanRoute
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.LocalBackSwipe
import io.github.saif64.bubblephone.design.LocalHeroPick
import io.github.saif64.bubblephone.design.LocalHeroVisibility
import io.github.saif64.bubblephone.design.LocalSharedScope
import io.github.saif64.bubblephone.design.rememberPhoto
import io.github.saif64.bubblephone.edit.EditAsk
import io.github.saif64.bubblephone.home.HomeScreen
import io.github.saif64.bubblephone.home.waiting
import io.github.saif64.bubblephone.keypad.KeypadRoute
import io.github.saif64.bubblephone.look.LookScreen
import io.github.saif64.bubblephone.minutes.MinutesScreen
import io.github.saif64.bubblephone.minutes.packUse
import io.github.saif64.bubblephone.notify.textIntent
import io.github.saif64.bubblephone.people.PeopleScreen
import io.github.saif64.bubblephone.people.PersonScreen
import io.github.saif64.bubblephone.search.SearchScreen
import io.github.saif64.bubblephone.settings.SettingsScreen
import io.github.saif64.bubblephone.settings.StrangersScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

private const val KEYPAD = "keypad"
private const val SEARCH = "search"
private const val PERSON = "person:"
private const val LOOK = "look:"
private const val SETTINGS = "settings"
private const val STRANGERS = "strangers"
private const val MINUTES = "minutes"
private const val MY_CARD = "my-card"
private const val SCAN_CARD = "scan-card"
private const val TABS = "tabs"
private const val SHELL_PREFS = "shell"
private const val SWIPED = "swiped"
private const val POLICY = "https://saif64.github.io/bubblephone/privacy.html"

/** The app once it holds the phone role: three tabs, and screens on top of them. */
@Composable
fun Shell(
    graph: AppGraph,
    dialed: String?,
    onDialedShown: () -> Unit,
) {
    val context = LocalContext.current
    val model = viewModel { PhoneViewModel(graph) }
    val state by model.state.collectAsStateWithLifecycle()
    // The first is always a tab.
    val stack = rememberSaveable(saver = StackSaver) { mutableStateListOf(Tab.Home.name) }
    val saved = rememberSaveableStateHolder()
    val open = { screen: String -> if (stack.last() != screen) stack += screen }
    val back = {
        saved.removeState(stack.removeAt(stack.lastIndex))
    }
    LaunchedEffect(dialed) { if (dialed != null) open(KEYPAD) }

    // Screens move on a seekable transition: a tap plays it, and the back gesture scrubs it with your thumb,
    // so you see the screen underneath before you let go (predictive back).
    val shown = topOf(stack)
    val seek = remember { SeekableTransitionState(shown) }
    LaunchedEffect(shown) { seek.animateTo(shown) }
    val motion = rememberCoroutineScope()
    var fromRight by remember { mutableStateOf(false) }
    var swiping by remember { mutableStateOf(false) }
    PredictiveBackHandler(enabled = stack.size > 1) { events ->
        val under = topOf(stack.dropLast(1))
        try {
            events.collect { event ->
                swiping = true
                fromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                seek.seekTo(event.progress, under)
            }
            back()
        } catch (cancelled: CancellationException) {
            // Let go without going back: the screen springs home.
            motion.launch { seek.animateTo(shown) }
            throw cancelled
        } finally {
            swiping = false
        }
    }
    // The row pressed last, whose picture flies into the person's page and back (design/Hero.kt).
    val heroPick = remember { mutableStateOf<String?>(null) }

    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val top = maxOf(44.dp, bars.calculateTopPadding() + 8.dp)
    val bottom = maxOf(18.dp, bars.calculateBottomPadding() + 6.dp)
    val onCall = { number: String -> model.call(number) }
    val onText = { number: String -> context.openIfAny(textIntent(number)) }
    val onPerson = { key: String -> open(PERSON + key) }
    var menu by remember { mutableStateOf<MenuFor?>(null) }

    SharedTransitionLayout(Modifier.fillMaxSize().background(BubbleColors.Background)) {
        rememberTransition(seek, label = "screens").AnimatedContent(
            Modifier.fillMaxSize(),
            transitionSpec = { screenMotion(fromRight) },
            contentKey = { it.route },
        ) { at ->
            val here = at.route
            // A screen on its way out rounds its corners, as a card being put away.
            val corner by transition.animateDp(label = "corner") { if (it == EnterExitState.PostExit) LEAVING_CORNER else 0.dp }
            CompositionLocalProvider(
                LocalSharedScope provides this@SharedTransitionLayout,
                LocalHeroVisibility provides this,
                LocalBackSwipe provides { swiping },
                LocalHeroPick provides heroPick,
            ) {
                // The tabs keep one saved state, whichever is showing, so a swipe never rebuilds the pager.
                saved.SaveableStateProvider(here) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(corner)).background(BubbleColors.Background)) {
                        when {
                            here == KEYPAD -> {
                                KeypadRoute(graph, dialed, onDialedShown, onClose = back)
                            }

                            here == SEARCH -> {
                                SearchScreen(
                                    state,
                                    top,
                                    onBack = back,
                                    onPerson = onPerson,
                                    onCall = onCall,
                                    onSettings = { open(SETTINGS) },
                                )
                            }

                            here.startsWith(PERSON) -> {
                                val key = here.removePrefix(PERSON)
                                PersonScreen(
                                    state = state,
                                    key = key,
                                    top = top,
                                    bottom = bottom + 16.dp,
                                    onBack = back,
                                    onEdit = { context.openIfAny(editAsk(state, key).intent(context)) },
                                    onCall = onCall,
                                    onText = onText,
                                    onAdd = { model.addNextTime(state.personKey(key), it) },
                                    onTick = model::tick,
                                    onLook = { open(LOOK + key) },
                                    onCallOn = model::call,
                                )
                            }

                            here.startsWith(LOOK) -> {
                                val key = here.removePrefix(LOOK)
                                val contact = state.contact(key)
                                val person = state.personKey(key)
                                val look = state.look(key) ?: Look(person)
                                val pick =
                                    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                                        val data = result.data ?: return@rememberLauncherForActivityResult
                                        val picked = RingtoneManager.EXTRA_RINGTONE_PICKED_URI
                                        val uri = IntentCompat.getParcelableExtra(data, picked, Uri::class.java)
                                        // The phone's default is no choice of its own.
                                        model.save(look.copy(ringtone = uri?.takeIf { !RingtoneManager.isDefault(it) }?.toString()))
                                    }
                                LookScreen(
                                    name = state.savedName(key) ?: key,
                                    look = look,
                                    photo = rememberPhoto(contact?.photoUri ?: contact?.thumbnailUri),
                                    sims = state.sims,
                                    top = top,
                                    bottom = bottom + 16.dp,
                                    onBack = back,
                                    onChange = model::save,
                                    onChangePhoto = { context.openIfAny(editAsk(state, key).intent(context)) },
                                    onPickRingtone = { pick.launch(ringtonePicker(look.ringtone)) },
                                )
                            }

                            here == SETTINGS -> {
                                val settings by graph.settings.settings.collectAsStateWithLifecycle()
                                var dndThrough by remember { mutableStateOf(graph.notifier.overridesDnd()) }
                                // Back from Android's page for the channel, where the switch is.
                                LifecycleResumeEffect(Unit) {
                                    dndThrough = graph.notifier.overridesDnd()
                                    onPauseOrDispose { }
                                }
                                SettingsScreen(
                                    settings = settings,
                                    minutesLeft = minutesLeft(state),
                                    top = top,
                                    bottom = bottom + 16.dp,
                                    onBack = back,
                                    onChange = graph.settings::change,
                                    onStrangers = { open(STRANGERS) },
                                    onMinutes = { open(MINUTES) },
                                    onPrivacy = { context.openIfAny(Intent(Intent.ACTION_VIEW, POLICY.toUri())) },
                                    onForgetKeys = graph.keys::forgetAll,
                                    dndThrough = dndThrough,
                                    onDnd = { context.openIfAny(graph.notifier.incomingSettings()) },
                                    onMyCard = { open(MY_CARD) },
                                    onScanCard = { open(SCAN_CARD) },
                                )
                            }

                            here == MY_CARD -> {
                                MyCardRoute(state.sims, top, bottom + 16.dp, onBack = back, onScan = { open(SCAN_CARD) })
                            }

                            here == SCAN_CARD -> {
                                ScanRoute(top, bottom + 16.dp, onBack = back, onOpen = { onPerson(numberKey(it)) }, onCall = onCall)
                            }

                            here == STRANGERS -> {
                                val settings by graph.settings.settings.collectAsStateWithLifecycle()
                                StrangersScreen(
                                    settings = settings,
                                    week = remember(state.now) { graph.strangers.week(state.now) },
                                    canReadTexts = graph.texts.allowed,
                                    top = top,
                                    bottom = bottom + 16.dp,
                                    onBack = back,
                                    onChange = graph.settings::change,
                                )
                            }

                            here == MINUTES -> {
                                MinutesScreen(
                                    // Every SIM has its own pack, whichever one the tabs show.
                                    state = state.copy(calls = state.everyCall),
                                    top = top,
                                    bottom = bottom + 16.dp,
                                    onBack = back,
                                    onSave = model::save,
                                    onDelete = model::delete,
                                )
                            }

                            else -> {
                                val pager = rememberPagerState(Tab.valueOf(stack.first()).ordinal) { Tab.entries.size }
                                val scope = rememberCoroutineScope()
                                val tab = Tab.entries[pager.settledPage]
                                val prefs = remember(context) { context.getSharedPreferences(SHELL_PREFS, Context.MODE_PRIVATE) }
                                var swiped by remember { mutableStateOf(prefs.getBoolean(SWIPED, false)) }
                                val opened = remember { tab }
                                LaunchedEffect(tab) {
                                    stack[0] = tab.name
                                    if (!swiped && tab != opened) {
                                        swiped = true
                                        withContext(Dispatchers.IO) { prefs.edit { putBoolean(SWIPED, true) } }
                                    }
                                }
                                LaunchedEffect(tab, state.calls) {
                                    if (tab != Tab.People) withContext(Dispatchers.IO) { graph.missed.clear() }
                                }
                                BackHandler(enabled = stack.size == 1 && pager.currentPage != Tab.Home.ordinal) {
                                    scope.launch { pager.animateScrollToPage(Tab.Home.ordinal) }
                                }
                                val waitingOn = remember(state.calls, state.now) { waiting(state.calls, state.now).size }
                                val bar =
                                    @Composable { TopBar(state.sims, state.sim, onSearch = { open(SEARCH) }, onNextSim = model::nextSim) }
                                TabsFrame(
                                    position = pager.currentPage + pager.currentPageOffsetFraction,
                                    waiting = waitingOn,
                                    top = top,
                                    bottom = bottom,
                                    hint = !swiped,
                                    onTab = { scope.launch { pager.animateScrollToPage(it.ordinal) } },
                                    onKeypad = { open(KEYPAD) },
                                ) { padding ->
                                    HorizontalPager(pager, Modifier.fillMaxSize(), key = { Tab.entries[it].name }) { page ->
                                        when (Tab.entries[page]) {
                                            Tab.Home -> {
                                                Column(
                                                    Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(padding)
                                                        .padding(horizontal = 16.dp),
                                                ) {
                                                    bar()
                                                    val settings by graph.settings.settings.collectAsStateWithLifecycle()
                                                    HomeScreen(
                                                        state,
                                                        onCall,
                                                        onText,
                                                        onPerson,
                                                        widgets = settings.widgets,
                                                        onMinutes = { open(MINUTES) },
                                                    )
                                                }
                                            }

                                            Tab.Calls -> {
                                                CallsScreen(
                                                    state,
                                                    padding,
                                                    bar,
                                                    onPerson,
                                                    onLong = { call -> call.number?.let { menu = MenuFor(call.key, it, call) } },
                                                    onCall = onCall,
                                                    onText = onText,
                                                    onSave = { number ->
                                                        context.openIfAny(EditAsk(numbers = listOf(number)).intent(context))
                                                    },
                                                    onBlock = { number -> model.block(number) },
                                                    onSearch = { open(SEARCH) },
                                                )
                                            }

                                            Tab.People -> {
                                                PeopleScreen(
                                                    state,
                                                    padding,
                                                    bar,
                                                    onCall,
                                                    onPerson,
                                                    onNew = { context.openIfAny(EditAsk().intent(context)) },
                                                    onKeep = { context.openIfAny(newContact(context, it.number, it.name)) },
                                                    onLong = { person ->
                                                        val number = person.numbers.first()
                                                        menu = MenuFor(numberKey(number), number)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    menu?.let { shownMenu ->
        RowMenu(
            menu = shownMenu,
            state = state,
            onDismiss = { menu = null },
            onCall = model::call,
            onRemind = { model.remind(shownMenu.key, shownMenu.number, it) },
            onText = { onText(shownMenu.number) },
            onLook = { open(LOOK + shownMenu.key) },
            onDelete = model::forget,
            onBlock = { model.block(shownMenu.number) },
        )
    }
}

/** "88 left on Personal", or an invitation to add a pack. */
@Composable
private fun minutesLeft(state: PhoneState): String {
    val pack = state.kept.packs.firstOrNull() ?: return stringResource(R.string.settings_minutes_none)
    val sim = state.sims.find { it.handle.id == pack.simId } ?: return stringResource(R.string.settings_minutes_none)
    return stringResource(R.string.settings_minutes_left, packUse(pack, state.everyCall, state.now, state.zone).left, sim.label)
}

private fun ringtonePicker(current: String?): Intent =
    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current?.toUri())

private val StackSaver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { mutableStateListOf(*it.toTypedArray()) })

/** bubblePhone's own editor for a contact, or a new one with the number filled in (ADR-007). */
private fun editAsk(
    state: PhoneState,
    key: String,
): EditAsk {
    val contact = state.contact(key)
    if (contact != null) return EditAsk(contactId = contact.id)
    val number = state.callsWith(key).firstOrNull()?.number ?: state.week(key)?.number ?: key
    return EditAsk(name = state.week(key)?.name, numbers = listOf(number))
}

/** A new contact with [number], in bubblePhone's editor. */
fun newContact(
    context: Context,
    number: String,
    name: String?,
): Intent = EditAsk(name = name, numbers = listOf(number)).intent(context)

/** Opens a screen, if the phone has one for it. */
fun Context.openIfAny(intent: Intent) {
    try {
        // From the call screen too, which runs in a task of its own.
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // No such app on this phone: the button does nothing.
    }
}

/** The screen on top and how deep it sits. The three tabs count as one screen, so a swipe between them is no move. */
private data class Top(
    val route: String,
    val depth: Int,
)

private fun topOf(stack: List<String>) = Top(if (stack.size == 1) TABS else stack.last(), stack.size)

/**
 * Going deeper, the new screen slides in from the side over the old one, which drifts back a little. Going back,
 * the screen on top shrinks toward the edge you swiped from and fades late, so most of the gesture shows the
 * screen underneath at full strength. The keypad rises from the bottom instead, as it sits under your thumb.
 */
private fun AnimatedContentTransitionScope<Top>.screenMotion(fromRight: Boolean): ContentTransform {
    val deeper = targetState.depth > initialState.depth
    val moved = tween<IntOffset>(MOVE_MS, easing = Emphasized)
    val keypad = (if (deeper) targetState else initialState).route == KEYPAD
    val away = if (fromRight) -1 else 1
    val transform =
        when {
            keypad && deeper -> {
                (slideInVertically(moved) { it / 4 } + fadeIn(tween(FADE_MS))) togetherWith
                    fadeOut(tween(FADE_MS, delayMillis = FADE_MS))
            }

            keypad -> {
                EnterTransition.None togetherWith
                    (
                        slideOutVertically(moved) { it / 4 } +
                            scaleOut(tween(MOVE_MS, easing = Emphasized), PEEK_SCALE) +
                            fadeOut(tween(FADE_MS, delayMillis = MOVE_MS - FADE_MS))
                    )
            }

            deeper -> {
                (slideInHorizontally(moved) { it / 5 } + fadeIn(tween(FADE_MS))) togetherWith
                    (slideOutHorizontally(moved) { -it / 12 } + fadeOut(tween(FADE_MS, delayMillis = FADE_MS)))
            }

            else -> {
                slideInHorizontally(moved) { -away * it / 12 } togetherWith
                    (
                        slideOutHorizontally(moved) { away * it / 6 } +
                            scaleOut(tween(MOVE_MS, easing = Emphasized), PEEK_SCALE) +
                            fadeOut(tween(FADE_MS, delayMillis = MOVE_MS - FADE_MS))
                    )
            }
        }
    // The deeper screen is always drawn on top, coming or going.
    return transform.apply { targetContentZIndex = targetState.depth.toFloat() }
}

/** Material's emphasized curve: quick to answer, gentle to land. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val MOVE_MS = 400
private const val FADE_MS = 160
private const val PEEK_SCALE = 0.9f
private val LEAVING_CORNER = 32.dp
