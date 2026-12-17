package io.github.saif64.bubblephone.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.Group
import io.github.saif64.bubblephone.design.OpenRow
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.people.PersonRow

/** Someone or some number that matches. [detail] says why. */
data class Found(
    val key: String,
    val number: String,
    val name: String,
    val detail: String?,
    val photoUri: String?,
)

/** People by name, number or a note about them, then strangers in the call log. */
fun search(
    state: PhoneState,
    query: String,
): List<Found> {
    val words = query.trim()
    if (words.isEmpty()) return emptyList()
    val digits = words.mapNotNull { c -> Character.digit(c, 10).takeIf { it >= 0 } }.joinToString("")
    val number = digits.isNotEmpty() && words.none(Char::isLetter)
    val noted =
        state.kept.notes
            .filter { it.text.contains(words, ignoreCase = true) }
            .associateBy { it.person }

    // With a country code or without, as elsewhere. Anything shorter is part of a number.
    fun hit(text: String) = number && if (digits.length > 10) numberKey(digits) == numberKey(text) else digits in text.filter(Char::isDigit)
    val people =
        state.contacts.mapNotNull { person ->
            val key = numberKey(person.numbers.first())
            val matched = person.numbers.find(::hit)
            val photo = person.photoUri ?: person.thumbnailUri
            when {
                person.name.contains(words, ignoreCase = true) -> Found(key, person.numbers.first(), person.name, null, photo)
                matched != null -> Found(key, matched, person.name, matched, photo)
                key in noted -> Found(key, person.numbers.first(), person.name, noted[key]?.text, photo)
                else -> null
            }
        }
    val strangers =
        state.calls
            .filter { state.contact(it.key) == null && it.number != null }
            .distinctBy { it.key }
            .filter { call -> hit(call.number.orEmpty()) || call.key in noted || state.savedName(call.key)?.contains(words, true) == true }
            .map { Found(it.key, it.number.orEmpty(), state.savedName(it.key) ?: it.number.orEmpty(), noted[it.key]?.text, null) }
    return people + strangers
}

@Composable
fun SearchScreen(
    state: PhoneState,
    top: Dp,
    onBack: () -> Unit,
    onPerson: (String) -> Unit,
    onCall: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(state, query) { search(state, query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .padding(top = top)
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            RoundButton(
                BubbleIcons.Back,
                stringResource(R.string.back),
                onBack,
                BubbleColors.Surface,
                BubbleColors.TextPrimary,
                size = 50.dp,
            )
            val shape = RoundedCornerShape(25.dp)
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .background(BubbleColors.Surface, shape)
                    .border(1.dp, BubbleColors.Border, shape)
                    .padding(horizontal = 17.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(BubbleIcons.Search), contentDescription = null, Modifier.size(19.dp), BubbleColors.TextSecondary)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.search_hint), color = BubbleColors.TextSecondary, maxLines = 1)
                    BasicTextField(
                        query,
                        { query = it },
                        Modifier.fillMaxWidth().focusRequester(focus),
                        textStyle = LocalTextStyle.current.copy(color = BubbleColors.TextPrimary),
                        cursorBrush = SolidColor(BubbleColors.Link),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                }
            }
        }
        if (query.isBlank()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Group { OpenRow(stringResource(R.string.settings), onSettings, icon = BubbleIcons.Settings) }
            }
        }
        if (query.isNotBlank() && found.isEmpty()) {
            Text(stringResource(R.string.search_empty), Modifier.padding(horizontal = 18.dp), color = BubbleColors.TextSecondary)
        }
        LazyColumn {
            items(found, key = { it.key }) { hit ->
                Box(Modifier.animateItem()) {
                    PersonRow(
                        hit.name,
                        hit.detail ?: state.lastTalk(hit.key)?.let { phrases.talked(it.at, state.now) } ?: hit.number,
                        hit.photoUri,
                        onOpen = { onPerson(hit.key) },
                        onCall = { onCall(hit.number) },
                        hero = hit.key,
                    )
                }
            }
        }
    }
}
