package io.github.saif64.bubblephone.keypad

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.FittedText
import io.github.saif64.bubblephone.call.HeroText
import io.github.saif64.bubblephone.call.rememberFitted
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.phone.Sim

/** A match with the line under the name, such as when you last talked. */
data class KeypadRow(
    val match: KeypadMatch,
    val detail: String,
)

/** Screen 6. Type a number or spell a name, then pick a SIM. */
@Composable
fun KeypadScreen(
    typed: String,
    rows: List<KeypadRow>,
    sims: List<Sim>,
    onKey: (Char) -> Unit,
    onErase: () -> Unit,
    onEraseAll: () -> Unit,
    onCall: (number: String, sim: Sim?) -> Unit,
    onClose: () -> Unit,
    hint: String? = null,
    onSave: () -> Unit = {},
) {
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = maxOf(44.dp, bars.calculateTopPadding() + 8.dp),
                bottom = maxOf(44.dp, bars.calculateBottomPadding() + 10.dp),
            ),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(
                Modifier
                    .squashClickable(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(BubbleColors.Surface)
                            .border(1.dp, BubbleColors.Border, CircleShape),
                        onClick = onClose,
                    ),
                Alignment.Center,
            ) {
                Icon(
                    painterResource(BubbleIcons.Close),
                    stringResource(R.string.keypad_close),
                    Modifier.size(20.dp),
                    BubbleColors.TextPrimary,
                )
            }
            Text(stringResource(R.string.keypad_hint), color = BubbleColors.TextSecondary, fontSize = 14.sp)
        }
        Typed(typed, onErase, onEraseAll)
        Box(Modifier.fillMaxWidth().height(1.dp).background(BubbleColors.Border))
        LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
            itemsIndexed(rows, key = { _, row -> row.match.contact.id }) { index, row ->
                Box(Modifier.animateItem()) { Match(row, first = index == 0) { onCall(row.match.number, null) } }
            }
            if (typed.count(Char::isDigit) >= SAVE_FROM && typed.none { it == '*' || it == '#' }) {
                item(key = "save") { Box(Modifier.animateItem()) { SaveLink(typed, onSave) } }
            }
        }
        Keys(
            BubbleColors.Surface,
            BubbleColors.Border,
            BubbleColors.TextPrimary,
            BubbleColors.TextSecondary,
            onKey,
            Modifier.padding(top = 9.dp),
        )
        Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
            val enabled = typed.isNotEmpty()
            if (sims.size < 2) {
                val label = sims.firstOrNull()?.label ?: stringResource(R.string.keypad_call)
                CallButton(
                    label,
                    BubbleColors.Accent,
                    BubbleColors.OnAccent,
                    enabled,
                    Modifier.weight(1f),
                ) { onCall(typed, sims.firstOrNull()) }
            } else {
                for (sim in sims) {
                    val first = sim.index == 0
                    CallButton(
                        sim.label,
                        if (first) BubbleColors.Accent else BubbleColors.TextPrimary,
                        if (first) BubbleColors.OnAccent else BubbleColors.Surface,
                        enabled,
                        Modifier.weight(1f),
                        badge = if (first) BubbleColors.OnAccent else BubbleColors.Lime,
                    ) { onCall(typed, sim) }
                }
            }
        }
        if (hint != null && typed.isNotEmpty()) {
            Text(
                hint,
                Modifier.fillMaxWidth().padding(top = 8.dp),
                color = BubbleColors.TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Typed this far, a number is worth offering to save. */
private const val SAVE_FROM = 5

/** "+ Save 01712 34… as a new contact", as a link. */
@Composable
private fun SaveLink(
    typed: String,
    onSave: () -> Unit,
) {
    Text(
        stringResource(R.string.keypad_save, spaced(typed)),
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onSave)
            .heightIn(min = 44.dp)
            .wrapContentHeight(Alignment.CenterVertically),
        color = BubbleColors.Link,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** "Mobile, Bangladesh" once the digits tell: 013 to 019, or +880 then 13 to 19. Null rather than a guess. */
fun numberPlace(typed: String): Int? {
    if (typed.any { !it.isDigit() && it != '+' }) return null
    val digits = typed.filter(Char::isDigit)
    val local =
        when {
            typed.startsWith("+880") || (typed.startsWith("880") && digits.length > 3) -> "0" + digits.drop(3)
            typed.startsWith("+") -> return null
            else -> digits
        }
    return if (local.length >= 3 && local.startsWith("01") && local[2] in '3'..'9') R.string.keypad_mobile_bd else null
}

/** 01712 345678, split after the operator code as people write it. Anything else stays as typed. */
fun spaced(typed: String): String {
    if (typed.length <= 5 || typed.any { !it.isDigit() } || !typed.startsWith("01")) return typed
    return typed.substring(0, 5) + " " + typed.substring(5)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Typed(
    typed: String,
    onErase: () -> Unit,
    onEraseAll: () -> Unit,
) {
    Row(Modifier.padding(top = 22.dp, bottom = 16.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.Bottom) {
        // Shrinks for a long number, so every digit stays in view.
        BoxWithConstraints(Modifier.weight(1f)) {
            if (typed.isNotEmpty()) {
                val shown = spaced(typed)
                val size = rememberFitted(shown, maxWidth, 48.dp).size
                Column {
                    HeroText(shown, FittedText(listOf(shown), size, 1f), BubbleColors.TextPrimary)
                    numberPlace(typed)?.let {
                        Text(stringResource(it), Modifier.padding(top = 6.dp), color = BubbleColors.TextSecondary, fontSize = 13.sp)
                    }
                }
            }
        }
        if (typed.isNotEmpty()) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        role = Role.Button,
                        onLongClickLabel = stringResource(R.string.keypad_erase_all),
                        onLongClick = onEraseAll,
                        onClick = onErase,
                    ),
                Alignment.Center,
            ) {
                Icon(
                    painterResource(BubbleIcons.Erase),
                    stringResource(R.string.keypad_erase),
                    Modifier.size(26.dp),
                    BubbleColors.TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun Match(
    row: KeypadRow,
    first: Boolean,
    onCall: () -> Unit,
) {
    val contact = row.match.contact
    val call = stringResource(R.string.call_person, contact.name)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onCall)
            .semantics(mergeDescendants = true) { contentDescription = call },
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Avatar(contact.name, contact.photoUri ?: contact.thumbnailUri, 44.dp, initialSize = 18.sp)
        Column(Modifier.weight(1f)) {
            Spelled(contact.name, row.match.range)
            Text(row.detail, color = BubbleColors.TextSecondary, fontSize = 13.sp, lineHeight = 1.3.em, maxLines = 1)
        }
        // The closest match gets the filled button, as in the mockup.
        val button =
            if (first) {
                Modifier.background(BubbleColors.Link, CircleShape)
            } else {
                Modifier.border(1.dp, BubbleColors.Border, CircleShape).background(BubbleColors.Surface, CircleShape)
            }
        Box(Modifier.size(44.dp).then(button), Alignment.Center) {
            Icon(
                painterResource(BubbleIcons.Call),
                contentDescription = null,
                Modifier.size(20.dp),
                if (first) Color.White else BubbleColors.Link,
            )
        }
    }
}

/** The name, with what the digits spell marked in lime. */
@Composable
private fun Spelled(
    name: String,
    range: IntRange?,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    Text(
        name,
        Modifier.drawBehind {
            val text = layout ?: return@drawBehind
            if (range == null || range.last >= text.layoutInput.text.length || text.getLineForOffset(range.last) != 0) return@drawBehind
            val from = text.getBoundingBox(range.first)
            val to = text.getBoundingBox(range.last)
            with(density) {
                drawRoundRect(
                    BubbleColors.Lime,
                    Offset(from.left - 3.dp.toPx(), from.top),
                    Size(to.right - from.left + 6.dp.toPx(), from.height),
                    CornerRadius(5.dp.toPx()),
                )
            }
        },
        color = BubbleColors.TextPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 1.3.em,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
    )
}

@Composable
private fun CallButton(
    label: String,
    ground: Color,
    text: Color,
    enabled: Boolean,
    modifier: Modifier,
    badge: Color? = null,
    onClick: () -> Unit,
) {
    val described = stringResource(R.string.keypad_call_with, label)
    Row(
        modifier
            .squashClickable(Modifier.clip(RoundedCornerShape(30.dp)).background(ground), onClick = { if (enabled) onClick() })
            .heightIn(min = 60.dp)
            .padding(horizontal = 18.dp)
            .semantics(mergeDescendants = true) { contentDescription = described },
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (badge != null) {
            // The SIM's first letter on a small square, as on the SIM label everywhere else.
            Box(Modifier.size(22.dp).background(badge, RoundedCornerShape(6.dp)).clearAndSetSemantics {}, Alignment.Center) {
                Text(
                    label.take(1).uppercase(),
                    color =
                        if (badge ==
                            BubbleColors.Lime
                        ) {
                            BubbleColors.OnLime
                        } else {
                            ground
                        },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 1.em,
                )
            }
        } else {
            Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(20.dp), text)
        }
        Text(label, color = text, style = BubbleType.headline(20f, 1.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
