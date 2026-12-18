package io.github.saif64.bubblephone.card

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.PhotoShape
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.phone.Sim

/**
 * Your contact card (approved 2026-12-18): a QR code made on this phone that any camera reads as a contact. You pick
 * which SIM's number goes in it, and can change the name and numbers right here.
 */
@Composable
fun MyCardScreen(
    card: MyCard,
    sims: List<Sim>,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onChange: (MyCard) -> Unit,
    onShare: () -> Unit,
    onScan: () -> Unit,
) {
    val g = glassColors
    val inCode = card.inCode(sims)
    Column(
        Modifier
            .fillMaxSize()
            .aurora(g)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = top, bottom = bottom),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(BubbleIcons.Back, stringResource(R.string.back), onBack, g.button, g.text, size = 44.dp, iconSize = 22.dp)
            Text(
                stringResource(R.string.card_mine),
                Modifier.semantics { heading() },
                color = g.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        val shape = RoundedCornerShape(34.dp)
        Column(
            Modifier
                .padding(top = 20.dp)
                .fillMaxWidth()
                .clip(shape)
                .glass(g, shape)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Avatar(card.name.ifBlank { "?" }, null, 56.dp, shape = PhotoShape.Cookie.shape)
                Column(Modifier.weight(1f)) {
                    Field(
                        card.name,
                        stringResource(R.string.card_name_hint),
                        BubbleType.headline(26f).copy(color = g.text),
                        g,
                        KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    ) { onChange(card.copy(name = it)) }
                    Text(
                        inCode.numbers.joinToString(" · ").ifEmpty { stringResource(R.string.card_no_number) },
                        Modifier.padding(top = 5.dp),
                        color = g.soft,
                        fontSize = 13.5.sp,
                    )
                }
            }
            Box(
                Modifier
                    .padding(top = 20.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White)
                    .padding(14.dp),
                Alignment.Center,
            ) {
                if (inCode.numbers.isEmpty()) {
                    Text(
                        stringResource(R.string.card_needs_number),
                        Modifier.size(QR_SIDE).padding(24.dp),
                        color = Color(0xFF5F646D),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    QrCode(vCard(inCode), stringResource(R.string.card_code_spoken, inCode.name), Modifier.size(QR_SIDE))
                }
            }
            Text(
                stringResource(R.string.card_point_here),
                Modifier.padding(top = 14.dp),
                color = g.soft,
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            stringResource(R.string.card_number_in_code),
            Modifier.padding(start = 6.dp, top = 20.dp, bottom = 10.dp),
            color = g.soft,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (sims.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val all = card.picked.isEmpty() || sims.all { it.handle.id in card.picked }
                sims.forEach { sim ->
                    val id = sim.handle.id
                    Pick(sim.label, !all && id in card.picked, g) { onChange(card.copy(picked = setOf(id))) }
                }
                Pick(stringResource(R.string.card_both), all, g) { onChange(card.copy(picked = emptySet())) }
            }
        }
        // A number for each SIM in the code, so one the SIM doesn't carry can be typed once.
        val shown = sims.filter { card.picked.isEmpty() || it.handle.id in card.picked }
        val rows = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .clip(rows)
                .glass(g, rows)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            if (shown.isEmpty()) {
                Text(stringResource(R.string.card_no_sim), Modifier.padding(vertical = 12.dp), color = g.soft, fontSize = 14.sp)
            }
            shown.forEach { sim ->
                val id = sim.handle.id
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Icon(painterResource(BubbleIcons.Sim), contentDescription = null, Modifier.size(20.dp), g.soft)
                    Text(sim.label, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Box(Modifier.weight(1f)) {
                        Field(
                            card.numbers[id].orEmpty(),
                            stringResource(R.string.card_number_hint),
                            TextStyle(color = g.text, fontSize = 15.sp, textAlign = TextAlign.End),
                            g,
                            KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                            spoken = stringResource(R.string.card_number_spoken, sim.label),
                        ) { onChange(card.copy(numbers = card.numbers + (id to it))) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), Arrangement.spacedBy(10.dp)) {
            PillButton(
                stringResource(R.string.card_share),
                { if (inCode.numbers.isNotEmpty()) onShare() },
                g.button,
                g.text,
                Modifier.weight(1f),
                BubbleIcons.Share,
                52.dp,
                15.sp,
                g.edge,
                side = 12.dp,
            )
            PillButton(
                stringResource(R.string.card_scan_short),
                onScan,
                g.accent,
                g.onAccent,
                Modifier.weight(1f),
                BubbleIcons.Scan,
                52.dp,
                15.sp,
                side = 12.dp,
            )
        }
        Row(Modifier.padding(top = 18.dp, start = 6.dp, end = 6.dp), Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(BubbleIcons.Lock), contentDescription = null, Modifier.padding(top = 2.dp).size(16.dp), g.soft)
            Text(stringResource(R.string.card_private), color = g.soft, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun Pick(
    text: String,
    chosen: Boolean,
    g: GlassColors,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (chosen) g.accent else g.button)
            .border(1.dp, if (chosen) g.accent else g.edge, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        Text(text, color = if (chosen) g.onAccent else g.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Text that reads as text and is edited in place. */
@Composable
private fun Field(
    value: String,
    hint: String,
    style: TextStyle,
    g: GlassColors,
    keyboard: KeyboardOptions,
    spoken: String? = null,
    onValue: (String) -> Unit,
) {
    BasicTextField(
        value,
        onValue,
        Modifier
            .fillMaxWidth()
            .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier),
        textStyle = style,
        keyboardOptions = keyboard,
        singleLine = true,
        cursorBrush = SolidColor(g.accent),
        decorationBox = { inner ->
            Box(contentAlignment = if (style.textAlign == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, style = style.copy(color = g.soft))
                inner()
            }
        },
    )
}

private val QR_SIDE = 236.dp
