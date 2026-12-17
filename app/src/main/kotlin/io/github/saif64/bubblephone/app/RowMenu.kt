package io.github.saif64.bubblephone.app

import android.content.ClipData
import android.content.ClipboardManager
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.BlockDialog
import io.github.saif64.bubblephone.call.RemindIn
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.Chip
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.phone.Sim
import kotlinx.coroutines.launch

/** What a long press was on: a person or number, and the call itself when it was a row in Calls. */
data class MenuFor(
    val key: String,
    val number: String,
    val call: PastCall? = null,
)

/**
 * The sheet a long press opens, as drawn: call on either SIM, a reminder to call back, then text, copy, how they
 * ring, delete the call and block. Each choice closes the sheet; blocking asks first, as everywhere else.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RowMenu(
    menu: MenuFor,
    state: PhoneState,
    onDismiss: () -> Unit,
    onCall: (String, Sim?) -> Unit,
    onRemind: (RemindIn) -> Unit,
    onText: () -> Unit,
    onLook: () -> Unit,
    onDelete: (PastCall) -> Unit,
    onBlock: () -> Unit,
) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    // The sheet slides away before it goes, so closing is as smooth as opening.
    val andClose = { act: () -> Unit ->
        scope.launch { sheet.hide() }.invokeOnCompletion {
            act()
            onDismiss()
        }
    }
    val name = state.savedName(menu.key)
    val shown = name?.substringBefore(' ') ?: menu.number
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = BubbleColors.Surface,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(40.dp, 4.dp)
                    .background(BubbleColors.Border, RoundedCornerShape(2.dp)),
            )
        },
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Text(
                name ?: menu.number,
                Modifier.padding(top = 14.dp).semantics { heading() },
                color = BubbleColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            CallButtons(state.sims, { sim -> andClose { onCall(menu.number, sim) } })
            Text(
                stringResource(R.string.after_remind),
                Modifier.padding(top = 14.dp),
                color = BubbleColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                for (choice in RemindIn.entries) {
                    val label =
                        when (choice) {
                            RemindIn.Hour -> R.string.after_hour
                            RemindIn.Tonight -> R.string.after_tonight
                            RemindIn.Tomorrow -> R.string.after_tomorrow
                        }
                    Chip(stringResource(label), false, { andClose { onRemind(choice) } })
                }
            }
            Column(Modifier.padding(top = 12.dp)) {
                Line(BubbleIcons.Text, stringResource(R.string.menu_text, shown)) { andClose(onText) }
                Line(BubbleIcons.Copy, stringResource(R.string.menu_copy, menu.number)) {
                    andClose {
                        val clip = ClipData.newPlainText(name ?: menu.number, menu.number)
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
                    }
                }
                Line(BubbleIcons.Ringtone, stringResource(R.string.menu_look, shown)) { andClose(onLook) }
                menu.call?.let { call -> Line(BubbleIcons.Delete, stringResource(R.string.menu_delete)) { andClose { onDelete(call) } } }
                Line(BubbleIcons.Block, stringResource(R.string.menu_block), BubbleColors.Missed) { asking = true }
            }
        }
    }
    if (asking) {
        BlockDialog(onDismiss = { asking = false }) {
            asking = false
            andClose(onBlock)
        }
    }
}

/** One wide button for one SIM; side by side for two, the first dark, as in Calls. */
@Composable
private fun CallButtons(
    sims: List<Sim>,
    onCall: (Sim?) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp)) {
        if (sims.size < 2) {
            PillButton(
                stringResource(R.string.menu_call),
                { onCall(sims.firstOrNull()) },
                BubbleColors.Ink,
                BubbleColors.OnInk,
                Modifier.weight(1f),
                BubbleIcons.Call,
                height = 52.dp,
            )
        } else {
            sims.take(2).forEachIndexed { i, sim ->
                val first = i == 0
                PillButton(
                    stringResource(R.string.menu_call_on, sim.label),
                    { onCall(sim) },
                    if (first) BubbleColors.Ink else BubbleColors.Background,
                    if (first) BubbleColors.OnInk else BubbleColors.TextPrimary,
                    Modifier.weight(1f),
                    BubbleIcons.Sim,
                    height = 52.dp,
                    size = 14.sp,
                    side = 10.dp,
                )
            }
        }
    }
}

@Composable
private fun Line(
    @DrawableRes icon: Int,
    text: String,
    ink: Color = BubbleColors.TextPrimary,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), ink)
        Text(text, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
