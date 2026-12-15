package io.github.saif64.bubblephone.welcome

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.PrimaryButton

/** Shown until bubblePhone is the phone app. [blocked] once a request came back without the role: then a card says why. */
@Composable
fun WelcomeScreen(
    blocked: Boolean,
    onSetDefault: () -> Unit,
    onOpenAppInfo: () -> Unit,
) = Page(
    top = {
        Text(
            stringResource(R.string.app_name),
            Modifier.semantics { heading() },
            style = BubbleType.headline(52f),
            color = BubbleColors.Headline,
        )
        Text(stringResource(R.string.welcome_tagline), fontSize = 16.sp, color = BubbleColors.TextSecondary)
        Promise(BubbleIcons.Lock, R.string.welcome_promise_offline)
        Promise(BubbleIcons.People, R.string.welcome_promise_contacts)
        Promise(BubbleIcons.Undo, R.string.welcome_promise_back)
    },
    bottom = {
        if (blocked) BlockedHelp(onOpenAppInfo)
        PrimaryButton(stringResource(R.string.welcome_set_default), onSetDefault)
        Text(
            stringResource(R.string.welcome_footnote),
            Modifier.fillMaxWidth(),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            color = BubbleColors.TextSecondary,
        )
    },
)

/** Android 14 and up can keep calls off a locked screen. This asks for that setting. */
@Composable
fun FullScreenCallsScreen(onOpenSetting: () -> Unit) = SettingScreen(R.string.full_screen_title, R.string.full_screen_body, onOpenSetting)

/** The banner and the pill draw over other apps. Calls work without them. */
@Composable
fun OverlayScreen(
    onOpenSetting: () -> Unit,
    onSkip: () -> Unit,
) = SettingScreen(R.string.overlay_title, R.string.overlay_body, onOpenSetting, onSkip)

@Composable
private fun SettingScreen(
    @StringRes title: Int,
    @StringRes body: Int,
    onOpenSetting: () -> Unit,
    onSkip: (() -> Unit)? = null,
) = Page(
    top = {
        Text(
            stringResource(title),
            Modifier.semantics { heading() },
            style = BubbleType.headline(35f),
            color = BubbleColors.Headline,
        )
        Text(stringResource(body), color = BubbleColors.TextSecondary)
    },
    bottom = {
        PrimaryButton(stringResource(R.string.full_screen_action), onOpenSetting)
        onSkip?.let {
            PrimaryButton(stringResource(R.string.not_now), it, color = BubbleColors.Surface, textColor = BubbleColors.TextPrimary)
        }
    },
)

/** Scrolls only when large text makes it taller than the screen, so the button is never clipped. */
@Composable
private fun Page(
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(BubbleColors.Background).safeDrawingPadding()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 16.dp, vertical = 34.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.padding(top = 40.dp, bottom = 24.dp), Arrangement.spacedBy(18.dp), content = top)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = bottom)
        }
    }
}

@Composable
private fun Promise(
    @DrawableRes icon: Int,
    @StringRes text: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = BubbleColors.Accent)
        Text(stringResource(text), color = BubbleColors.TextPrimary)
    }
}

/** Android's restricted settings, step by step, with a way straight to the switch. */
@Composable
private fun BlockedHelp(onOpenAppInfo: () -> Unit) {
    val card = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(BubbleColors.Surface, card)
            .border(1.dp, BubbleColors.Border, card)
            .padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.welcome_blocked_title),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = BubbleColors.TextPrimary,
        )
        Text(stringResource(R.string.welcome_blocked_body), fontSize = 14.sp, color = BubbleColors.TextSecondary)
        listOf(R.string.welcome_blocked_step1, R.string.welcome_blocked_step2, R.string.welcome_blocked_step3).forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i + 1}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BubbleColors.Accent)
                Text(stringResource(step), fontSize = 14.sp, color = BubbleColors.TextPrimary)
            }
        }
        PrimaryButton(
            stringResource(R.string.welcome_open_app_info),
            onOpenAppInfo,
            color = BubbleColors.Background,
            textColor = BubbleColors.TextPrimary,
        )
    }
}
