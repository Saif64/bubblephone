package io.github.saif64.bubblephone.call

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors

/**
 * What you wanted to say, to tick off, and notes that are saved as you type (screens 8 and 20).
 *
 * The words live here while you type and are handed to [onNote] after each change, so a slow save or a call
 * whose side info never loaded can't swallow a letter. On a locked phone the card stays in view but asks to
 * be unlocked first, through [onUnlock], so private words never show on the lock screen.
 */
@Composable
fun NotesCard(
    items: List<NextTime>,
    note: String,
    onTick: (NextTime) -> Unit,
    onNote: (String) -> Unit,
    key: Any,
    locked: Boolean = false,
    onUnlock: () -> Unit = {},
    /** The note saved with the last call, and when that was: "Your note from yesterday's call". */
    last: Pair<String, String>? = null,
) {
    val g = glassColors
    var text by rememberSaveable(key) { mutableStateOf(note) }
    // A note saved earlier for this call turns up once the side info has loaded.
    LaunchedEffect(key, note) { if (text.isEmpty() && note.isNotEmpty()) text = note }
    val focus = remember { FocusRequester() }
    var wantFocus by remember { mutableStateOf(false) }
    LaunchedEffect(wantFocus, locked) {
        if (wantFocus && !locked) {
            focus.requestFocus()
            wantFocus = false
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .notesPaper()
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.call_notes), color = g.soft, fontSize = 13.sp)
            if (!locked) Text(stringResource(R.string.call_autosaved), color = g.soft, fontSize = 13.sp)
        }
        if (locked) {
            Text(
                stringResource(R.string.call_note_unlock),
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .clickable(role = Role.Button) {
                        wantFocus = true
                        onUnlock()
                    },
                color = g.text,
                fontSize = 17.sp,
                lineHeight = 1.45.em,
            )
            return@Column
        }
        if (last != null) {
            // Last time's note comes back, so what you agreed is in front of you now.
            Column(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .background(g.track, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.size(14.dp), g.accent)
                    Text(last.second, color = g.soft, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(last.first, Modifier.padding(top = 3.dp), color = g.text, fontSize = 15.sp, lineHeight = 1.4.em)
            }
        }
        for (item in items) {
            Row(
                Modifier
                    .padding(
                        top = 4.dp,
                    ).fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .toggleable(item.done, role = Role.Checkbox) { onTick(item) },
                Arrangement.spacedBy(11.dp),
                Alignment.CenterVertically,
            ) {
                TickBox(item.done, g.text)
                Text(
                    item.text,
                    Modifier.weight(1f),
                    color = if (item.done) g.soft else g.text,
                    fontSize = 16.sp,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                )
            }
        }
        Box(Modifier.padding(top = 8.dp)) {
            if (text.isEmpty()) Text(stringResource(R.string.call_note_hint), color = g.soft, fontSize = 17.sp, lineHeight = 1.45.em)
            BasicTextField(
                text,
                {
                    text = it
                    onNote(it)
                },
                Modifier.fillMaxWidth().heightIn(min = 32.dp).focusRequester(focus),
                textStyle = LocalTextStyle.current.copy(color = g.text, fontSize = 17.sp, lineHeight = 1.45.em),
                cursorBrush = SolidColor(g.accent),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
    }
}

@Composable
fun TickBox(
    done: Boolean,
    ink: Color = PaperInk,
) {
    val shape = RoundedCornerShape(6.dp)
    val drawn = if (done) Modifier.background(ink, shape) else Modifier.border(1.5.dp, ink.copy(alpha = 0.6f), shape)
    Box(Modifier.size(20.dp).then(drawn), Alignment.Center) {
        if (done) {
            Icon(
                painterResource(BubbleIcons.Check),
                contentDescription = null,
                Modifier.size(14.dp),
                if (ink ==
                    PaperInk
                ) {
                    Color.White
                } else {
                    glassColors.ground
                },
            )
        }
    }
}

/** The notes card on glass, light or dark with the theme. */
@Composable
internal fun Modifier.notesPaper(): Modifier {
    val shape = RoundedCornerShape(22.dp)
    // Frosted, so its small caption reads over the person behind it (1.4.1).
    return frosted(glassColors, shape)
}
