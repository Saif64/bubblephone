package io.github.saif64.bubblephone.look

import android.media.RingtoneManager
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.cityOf
import io.github.saif64.bubblephone.call.Ask
import io.github.saif64.bubblephone.call.CallColors
import io.github.saif64.bubblephone.call.CallPalette
import io.github.saif64.bubblephone.call.Field
import io.github.saif64.bubblephone.call.PhotoShape
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.design.AnswerGreen
import io.github.saif64.bubblephone.design.BackButton
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.Group
import io.github.saif64.bubblephone.design.GroupTitle
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.Line
import io.github.saif64.bubblephone.design.OpenRow
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.SwitchRow
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.readableOn
import io.github.saif64.bubblephone.design.tintedBy
import io.github.saif64.bubblephone.phone.Sim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** Screen 14: how one person rings. */
@Composable
fun LookScreen(
    name: String,
    look: Look,
    photo: ImageBitmap?,
    sims: List<Sim>,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onChange: (Look) -> Unit,
    onChangePhoto: () -> Unit,
    onPickRingtone: () -> Unit,
) {
    var tapping by rememberSaveable { mutableStateOf(false) }
    var placing by rememberSaveable { mutableStateOf(false) }
    val palette = CallPalette.entries.find { it.name == look.palette }
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BackButton(stringResource(R.string.back), onBack)
            PillButton(
                stringResource(R.string.look_photo_change),
                onChangePhoto,
                BubbleColors.Surface,
                BubbleColors.TextPrimary,
                icon = BubbleIcons.Photo,
                height = 46.dp,
                border = BubbleColors.Border,
            )
        }
        Headline(
            AnnotatedString(stringResource(R.string.look_title, name)),
            38f,
            Modifier.padding(top = 14.dp, bottom = 10.dp).semantics { heading() },
            BubbleColors.TextPrimary,
            line = 1f,
        )
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            val colors = (palette ?: CallPalette.Ocean).colors
            Preview(
                stringResource(R.string.look_photo),
                !look.nameOnly,
                { onChange(look.copy(nameOnly = false)) },
            ) { MiniCall(name, colors, photo) }
            Preview(
                stringResource(R.string.look_name),
                look.nameOnly,
                { onChange(look.copy(nameOnly = true)) },
            ) { MiniCall(name, colors, null) }
        }
        Text(
            stringResource(R.string.look_colour),
            Modifier.padding(start = 2.dp, end = 2.dp, top = 16.dp, bottom = 9.dp),
            color = BubbleColors.TextSecondary,
            fontSize = 14.sp,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) {
            Shuffle(palette == null) { onChange(look.copy(palette = null)) }
            for (choice in SwatchOrder) {
                Swatch(choice.name, choice.colors.ground, choice == palette) { onChange(look.copy(palette = choice.name)) }
            }
        }
        GroupTitle(stringResource(R.string.look_only_for, name))
        Group {
            OpenRow(
                stringResource(R.string.look_ringtone),
                onPickRingtone,
                icon = BubbleIcons.Ringtone,
                value = ringtoneTitle(look.ringtone),
                height = 54.dp,
            )
            Line()
            OpenRow(stringResource(R.string.look_buzz), { tapping = true }, stringResource(R.string.look_buzz_body), BubbleIcons.Buzz) {
                if (look.buzz == null) {
                    Text(stringResource(R.string.look_same), color = BubbleColors.TextSecondary, fontSize = 14.sp)
                } else {
                    Rhythm(look.buzz.split(',').mapNotNull(String::toLongOrNull), BubbleColors.TextPrimary)
                }
            }
            Line()
            SwitchRow(
                stringResource(R.string.look_silent),
                look.evenOnSilent,
                { onChange(look.copy(evenOnSilent = it)) },
                icon = BubbleIcons.Speaker,
                height = 54.dp,
            )
            if (sims.size > 1) {
                Line()
                val sim = sims.find { it.handle.id == look.simId }
                // Each tap goes to the next: as you last did, then each SIM.
                OpenRow(
                    stringResource(R.string.look_call_from),
                    { onChange(look.copy(simId = sims.getOrNull(sims.indexOf(sim) + 1)?.handle?.id)) },
                    icon = BubbleIcons.Sim,
                    value = sim?.label ?: stringResource(R.string.look_last_used),
                    height = 54.dp,
                )
            }
            Line()
            OpenRow(
                stringResource(R.string.look_lives),
                { placing = true },
                stringResource(R.string.look_lives_body),
                BubbleIcons.Place,
                look.zone?.let(::cityOf) ?: stringResource(R.string.look_not_set),
            )
        }
    }
    if (tapping) {
        BuzzDialog({ tapping = false }) {
            onChange(look.copy(buzz = it))
            tapping = false
        }
    }
    if (placing) {
        PlaceDialog({ placing = false }) {
            onChange(look.copy(zone = it))
            placing = false
        }
    }
}

@Composable
private fun Preview(
    label: String,
    chosen: Boolean,
    onChoose: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.clip(RoundedCornerShape(30.dp)).selectable(chosen, role = Role.RadioButton, onClick = onChoose),
        Arrangement.spacedBy(2.dp),
        Alignment.CenterHorizontally,
    ) {
        val ring = if (chosen) Modifier.border(3.dp, BubbleColors.TextPrimary, RoundedCornerShape(30.dp)) else Modifier
        Box(ring.padding(6.dp)) { content() }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (chosen) Icon(painterResource(BubbleIcons.Check), contentDescription = null, Modifier.size(17.dp), BubbleColors.TextPrimary)
            Text(label, color = BubbleColors.TextPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

/** A ringing screen, small: the same glass and tint as the real one. */
@Composable
private fun MiniCall(
    name: String,
    colors: CallColors,
    photo: ImageBitmap?,
) {
    val g = glassColors.tintedBy(colors.ground, colors.echoes.lastOrNull() ?: colors.ground, stranger = false)
    Box(Modifier.size(118.dp, 176.dp).clip(RoundedCornerShape(24.dp)).aurora(g)) {
        if (photo != null) {
            Image(photo, contentDescription = null, Modifier.fillMaxWidth().height(104.dp), contentScale = ContentScale.Crop)
            Box(
                Modifier.fillMaxWidth().height(104.dp).background(
                    Brush.verticalGradient(0.5f to Color.Transparent, 1f to g.ground),
                ),
            )
        } else {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .size(56.dp)
                    .clip(PhotoShape.Cookie.shape)
                    .background(if (g.light) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f)),
                Alignment.Center,
            ) {
                Text(name.take(1).uppercase(), color = g.text, style = BubbleType.headline(26f))
            }
        }
        Text(
            name.substringBefore(' '),
            Modifier.align(Alignment.BottomStart).padding(start = 11.dp, end = 11.dp, bottom = 44.dp),
            color = g.text,
            style = BubbleType.headline(19f),
            maxLines = 1,
        )
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            Arrangement.SpaceBetween,
        ) {
            Box(Modifier.size(22.dp).background(EndRed, CircleShape))
            Box(Modifier.size(22.dp).background(AnswerGreen, PhotoShape.Cookie.shape))
        }
    }
}

@Composable
private fun Shuffle(
    chosen: Boolean,
    onChoose: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val ground = if (chosen) BubbleColors.TextPrimary else BubbleColors.Surface
    val ink = if (chosen) BubbleColors.Background else BubbleColors.TextPrimary
    Row(
        Modifier
            .clip(shape)
            .background(ground)
            .border(1.dp, if (chosen) ground else BubbleColors.Border, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose)
            .heightIn(min = 44.dp)
            .padding(start = 12.dp, end = 16.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.Shuffle), contentDescription = null, Modifier.size(19.dp), ink)
        Text(stringResource(R.string.look_shuffle), color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Swatch(
    name: String,
    ground: Color,
    chosen: Boolean,
    onChoose: () -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(ground)
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose)
            .semantics { contentDescription = name },
        Alignment.Center,
    ) {
        if (chosen) Icon(painterResource(BubbleIcons.Check), contentDescription = null, Modifier.size(20.dp), readableOn(ground))
    }
}

/** Long and short buzzes, drawn as pills and dots. */
@Composable
private fun Rhythm(
    pattern: List<Long>,
    color: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (length in pattern.filterIndexed { i, _ -> i % 2 == 0 }.take(MOST_BUZZES)) {
            Box(Modifier.size(if (length >= LONG_BUZZ_MS) 34.dp else 12.dp, 12.dp).background(color, RoundedCornerShape(6.dp)))
        }
    }
}

@Composable
private fun BuzzDialog(
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    // Buzz and pause lengths in turn.
    val pattern = remember { mutableStateListOf<Long>() }
    var lifted by remember { mutableStateOf(0L) }
    Ask(stringResource(R.string.look_buzz), onDismiss) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(BubbleColors.Background, RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        if (pattern.size >= MOST_BUZZES * 2 - 1) return@detectTapGestures
                        val down = SystemClock.elapsedRealtime()
                        tryAwaitRelease()
                        val up = SystemClock.elapsedRealtime()
                        if (pattern.isNotEmpty()) pattern += (down - lifted).coerceIn(60, 1500)
                        pattern += (up - down).coerceIn(60, 1500)
                        lifted = up
                    })
                },
            Alignment.Center,
        ) {
            if (pattern.isEmpty()) {
                Text(stringResource(R.string.look_tap_here), color = BubbleColors.TextSecondary)
            } else {
                Rhythm(pattern, BubbleColors.TextPrimary)
            }
        }
        PillButton(
            stringResource(R.string.save),
            { if (pattern.isNotEmpty()) onSave(pattern.joinToString(",")) },
            BubbleColors.Accent,
            BubbleColors.OnAccent,
            Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                stringResource(R.string.look_again),
                { pattern.clear() },
                Color.Transparent,
                BubbleColors.TextPrimary,
                Modifier.weight(1f),
            )
            PillButton(
                stringResource(R.string.look_same),
                { onSave(null) },
                Color.Transparent,
                BubbleColors.TextPrimary,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PlaceDialog(
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val places = remember { ZoneId.getAvailableZoneIds().filter { it.substringBefore('/') in Regions }.sortedBy(::cityOf) }
    val found = remember(query) { places.filter { cityOf(it).contains(query.trim(), ignoreCase = true) } }
    Ask(stringResource(R.string.look_lives), onDismiss) {
        val field = RoundedCornerShape(16.dp)
        Field(
            query,
            stringResource(R.string.look_place_hint),
            Modifier.fillMaxWidth().background(BubbleColors.Background, field).padding(horizontal = 14.dp, vertical = 12.dp),
            onDone = {},
        ) { query = it }
        LazyColumn(Modifier.heightIn(max = 280.dp)) {
            if (query.isBlank()) item { Place(stringResource(R.string.look_not_set)) { onSave(null) } }
            items(found, key = { it }) { zone -> Place(cityOf(zone)) { onSave(zone) } }
        }
    }
}

@Composable
private fun Place(
    name: String,
    onChoose: () -> Unit,
) = Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onChoose), Alignment.CenterStart) {
    Text(name, color = BubbleColors.TextPrimary, fontSize = 16.sp, lineHeight = 1.3.em)
}

@Composable
private fun ringtoneTitle(uri: String?): String {
    val context = LocalContext.current
    val same = stringResource(R.string.look_same)
    val title by produceState(same, uri) {
        value =
            if (uri == null) {
                same
            } else {
                withContext(Dispatchers.IO) {
                    runCatching { RingtoneManager.getRingtone(context, uri.toUri())?.getTitle(context) }.getOrNull()
                } ?: same
            }
    }
    return title
}

private val SwatchOrder =
    listOf(
        CallPalette.Ocean,
        CallPalette.Violet,
        CallPalette.Mint,
        CallPalette.Sky,
        CallPalette.Forest,
        CallPalette.Amber,
    )
private const val MOST_BUZZES = 6
private const val LONG_BUZZ_MS = 220L
private val Regions = setOf("Africa", "America", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific")
