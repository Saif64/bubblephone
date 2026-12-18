package io.github.saif64.bubblephone.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.Ask
import io.github.saif64.bubblephone.call.Field
import io.github.saif64.bubblephone.design.BackButton
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.Chip
import io.github.saif64.bubblephone.design.Group
import io.github.saif64.bubblephone.design.GroupTitle
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.Line
import io.github.saif64.bubblephone.design.OpenRow
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.SwitchRow
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.design.TickRow
import io.github.saif64.bubblephone.ring.StrangerLog

/** Screen 15. Short on purpose. */
@Composable
fun SettingsScreen(
    settings: Settings,
    minutesLeft: String,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onChange: (Settings.() -> Settings) -> Unit,
    onStrangers: () -> Unit,
    onMinutes: () -> Unit,
    onPrivacy: () -> Unit,
    onForgetKeys: () -> Unit = {},
    /** Whether ringing calls may show through Do Not Disturb. Null hides the row. */
    dndThrough: Boolean? = null,
    onDnd: () -> Unit = {},
    onMyCard: () -> Unit = {},
    onScanCard: () -> Unit = {},
) {
    var forgot by rememberSaveable { mutableStateOf(false) }
    var replies by rememberSaveable { mutableStateOf(false) }
    var theme by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(stringResource(R.string.back), onBack)
            Headline(
                AnnotatedString(stringResource(R.string.settings)),
                34f,
                Modifier.semantics { heading() },
                BubbleColors.TextPrimary,
                line = 1f,
            )
        }
        GroupTitle(stringResource(R.string.card_group))
        Group {
            OpenRow(stringResource(R.string.card_mine), onMyCard, stringResource(R.string.card_mine_body), BubbleIcons.QrCode)
            Line()
            OpenRow(stringResource(R.string.card_scan), onScanCard, stringResource(R.string.card_scan_body), BubbleIcons.Scan)
        }
        GroupTitle(stringResource(R.string.settings_ring))
        Group {
            SwitchRow(stringResource(R.string.settings_soft), settings.softStart, { onChange { copy(softStart = it) } })
            Line()
            SwitchRow(stringResource(R.string.settings_flip), settings.flipToHush, { onChange { copy(flipToHush = it) } })
            Line()
            SwitchRow(
                stringResource(R.string.settings_twice),
                settings.twiceRingsLoud,
                { onChange { copy(twiceRingsLoud = it) } },
                stringResource(R.string.settings_twice_body),
            )
            Line()
            SwitchRow(stringResource(R.string.settings_say), settings.sayName, { onChange { copy(sayName = it) } })
            if (dndThrough != null) {
                Line()
                OpenRow(
                    stringResource(R.string.settings_dnd),
                    onDnd,
                    stringResource(if (dndThrough) R.string.settings_dnd_on else R.string.settings_dnd_off),
                    BubbleIcons.DoNotDisturb,
                    stringResource(if (dndThrough) R.string.settings_dnd_value_on else R.string.settings_dnd_value_off),
                )
            }
        }
        GroupTitle(stringResource(R.string.settings_calls))
        Group {
            OpenRow(stringResource(R.string.filter_strangers), onStrangers, stringResource(settings.strangers.title), BubbleIcons.Strangers)
            Line()
            OpenRow(stringResource(R.string.settings_minutes), onMinutes, minutesLeft, BubbleIcons.Minutes)
            Line()
            val count = settings.replies?.size ?: stringArrayResource(R.array.replies).size
            OpenRow(stringResource(R.string.settings_replies), { replies = true }, icon = BubbleIcons.Text, value = "$count")
            Line()
            SwitchRow(
                stringResource(R.string.settings_widgets),
                settings.widgets,
                { onChange { copy(widgets = it) } },
                stringResource(R.string.settings_widgets_body),
                BubbleIcons.Home,
            )
        }
        GroupTitle(stringResource(R.string.settings_privacy))
        Group {
            SwitchRow(
                stringResource(R.string.settings_photos),
                settings.photos,
                { onChange { copy(photos = it) } },
                icon = BubbleIcons.Photo,
            )
            Line()
            SwitchRow(
                stringResource(R.string.settings_hide),
                settings.hideNames,
                { onChange { copy(hideNames = it) } },
                icon = BubbleIcons.Lock,
            )
            Line()
            SwitchRow(
                stringResource(R.string.settings_keys),
                settings.keepKeys,
                { on ->
                    onChange { copy(keepKeys = on) }
                    if (!on) onForgetKeys()
                },
                stringResource(R.string.settings_keys_body),
                BubbleIcons.Keypad,
            )
            if (settings.keepKeys) {
                Line()
                OpenRow(
                    stringResource(if (forgot) R.string.settings_keys_forgotten else R.string.settings_keys_forget),
                    {
                        onForgetKeys()
                        forgot = true
                    },
                    icon = BubbleIcons.Erase,
                )
            }
            Line()
            OpenRow(
                stringResource(R.string.settings_theme),
                { theme = true },
                icon = BubbleIcons.Colours,
                value = stringResource(settings.theme.title),
            )
        }
        Text(
            stringResource(R.string.settings_offline),
            Modifier.padding(start = 2.dp, end = 2.dp, top = 14.dp),
            color = BubbleColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 1.45.em,
        )
        Text(
            stringResource(R.string.settings_policy),
            Modifier.clickable(role = Role.Button, onClick = onPrivacy).padding(horizontal = 2.dp, vertical = 14.dp),
            color = BubbleColors.Link,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    if (replies) {
        RepliesDialog(settings.replies ?: stringArrayResource(R.array.replies).toList(), {
            replies = false
        }) { onChange { copy(replies = it) } }
    }
    if (theme) {
        Ask(stringResource(R.string.settings_theme), { theme = false }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (mode in listOf(ThemeMode.Auto, ThemeMode.Day, ThemeMode.Night)) {
                    Chip(stringResource(mode.title), mode == settings.theme, { onChange { copy(theme = mode) } })
                }
            }
            Text(stringResource(R.string.settings_theme_body), color = BubbleColors.TextSecondary, fontSize = 14.sp)
        }
    }
}

private val ThemeMode.title: Int
    get() =
        when (this) {
            ThemeMode.Auto -> R.string.theme_auto
            ThemeMode.Day -> R.string.theme_day
            ThemeMode.Night -> R.string.theme_night
        }

private val StrangerMode.title: Int
    get() =
        when (this) {
            StrangerMode.Ring -> R.string.strangers_ring
            StrangerMode.Expected -> R.string.strangers_expected
            StrangerMode.Quiet -> R.string.strangers_quiet
        }

private val StrangerMode.body: Int
    get() =
        when (this) {
            StrangerMode.Ring -> R.string.strangers_ring_body
            StrangerMode.Expected -> R.string.strangers_expected_body
            StrangerMode.Quiet -> R.string.strangers_quiet_body
        }

@Composable
private fun RepliesDialog(
    replies: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val texts = remember { mutableStateListOf(*Array(MOST_REPLIES) { replies.getOrElse(it) { "" } }) }
    Ask(stringResource(R.string.settings_replies), onDismiss) {
        for (i in texts.indices) {
            val field = RoundedCornerShape(16.dp)
            Field(
                texts[i],
                stringResource(R.string.settings_reply_hint),
                Modifier.fillMaxWidth().background(BubbleColors.Background, field).padding(horizontal = 14.dp, vertical = 12.dp),
                onDone = {},
            ) { texts[i] = it.replace("\n", " ") }
        }
        PillButton(
            stringResource(R.string.save),
            {
                onSave(texts.map(String::trim).filter(String::isNotEmpty))
                onDismiss()
            },
            BubbleColors.Accent,
            BubbleColors.OnAccent,
            Modifier.fillMaxWidth(),
        )
    }
}

private const val MOST_REPLIES = 4

/** Screen 16. */
@Composable
fun StrangersScreen(
    settings: Settings,
    week: StrangerLog.Week,
    canReadTexts: Boolean,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onChange: (Settings.() -> Settings) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
    ) {
        BackButton(stringResource(R.string.back), onBack)
        Headline(
            AnnotatedString(stringResource(R.string.strangers_title)),
            38f,
            Modifier.padding(top = 12.dp, bottom = 14.dp).semantics { heading() },
            BubbleColors.TextPrimary,
            line = 1.02f,
        )
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
            for (mode in StrangerMode.entries) Mode(mode, mode == settings.strangers) { onChange { copy(strangers = mode) } }
        }
        if (settings.strangers == StrangerMode.Expected) {
            GroupTitle(stringResource(R.string.strangers_i_expect))
            Group {
                Expect.entries.forEachIndexed { i, reason ->
                    if (i > 0) Line()
                    val (title, body, icon) =
                        when (reason) {
                            Expect.Texts -> {
                                Triple(
                                    R.string.expect_texts,
                                    if (canReadTexts) R.string.expect_texts_body else R.string.expect_texts_off,
                                    BubbleIcons.Parcel,
                                )
                            }

                            Expect.CalledThisWeek -> {
                                Triple(R.string.expect_called, R.string.expect_called_body, BubbleIcons.Outgoing)
                            }

                            Expect.SavedForWeek -> {
                                Triple(R.string.expect_week, R.string.expect_week_body, BubbleIcons.Week)
                            }

                            Expect.TriesTwice -> {
                                Triple(R.string.expect_twice, R.string.expect_twice_body, BubbleIcons.Again)
                            }
                        }
                    TickRow(
                        stringResource(title),
                        reason in settings.expect,
                        { on -> onChange { copy(expect = if (on) expect + reason else expect - reason) } },
                        stringResource(body),
                        icon,
                    )
                }
            }
        }
        if (week.riders + week.quiet > 0) {
            Column(
                Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth()
                    .background(BubbleColors.Lime, RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(
                    stringResource(R.string.strangers_week),
                    color = BubbleColors.OnLime,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val riders = pluralStringResource(R.plurals.strangers_riders, week.riders, week.riders)
                val quiet = pluralStringResource(R.plurals.strangers_not_rung, week.quiet, week.quiet)
                Headline(
                    AnnotatedString(listOfNotNull(riders.takeIf { week.riders > 0 }, quiet.takeIf { week.quiet > 0 }).joinToString(" ")),
                    23f,
                    Modifier.padding(top = 2.dp),
                    BubbleColors.OnLime,
                    line = 1.15f,
                )
            }
        }
    }
}

@Composable
private fun Mode(
    mode: StrangerMode,
    chosen: Boolean,
    onChoose: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val ground = if (chosen) Color(0xFF111113) else BubbleColors.Surface
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ground)
            .border(1.dp, if (chosen) ground else BubbleColors.Border, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(13.dp),
        Alignment.CenterVertically,
    ) {
        val mark =
            if (chosen) {
                Modifier.background(
                    BubbleColors.Lime,
                    CircleShape,
                )
            } else {
                Modifier.border(2.dp, Color(0xFF85858C), CircleShape)
            }
        Box(Modifier.size(26.dp).then(mark), Alignment.Center) {
            if (chosen) Icon(painterResource(BubbleIcons.Check), contentDescription = null, Modifier.size(17.dp), BubbleColors.OnLime)
        }
        Column {
            Text(
                stringResource(mode.title),
                color = if (chosen) Color.White else BubbleColors.TextPrimary,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 1.3.em,
            )
            Text(stringResource(mode.body), color = if (chosen) Color(0xFFD6D6CF) else BubbleColors.TextSecondary, fontSize = 14.sp)
        }
    }
}
