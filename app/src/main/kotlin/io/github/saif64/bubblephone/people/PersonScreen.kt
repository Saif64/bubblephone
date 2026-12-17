package io.github.saif64.bubblephone.people

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.call.HeroText
import io.github.saif64.bubblephone.call.PaperInk
import io.github.saif64.bubblephone.call.PaperSoft
import io.github.saif64.bubblephone.call.TickBox
import io.github.saif64.bubblephone.call.paper
import io.github.saif64.bubblephone.call.rememberFitted
import io.github.saif64.bubblephone.calls.CallRow
import io.github.saif64.bubblephone.calls.callDays
import io.github.saif64.bubblephone.calls.kindIcon
import io.github.saif64.bubblephone.calls.whatHappened
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.Group
import io.github.saif64.bubblephone.design.OpenRow
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.dashedPill
import io.github.saif64.bubblephone.design.heroBounds
import io.github.saif64.bubblephone.design.personHeroKey
import io.github.saif64.bubblephone.design.readableOn
import io.github.saif64.bubblephone.design.rememberPhoto
import java.time.Duration
import java.time.YearMonth
import kotlin.math.roundToInt

/** Screen 5: what to bring up next time, and this month's calls. */
@Composable
fun PersonScreen(
    state: PhoneState,
    key: String,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCall: (String) -> Unit,
    onText: (String) -> Unit,
    onAdd: (String) -> Unit,
    onTick: (NextTime) -> Unit,
    onLook: () -> Unit,
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    val contact = state.contact(key)
    val calls = remember(state, key) { state.callsWith(key) }
    val number = contact?.numbers?.first() ?: state.week(key)?.number ?: calls.firstOrNull()?.number ?: key
    val name = state.savedName(key) ?: number
    val ground = avatarColor(name)
    val ink = readableOn(ground)
    val person = state.personKey(key)
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = bottom),
    ) {
        val photoUri = contact?.photoUri ?: contact?.thumbnailUri
        val photo = rememberPhoto(photoUri, HERO_HEIGHT)
        val picked = remember(photo) { photo?.let(::pickColour) }
        val sim = state.simFor(key).takeIf { state.sims.size > 1 }
        val callLabel = sim?.let { stringResource(R.string.person_call_from, it.label) } ?: stringResource(R.string.keypad_call)
        if (photo != null) {
            PhotoHero(
                photo,
                name,
                habit(calls, state.now, phrases),
                top,
                contact != null,
                onBack,
                onEdit,
                Modifier.heroBounds(personHeroKey(key)),
            )
            val callGround = picked?.color ?: ground
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        callLabel,
                        { onCall(number) },
                        callGround,
                        readableOn(callGround),
                        Modifier.weight(1f),
                        BubbleIcons.Call,
                        height = 54.dp,
                        size = 16.sp,
                    )
                    PillButton(
                        stringResource(R.string.call_text),
                        { onText(number) },
                        Color.White,
                        BubbleColors.OnLime,
                        Modifier.width(104.dp),
                        icon = BubbleIcons.Text,
                        height = 54.dp,
                        size = 16.sp,
                        border = Color(0xFFDCDAD2),
                    )
                }
                if (picked != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).background(picked.color, CircleShape))
                        Text(
                            stringResource(R.string.person_colour_from, stringResource(picked.name), name),
                            color = Color(0xFF4A4945),
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        } else {
            // The coloured page grows out of the coloured circle you tapped (design/Hero.kt).
            Column(
                Modifier
                    .heroBounds(personHeroKey(key))
                    .fillMaxWidth()
                    .background(ground, RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .padding(start = 16.dp, end = 16.dp, top = top, bottom = 20.dp),
            ) {
                val glass = Color.White.copy(alpha = 0.34f)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    RoundButton(BubbleIcons.Back, stringResource(R.string.back), onBack, glass, ink, iconSize = 22.dp)
                    RoundButton(
                        if (contact == null) BubbleIcons.AddPerson else BubbleIcons.Edit,
                        stringResource(if (contact == null) R.string.person_add else R.string.person_edit),
                        onEdit,
                        glass,
                        ink,
                    )
                }
                BoxWithConstraints(Modifier.padding(top = 8.dp, bottom = 2.dp).semantics { heading() }) {
                    val fitted = rememberFitted(name, maxWidth, 100.dp)
                    Column { for (line in fitted.lines) HeroText(line, fitted, ink) }
                }
                Text(habit(calls, state.now, phrases), Modifier.padding(bottom = 16.dp), color = ink, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        callLabel,
                        { onCall(number) },
                        BubbleColors.OnLime,
                        Color.White,
                        Modifier.weight(1f),
                        BubbleIcons.Call,
                        height = 54.dp,
                        size = 16.sp,
                    )
                    PillButton(
                        stringResource(R.string.call_text),
                        { onText(number) },
                        Color.White,
                        BubbleColors.OnLime,
                        icon = BubbleIcons.Text,
                        height = 54.dp,
                        size = 16.sp,
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = if (photo != null) 20.dp else 16.dp).padding(top = if (photo != null) 16.dp else 20.dp)) {
            NextTimeCard(state.kept.nextTimes.filter { it.person == person }, onAdd, onTick, flat = photo != null)
            Month(state, name, calls, picked?.color ?: ground, phrases)
            val mine = remember(state.kept.notes, calls) { state.kept.notes.firstOrNull { it.person == person } }
            if (mine != null) LatestNote(mine.text, phrases.noteFrom(mine.callAt, state.now))
            if (contact != null) {
                Spacer(Modifier.height(20.dp))
                Group { OpenRow(stringResource(R.string.look_title, name), onLook, icon = BubbleIcons.Ringtone, height = 54.dp) }
            }
        }
    }
}

/** "You talk about twice a week, for 20 minutes", from the last four weeks. */
@Composable
private fun habit(
    calls: List<PastCall>,
    now: Long,
    phrases: Phrases,
): String {
    val recent = calls.filter { it.talked && it.at > now - Duration.ofDays(28).toMillis() }
    if (recent.isEmpty()) {
        val last = calls.firstOrNull { it.talked } ?: return stringResource(R.string.person_never)
        return phrases.talked(last.at, now) + "."
    }
    val average = recent.sumOf { it.minutes } / recent.size
    // Since the oldest of them, so two weeks of calls aren't spread over four.
    val weeks = ((now - recent.last().at) / Duration.ofDays(7).toMillis().toFloat()).coerceAtLeast(1f)
    val weekly = recent.size / weeks >= 1f
    val times = if (weekly) (recent.size / weeks).roundToInt() else recent.size
    val often =
        when (times) {
            1 -> stringResource(R.string.rate_once)
            2 -> stringResource(R.string.rate_twice)
            else -> stringResource(R.string.rate_times, times)
        }
    return stringResource(
        if (weekly) R.string.person_weekly else R.string.person_monthly,
        often,
        pluralStringResource(R.plurals.minutes_long, average, average),
    )
}

@Composable
private fun NextTimeCard(
    items: List<NextTime>,
    onAdd: (String) -> Unit,
    onTick: (NextTime) -> Unit,
    flat: Boolean = false,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (flat) Modifier.flatPaper() else Modifier.rotate(-0.8f).paper())
            .padding(start = if (flat) 18.dp else 16.dp, end = 16.dp, top = if (flat) 16.dp else 14.dp, bottom = 12.dp),
    ) {
        Text(
            stringResource(R.string.person_next_time),
            Modifier.padding(bottom = 6.dp).semantics { heading() },
            color = PaperInk,
            style = BubbleType.headline(if (flat) 20f else 21f, 1.2f),
        )
        for (item in items) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 38.dp).toggleable(item.done, role = Role.Checkbox) { onTick(item) },
                Arrangement.spacedBy(11.dp),
                Alignment.CenterVertically,
            ) {
                TickBox(item.done)
                Text(item.text, Modifier.weight(1f), color = PaperInk, fontSize = 16.sp)
            }
        }
        if (adding) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            val save = {
                if (text.isNotBlank()) onAdd(text)
                text = ""
                adding = false
            }
            BasicTextField(
                text,
                { text = it },
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(vertical = 10.dp)
                    .focusRequester(focus),
                textStyle = LocalTextStyle.current.copy(color = PaperInk, fontSize = 16.sp),
                cursorBrush = SolidColor(PaperInk),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { save() },
            )
        } else {
            Row(
                Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { adding = true },
                Arrangement.spacedBy(9.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(BubbleIcons.Plus), contentDescription = null, Modifier.size(20.dp), PaperSoft)
                Text(stringResource(R.string.person_add_something), color = PaperSoft)
            }
        }
    }
}

/** This month's calls as bars, 7 dp for each minute. */
@Composable
private fun Month(
    state: PhoneState,
    name: String,
    calls: List<PastCall>,
    ground: Color,
    phrases: Phrases,
) {
    val today = phrases.dateOf(state.now)
    val days =
        remember(calls, today) { callDays(calls.filter { YearMonth.from(phrases.dateOf(it.at)) == YearMonth.from(today) }, state.zone) }
    if (days.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 10.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
        Text(
            stringResource(R.string.person_month, phrases.month(today), name),
            Modifier.weight(1f).semantics { heading() },
            color = BubbleColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(phrases.minutes(days.sumOf { d -> d.rows.sumOf { it.call.minutes } }), color = BubbleColors.TextSecondary, fontSize = 13.sp)
    }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (day in days) for (row in day.rows) Bar(row, phrases.shortDay(day.date, state.now), ground, phrases)
    }
}

@Composable
private fun Bar(
    row: CallRow,
    day: String,
    ground: Color,
    phrases: Phrases,
) {
    val call = row.call
    val mine = call.kind == CallKind.Outgoing
    val what = whatHappened(row, phrases)
    val label = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            val ink = if (call.kind == CallKind.Missed) BubbleColors.MissedText else BubbleColors.TextSecondary
            Icon(painterResource(kindIcon(call.kind)), contentDescription = null, Modifier.size(13.dp), ink)
            Text(
                stringResource(R.string.person_day, day, if (call.talked) what else what.replaceFirstChar(Char::lowercase)),
                color = BubbleColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, if (mine) Alignment.End else Alignment.Start), Alignment.CenterVertically) {
        if (mine) label()
        val length = if (call.talked) maxOf(20.dp, 7.dp * call.minutes) else 42.dp
        val drawn =
            when {
                !call.talked -> Modifier.dashedPill(if (mine) BubbleColors.NoAnswer else BubbleColors.Missed)
                mine -> Modifier.background(BubbleColors.Accent, RoundedCornerShape(10.dp))
                else -> Modifier.background(ground, RoundedCornerShape(10.dp))
            }
        Box(Modifier.weight(1f, fill = false).size(length, 20.dp).then(drawn))
        if (!mine) label()
    }
}

@Composable
private fun LatestNote(
    text: String,
    from: String,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .background(BubbleColors.Surface, shape)
            .border(1.dp, BubbleColors.Border, shape)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.padding(top = 1.dp).size(20.dp), BubbleColors.Link)
        Column {
            Text(text, color = BubbleColors.TextPrimary, fontWeight = FontWeight.Bold, lineHeight = 1.4.em)
            Text(
                from,
                color = BubbleColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 1.4.em,
            )
        }
    }
}

private val HERO_HEIGHT = 452.dp

/** The card under a photo page: square-ish and straight, unlike the note pinned to the call screen. */
private fun Modifier.flatPaper(): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return shadow(18.dp, shape, ambientColor = Color(0x14111113), spotColor = Color(0x14111113)).background(Color(0xFFFFFDF6), shape)
}

/** Their photo, big, with their name over it: as in the contact page with a photo. */
@Composable
private fun PhotoHero(
    photo: ImageBitmap,
    name: String,
    habit: String,
    top: Dp,
    saved: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The photo grows out of the small one you tapped (design/Hero.kt).
    Box(
        modifier
            .fillMaxWidth()
            .height(HERO_HEIGHT)
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Color(0xFFB8D6E4)),
    ) {
        Image(
            photo,
            contentDescription = stringResource(R.string.person_photo, name),
            Modifier.fillMaxSize(),
            alignment = BiasAlignment(0f, -0.64f),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x59111113),
                    0.24f to Color(0x00111113),
                    0.46f to Color(0x00111113),
                    1f to Color(0xD1111113),
                ),
            ),
        )
        val glass = Color.White.copy(alpha = 0.88f)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = top + 8.dp), Arrangement.SpaceBetween) {
            RoundButton(BubbleIcons.Back, stringResource(R.string.back), onBack, glass, BubbleColors.OnLime, size = 44.dp, iconSize = 22.dp)
            PillButton(
                stringResource(if (saved) R.string.person_edit_short else R.string.person_add),
                onEdit,
                glass,
                BubbleColors.OnLime,
                icon = if (saved) BubbleIcons.Camera else BubbleIcons.AddPerson,
                height = 44.dp,
                size = 14.sp,
                side = 16.dp,
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 20.dp, bottom = 22.dp)) {
            BoxWithConstraints(Modifier.semantics { heading() }) {
                val fitted = rememberFitted(name, maxWidth, 72.dp)
                Column { for (line in fitted.lines) HeroText(line, fitted, Color.White) }
            }
            Text(habit, Modifier.padding(top = 8.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** The colour the call button takes from a photo, and its name for the line under it. */
data class PickedColour(
    val color: Color,
    @StringRes val name: Int,
)

/**
 * The strongest colour in a photo: the hue that covers the most of it, among pixels that are neither grey nor
 * near black or white, darkened until white text reads on it. Null for a photo without one, such as black and white.
 */
fun pickColour(photo: ImageBitmap): PickedColour? {
    val steps = 24
    val pixels = photo.toPixelMap()
    val weight = FloatArray(HUES)
    val sums = Array(HUES) { FloatArray(3) }
    val hsv = FloatArray(3)
    for (i in 0 until steps) {
        for (j in 0 until steps) {
            val c = pixels[i * (photo.width - 1) / (steps - 1), j * (photo.height - 1) / (steps - 1)]
            android.graphics.Color.colorToHSV(c.toArgb(), hsv)
            if (hsv[1] < 0.35f || hsv[2] < 0.25f || hsv[2] > 0.97f) continue
            val bucket = (hsv[0] / (360f / HUES)).toInt().coerceIn(0, HUES - 1)
            val w = hsv[1] * hsv[2]
            weight[bucket] += w
            sums[bucket][0] += c.red * w
            sums[bucket][1] += c.green * w
            sums[bucket][2] += c.blue * w
        }
    }
    val best = weight.indices.maxBy { weight[it] }
    if (weight[best] < steps * steps * 0.02f) return null
    val w = weight[best]
    var color = Color(sums[best][0] / w, sums[best][1] / w, sums[best][2] / w)
    // White text needs a dark enough ground: about 4.5 to 1.
    while (color.luminance() > 0.18f) color = lerp(color, Color.Black, 0.12f)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    // Never pink: a pink photo gives purple instead.
    if (hsv[0] >= PINK_FROM && hsv[0] < PINK_TO) {
        hsv[0] = PURPLE
        color = Color(android.graphics.Color.HSVToColor(hsv))
    }
    return PickedColour(color, hueName(hsv[0]))
}

private const val HUES = 12
private const val PINK_FROM = 290f
private const val PINK_TO = 345f
private const val PURPLE = 265f

@StringRes
private fun hueName(hue: Float): Int =
    when {
        hue < 15f || hue >= 345f -> R.string.colour_red
        hue < 40f -> R.string.colour_orange
        hue < 65f -> R.string.colour_yellow
        hue < 160f -> R.string.colour_green
        hue < 195f -> R.string.colour_teal
        hue < 255f -> R.string.colour_blue
        else -> R.string.colour_purple
    }
