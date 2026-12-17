package io.github.saif64.bubblephone.call

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.design.BubbleIcons

/** What you wanted to say, to tick off, and notes that are saved as you type (screens 8 and 20). */
@Composable
fun NotesCard(
    items: List<NextTime>,
    note: String,
    onTick: (NextTime) -> Unit,
    onNote: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .notesPaper()
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.call_notes), color = PaperSoft, fontSize = 13.sp)
            Text(stringResource(R.string.call_autosaved), color = PaperSoft, fontSize = 13.sp)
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
                TickBox(item.done)
                Text(
                    item.text,
                    Modifier.weight(1f),
                    color = if (item.done) PaperSoft else PaperInk,
                    fontSize = 16.sp,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                )
            }
        }
        Box(Modifier.padding(top = 8.dp)) {
            if (note.isEmpty()) Text(stringResource(R.string.call_note_hint), color = PaperSoft, fontSize = 17.sp, lineHeight = 1.45.em)
            BasicTextField(
                note,
                onNote,
                Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(color = PaperInk, fontSize = 17.sp, lineHeight = 1.45.em),
                cursorBrush = SolidColor(Color(0xFF2D4BFF)),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
    }
}

@Composable
fun TickBox(done: Boolean) {
    val shape = RoundedCornerShape(4.dp)
    val drawn = if (done) Modifier.background(PaperInk, shape) else Modifier.border(1.5.dp, PaperInk.copy(alpha = 0.6f), shape)
    Box(Modifier.size(20.dp).then(drawn), Alignment.Center) {
        if (done) Icon(painterResource(BubbleIcons.Check), contentDescription = null, Modifier.size(14.dp), Color.White)
    }
}

/** The notes card as in the mockup: flat cream with a soft shadow. */
internal fun Modifier.notesPaper(): Modifier {
    val shape = RoundedCornerShape(18.dp)
    return shadow(20.dp, shape, ambientColor = Color(0x26111113), spotColor = Color(0x26111113)).background(Color(0xFFFFFDF6), shape)
}
