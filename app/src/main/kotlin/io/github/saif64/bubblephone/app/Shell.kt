package io.github.saif64.bubblephone.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.calls.CallsScreen
import io.github.saif64.bubblephone.data.Look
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

private const val KEYPAD = "keypad"
private const val SEARCH = "search"
private const val PERSON = "person:"
private const val LOOK = "look:"
private const val SETTINGS = "settings"
private const val STRANGERS = "strangers"
private const val MINUTES = "minutes"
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
    val here = stack.last()
    val open = { screen: String -> if (stack.last() != screen) stack += screen }
    val back = {
        saved.removeState(stack.removeAt(stack.lastIndex))
    }
    LaunchedEffect(dialed) { if (dialed != null) open(KEYPAD) }
    BackHandler(enabled = stack.size > 1, onBack = back)

    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val top = maxOf(44.dp, bars.calculateTopPadding() + 8.dp)
    val bottom = maxOf(18.dp, bars.calculateBottomPadding() + 6.dp)
    val onCall = { number: String -> model.call(number) }
    val onText = { number: String -> context.openIfAny(textIntent(number)) }
    val onPerson = { key: String -> open(PERSON + key) }

    // The tabs keep one saved state, whichever is showing, so a swipe never rebuilds the pager.
    saved.SaveableStateProvider(if (stack.size == 1) TABS else here) {
        when {
            here == KEYPAD -> {
                KeypadRoute(graph, dialed, onDialedShown, onClose = back)
            }

            here == SEARCH -> {
                SearchScreen(state, top, onBack = back, onPerson = onPerson, onCall = onCall, onSettings = { open(SETTINGS) })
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
                        val uri = IntentCompat.getParcelableExtra(data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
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
                )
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
                val pager = rememberPagerState(Tab.valueOf(here).ordinal) { Tab.entries.size }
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
                LaunchedEffect(tab, state.calls) { if (tab != Tab.People) withContext(Dispatchers.IO) { graph.missed.clear() } }
                BackHandler(enabled = pager.currentPage != Tab.Home.ordinal) { scope.launch { pager.animateScrollToPage(Tab.Home.ordinal) } }
                val waitingOn = remember(state.calls, state.now) { waiting(state.calls, state.now).size }
                val bar = @Composable { TopBar(state.sims, state.sim, onSearch = { open(SEARCH) }, onNextSim = model::nextSim) }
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
                                    HomeScreen(state, onCall, onText, onPerson, onMinutes = { open(MINUTES) })
                                }
                            }

                            Tab.Calls -> {
                                CallsScreen(state, padding, bar, onPerson)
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
                                )
                            }
                        }
                    }
                }
            }
        }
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
