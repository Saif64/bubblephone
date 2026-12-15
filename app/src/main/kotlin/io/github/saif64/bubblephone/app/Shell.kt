package io.github.saif64.bubblephone.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Intents.Insert
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.calls.CallsScreen
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.home.HomeScreen
import io.github.saif64.bubblephone.keypad.KeypadRoute
import io.github.saif64.bubblephone.notify.textIntent
import io.github.saif64.bubblephone.people.PeopleScreen
import io.github.saif64.bubblephone.people.PersonScreen
import io.github.saif64.bubblephone.search.SearchScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val KEYPAD = "keypad"
private const val SEARCH = "search"
private const val PERSON = "person:"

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
    BackHandler(enabled = stack.size == 1 && here != Tab.Home.name) { stack[0] = Tab.Home.name }

    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val top = maxOf(44.dp, bars.calculateTopPadding() + 8.dp)
    val bottom = maxOf(18.dp, bars.calculateBottomPadding() + 6.dp)
    val onCall = { number: String -> model.call(number) }
    val onText = { number: String -> context.openIfAny(textIntent(number)) }
    val onPerson = { key: String -> open(PERSON + key) }

    saved.SaveableStateProvider(here) {
        when {
            here == KEYPAD -> {
                KeypadRoute(graph, dialed, onDialedShown, onClose = back)
            }

            here == SEARCH -> {
                SearchScreen(state, top, onBack = back, onPerson = onPerson, onCall = onCall)
            }

            here.startsWith(PERSON) -> {
                val key = here.removePrefix(PERSON)
                PersonScreen(
                    state = state,
                    key = key,
                    top = top,
                    bottom = bottom + 16.dp,
                    onBack = back,
                    onEdit = { context.openIfAny(editIntent(state, key)) },
                    onCall = onCall,
                    onText = onText,
                    onAdd = { model.addNextTime(state.personKey(key), it) },
                    onTick = model::tick,
                )
            }

            else -> {
                val tab = Tab.valueOf(here)
                LaunchedEffect(tab, state.calls) { if (tab != Tab.People) withContext(Dispatchers.IO) { graph.missed.clear() } }
                val bar = @Composable { TopBar(state.sims, state.sim, onSearch = { open(SEARCH) }, onNextSim = model::nextSim) }
                val padding = PaddingValues(top = top, bottom = bottom + 66.dp + 20.dp)
                Box(Modifier.fillMaxSize().background(BubbleColors.Background)) {
                    when (tab) {
                        Tab.Home -> {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(padding)
                                    .padding(horizontal = 16.dp),
                            ) {
                                bar()
                                HomeScreen(state, onCall, onText, onPerson)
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
                                onNew = { context.openIfAny(Intent(Intent.ACTION_INSERT, Contacts.CONTENT_URI)) },
                                onKeep = { context.openIfAny(newContact(it.number, it.name)) },
                            )
                        }
                    }
                    BottomBar(
                        tab,
                        onTab = { stack[0] = it.name },
                        onKeypad = { open(KEYPAD) },
                        Modifier.align(Alignment.BottomCenter).padding(bottom = bottom),
                    )
                }
            }
        }
    }
}

private val StackSaver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { mutableStateListOf(*it.toTypedArray()) })

/** Android's editor for a contact, or a new one with the number filled in. */
private fun editIntent(
    state: PhoneState,
    key: String,
): Intent {
    val contact = state.contact(key)
    return if (contact != null) {
        Intent(Intent.ACTION_EDIT, Contacts.getLookupUri(contact.id, contact.lookupKey)).putExtra("finishActivityOnSaveCompleted", true)
    } else {
        newContact(state.callsWith(key).firstOrNull()?.number ?: state.week(key)?.number ?: key, state.week(key)?.name)
    }
}

fun newContact(
    number: String,
    name: String?,
): Intent =
    Intent(Intent.ACTION_INSERT, Contacts.CONTENT_URI)
        .putExtra(Insert.PHONE, number)
        .putExtra(Insert.NAME, name)
        .putExtra("finishActivityOnSaveCompleted", true)

/** Opens another app's screen, if the phone has one for it. */
fun Context.openIfAny(intent: Intent) {
    try {
        // From the call screen too, which runs in a task of its own.
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // No such app on this phone: the button does nothing.
    }
}
