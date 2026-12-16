package io.github.saif64.bubblephone.keypad

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.lineBox
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.pressSquash

/** The twelve keys, on the keypad and during a call. A long press on 0 is +. */
@Composable
fun Keys(
    ground: Color,
    border: Color,
    text: Color,
    soft: Color,
    onKey: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Phone keys read 1 2 3 in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier, Arrangement.spacedBy(10.dp)) {
            for (row in listOf("123", "456", "789", "*0#")) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (key in row) Key(key, ground, border, text, soft, onKey, Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Key(
    key: Char,
    ground: Color,
    border: Color,
    text: Color,
    soft: Color,
    onKey: (Char) -> Unit,
    modifier: Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(31.dp)
    Column(
        modifier
            .pressSquash(source)
            .height(62.dp)
            .clip(shape)
            .background(ground)
            .border(1.dp, border, shape)
            .combinedClickable(
                source,
                LocalIndication.current,
                role = Role.Button,
                onLongClickLabel = if (key == '0') "+" else null,
                onLongClick = if (key == '0') ({ onKey('+') }) else null,
                onClick = { onKey(key) },
            ),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Text(
            "$key",
            Modifier.lineBox(
                with(LocalDensity.current) {
                    28.sp.toDp()
                },
            ),
            text,
            style = BubbleType.headline(28f, 1f).copy(letterSpacing = 0.em),
        )
        val letters = if (key == '0') stringResource(R.string.keypad_zero_hold) else KeyLetters[key]
        if (letters != null) {
            Text(
                letters,
                // TalkBack says the digit; the letters under it are for the eye.
                Modifier.padding(top = 1.dp).clearAndSetSemantics {},
                color = soft,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.15.em,
                lineHeight = 1.em,
            )
        }
    }
}
