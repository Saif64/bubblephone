package io.github.saif64.bubblephone.card

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.phone.Sim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Your card, read from and kept on this phone. Changes are kept a moment after you stop typing. */
@Composable
fun MyCardRoute(
    sims: List<Sim>,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onScan: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { MyCardStore(context) }
    val scope = rememberCoroutineScope()
    var card by remember { mutableStateOf<MyCard?>(null) }
    LaunchedEffect(sims) { card = withContext(Dispatchers.IO) { store.read(sims) } }
    LaunchedEffect(card) {
        val now = card ?: return@LaunchedEffect
        delay(KEEP_AFTER_MS)
        withContext(Dispatchers.IO) { store.save(now) }
    }
    val title = stringResource(R.string.card_share_title)
    val shown = card ?: return
    MyCardScreen(
        card = shown,
        sims = sims,
        top = top,
        bottom = bottom,
        onBack = onBack,
        onChange = { card = it },
        onShare = {
            scope.launch {
                val share = withContext(Dispatchers.IO) { shareCardIntent(context, shown.inCode(sims), title) }
                context.startActivity(share)
            }
        },
        onScan = onScan,
    )
}

private const val KEEP_AFTER_MS = 400L
