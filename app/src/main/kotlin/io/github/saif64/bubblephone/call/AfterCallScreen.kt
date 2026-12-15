package io.github.saif64.bubblephone.call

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.Chip
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.squashClickable

enum class RemindIn { Hour, Tonight, Tomorrow }

/** Screen 11, after talking to a number that is not in the contacts. */
@Composable
fun AfterCallScreen(
    number: String,
    length: String,
    until: String,
    suggestedName: String?,
    onSkip: () -> Unit,
    onSaveForWeek: (name: String) -> Unit,
    onSaveToContacts: () -> Unit,
    onBlock: () -> Unit,
    onRemind: (RemindIn) -> Unit,
    onNote: (String) -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    var blocking by rememberSaveable { mutableStateOf(false) }
    var reminded by rememberSaveable { mutableStateOf<RemindIn?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .padding(callPadding())
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), Arrangement.End) {
                Box(
                    Modifier
                        .squashClickable(
                            Modifier.clip(RoundedCornerShape(24.dp)),
                            onClick = onSkip,
                        ).heightIn(min = 48.dp)
                        .padding(horizontal = 6.dp),
                    Alignment.Center,
                ) {
                    Text(stringResource(R.string.after_skip), color = BubbleColors.Link, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Headline(
                AnnotatedString(stringResource(R.string.after_title)),
                56f,
                Modifier.padding(top = 14.dp, bottom = 18.dp).semantics { heading() },
                line = 0.98f,
            )
            val pill = RoundedCornerShape(28.dp)
            Row(
                Modifier
                    .background(BubbleColors.Surface, pill)
                    .border(1.dp, BubbleColors.Border, pill)
                    .heightIn(min = 56.dp)
                    .padding(start = 8.dp, end = 20.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Avatar("?", null, 38.dp, initialSize = 16.sp)
                Column {
                    Text(number, color = BubbleColors.TextPrimary, fontWeight = FontWeight.Bold, lineHeight = 1.22.em)
                    Text(
                        stringResource(R.string.after_just_now, length),
                        color = BubbleColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 1.22.em,
                    )
                }
            }
            Column(Modifier.padding(top = 26.dp), Arrangement.spacedBy(9.dp)) {
                Choice(
                    BubbleIcons.Week,
                    stringResource(R.string.after_week),
                    if (suggestedName == null) {
                        stringResource(R.string.after_week_until, until)
                    } else {
                        stringResource(R.string.after_week_as, suggestedName, until)
                    },
                    butter = true,
                ) { if (suggestedName == null) naming = true else onSaveForWeek(suggestedName) }
                Choice(
                    BubbleIcons.AddPerson,
                    stringResource(R.string.after_contacts),
                    stringResource(R.string.after_contacts_body),
                    onClick = onSaveToContacts,
                )
                Choice(
                    BubbleIcons.Block,
                    stringResource(R.string.after_block),
                    stringResource(R.string.after_block_body),
                ) { blocking = true }
            }
            Text(
                stringResource(R.string.after_remind),
                Modifier.padding(top = 30.dp, bottom = 10.dp).semantics { heading() },
                color = BubbleColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (choice in RemindIn.entries) {
                    val label =
                        when (choice) {
                            RemindIn.Hour -> R.string.after_hour
                            RemindIn.Tonight -> R.string.after_tonight
                            RemindIn.Tomorrow -> R.string.after_tomorrow
                        }
                    Chip(stringResource(label), choice == reminded, {
                        reminded = choice
                        onRemind(choice)
                    })
                }
            }
        }
        val field = RoundedCornerShape(29.dp)
        Row(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .background(BubbleColors.Surface, field)
                .border(1.dp, BubbleColors.Border, field)
                .heightIn(min = 58.dp)
                .padding(horizontal = 18.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.size(20.dp), BubbleColors.TextSecondary)
            Field(note, stringResource(R.string.after_note), Modifier.weight(1f)) {
                note = it
                onNote(it)
            }
        }
    }
    if (naming) {
        NameDialog(onDismiss = { naming = false }) {
            naming = false
            onSaveForWeek(it)
        }
    }
    if (blocking) {
        BlockDialog(onDismiss = { blocking = false }) {
            blocking = false
            onBlock()
        }
    }
}

@Composable
private fun Choice(
    icon: Int,
    title: String,
    body: String,
    butter: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val ink = if (butter) BubbleColors.OnLime else BubbleColors.TextPrimary
    val drawn =
        if (butter) {
            Modifier.clip(shape).background(BubbleColors.Butter)
        } else {
            Modifier.clip(shape).background(BubbleColors.Surface).border(1.dp, BubbleColors.Border, shape)
        }
    Row(
        Modifier
            .fillMaxWidth()
            .squashClickable(drawn, onClick = onClick)
            .heightIn(min = 74.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(23.dp), ink)
        Column {
            Text(title, color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(body, color = if (butter) Color(0xFF4B4420) else BubbleColors.TextSecondary, fontSize = 14.sp)
        }
    }
}

/** A plain text field with a hint. */
@Composable
fun Field(
    value: String,
    hint: String,
    modifier: Modifier = Modifier,
    ink: Color = BubbleColors.TextPrimary,
    soft: Color = BubbleColors.TextSecondary,
    onDone: (() -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    Box(modifier) {
        if (value.isEmpty()) Text(hint, color = soft, fontSize = 16.sp, maxLines = 1)
        BasicTextField(
            value,
            onChange,
            Modifier.fillMaxWidth(),
            textStyle = LocalTextStyle.current.copy(color = ink, fontSize = 16.sp),
            cursorBrush = SolidColor(ink),
            singleLine = onDone != null,
            keyboardOptions =
                KeyboardOptions(
                    KeyboardCapitalization.Sentences,
                    imeAction =
                        if (onDone !=
                            null
                        ) {
                            ImeAction.Done
                        } else {
                            ImeAction.Default
                        },
                ),
            keyboardActions = KeyboardActions { onDone?.invoke() },
        )
    }
}

/** A question on a card, with what to do about it below. */
@Composable
fun Ask(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismiss) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .background(BubbleColors.Surface, shape)
                .border(1.dp, BubbleColors.Border, shape)
                .padding(20.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Headline(AnnotatedString(title), 26f, Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
private fun NameDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    val save = { if (name.isNotBlank()) onSave(name.trim()) }
    Ask(stringResource(R.string.after_name_title), onDismiss) {
        val field = RoundedCornerShape(16.dp)
        Field(
            name,
            stringResource(R.string.after_name_hint),
            Modifier.fillMaxWidth().background(BubbleColors.Background, field).padding(horizontal = 14.dp, vertical = 14.dp),
            onDone = save,
        ) { name = it }
        PillButton(stringResource(R.string.save), save, BubbleColors.Accent, BubbleColors.OnAccent, Modifier.fillMaxWidth())
    }
}

/** Says what blocking also does before it does it. */
@Composable
fun BlockDialog(
    onDismiss: () -> Unit,
    onBlock: () -> Unit,
) = Ask(stringResource(R.string.block_title), onDismiss) {
    Text(stringResource(R.string.block_body), color = BubbleColors.TextPrimary)
    PillButton(stringResource(R.string.after_block), onBlock, BubbleColors.OnLime, Color.White, Modifier.fillMaxWidth(), BubbleIcons.Block)
    PillButton(stringResource(R.string.cancel), onDismiss, Color.Transparent, BubbleColors.TextPrimary, Modifier.fillMaxWidth())
}
