package io.github.saif64.bubblephone.people

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.app.cityOf
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.WeekNumber
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.heroFrom
import io.github.saif64.bubblephone.design.heroPick
import io.github.saif64.bubblephone.design.initialOf
import io.github.saif64.bubblephone.design.personHeroKey
import io.github.saif64.bubblephone.design.readableOn
import io.github.saif64.bubblephone.design.rememberPhoto
import io.github.saif64.bubblephone.design.squashClickable
import java.time.ZoneId

/** Screens 4 and 13: favourites as tiles, numbers saved for a week, then everyone. */
@Composable
fun PeopleScreen(
    state: PhoneState,
    padding: PaddingValues,
    top: @Composable () -> Unit,
    onCall: (String) -> Unit,
    onPerson: (String) -> Unit,
    onNew: () -> Unit,
    onKeep: (WeekNumber) -> Unit,
    onLong: (Contact) -> Unit = {},
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    val (favourites, everyone) = remember(state.contacts) { state.contacts.partition { it.starred } }
    LazyColumn(contentPadding = padding) {
        item(key = "top") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                top()
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        stringResource(if (favourites.isEmpty()) R.string.tab_people else R.string.people_favourites),
                        Modifier.semantics { heading() },
                        color = BubbleColors.TextPrimary,
                        style = BubbleType.headline(40f, 1f).copy(letterSpacing = (-1).sp),
                    )
                    PillButton(
                        stringResource(R.string.people_add),
                        onNew,
                        BubbleColors.Surface,
                        BubbleColors.TextPrimary,
                        icon = BubbleIcons.AddPerson,
                        height = 44.dp,
                        border = BubbleColors.Border,
                    )
                }
                val photos = favourites.any { it.photoUri != null || it.thumbnailUri != null }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (pair in favourites.chunked(2)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (person in pair) {
                                Tile(
                                    person,
                                    detail(state, person, phrases).orEmpty(),
                                    photos,
                                    Modifier.weight(1f),
                                ) { onCall(person.numbers.first()) }
                            }
                            if (pair.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }
                if (state.kept.weeks.isNotEmpty()) {
                    Section(R.string.people_week)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (number in state.kept.weeks) Week(number, phrases, { onPerson(number.person) }) { onKeep(number) }
                    }
                }
                Section(R.string.people_everyone)
                if (state.contacts.isEmpty() && state.loaded) {
                    Text(stringResource(R.string.people_empty), color = BubbleColors.TextSecondary)
                }
            }
        }
        items(everyone, key = { it.id }) { person ->
            Box(Modifier.animateItem()) {
                PersonRow(
                    person.name,
                    detail(state, person, phrases) ?: person.numbers.first(),
                    person.photoUri ?: person.thumbnailUri,
                    onOpen = { onPerson(numberKey(person.numbers.first())) },
                    onCall = { onCall(person.numbers.first()) },
                    onLong = { onLong(person) },
                    hero = numberKey(person.numbers.first()),
                )
            }
        }
    }
}

/** One line about a person: what you promised, where they are, or when you last talked. */
private fun detail(
    state: PhoneState,
    person: Contact,
    phrases: Phrases,
): String? {
    val key = numberKey(person.numbers.first())
    state.reminder(key)?.let { return phrases.callAt(it.at) }
    state.look(key)?.zone?.let { return phrases.placeAndTime(cityOf(it), ZoneId.of(it), state.now) }
    return state.lastTalk(key)?.let { phrases.talked(it.at, state.now) }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(top = 18.dp, bottom = 9.dp).semantics { heading() },
        color = BubbleColors.TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** Wide enough for a photo tile's window on the largest phones, so its photo is decoded sharp. */
private val PHOTO_WINDOW_WIDTH: Dp = 240.dp

@Composable
private fun Tile(
    person: Contact,
    detail: String,
    withPhotos: Boolean,
    modifier: Modifier,
    onCall: () -> Unit,
) {
    val ground = avatarColor(person.name)
    val ink = readableOn(ground)
    val photo = rememberPhoto(person.photoUri ?: person.thumbnailUri, PHOTO_WINDOW_WIDTH)
    if (withPhotos) {
        PhotoTile(person, detail, photo, ground, ink, modifier, onCall)
        return
    }
    Column(
        modifier
            .squashClickable(
                Modifier.clip(RoundedCornerShape(24.dp)).background(ground),
                stringResource(R.string.call_person, person.name),
                onClick = onCall,
            ).heightIn(min = 104.dp)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Headline(AnnotatedString(person.name.substringBefore(' ')), 26f, Modifier.weight(1f), ink, line = 1f, maxLines = 1)
            Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(19.dp), ink)
        }
        Text(
            detail,
            color = ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A favourite with a photo window on top, or their letter on a light tint, as in the favourites mockup. */
@Composable
private fun PhotoTile(
    person: Contact,
    detail: String,
    photo: ImageBitmap?,
    ground: Color,
    ink: Color,
    modifier: Modifier,
    onCall: () -> Unit,
) {
    Column(
        modifier
            .squashClickable(
                Modifier.clip(RoundedCornerShape(28.dp)).background(ground),
                stringResource(R.string.call_person, person.name),
                onClick = onCall,
            ).height(196.dp)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
    ) {
        val window = Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(22.dp))
        if (photo != null) {
            // A contact photo is square and the face sits high in it, so the crop keeps the upper part.
            Image(photo, contentDescription = null, window, alignment = BiasAlignment(0f, -0.5f), contentScale = ContentScale.Crop)
        } else {
            Box(window.background(lerp(ground, Color.White, 0.65f)).clearAndSetSemantics {}, Alignment.Center) {
                Text(initialOf(person.name), color = lerp(ground, Color.Black, 0.25f), style = BubbleType.headline(64f, 1f))
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Headline(AnnotatedString(person.name.substringBefore(' ')), 26f, Modifier, ink, line = 1f, maxLines = 1)
                Text(
                    detail,
                    Modifier.padding(top = 4.dp),
                    color = ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.size(40.dp).background(ink, CircleShape), Alignment.Center) {
                val phone = if (ink == Color.White) ground else Color.White
                Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(18.dp), phone)
            }
        }
    }
}

@Composable
private fun Week(
    number: WeekNumber,
    phrases: Phrases,
    onOpen: () -> Unit,
    onKeep: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BubbleColors.Butter)
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(number.name, color = BubbleColors.OnLime, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.people_forgotten, phrases.weekday(number.until)), color = BubbleColors.OnLime, fontSize = 13.sp)
        }
        PillButton(stringResource(R.string.people_keep), onKeep, Color.Transparent, BubbleColors.OnLime, height = 44.dp, side = 12.dp)
    }
}

/** A name in a list, with a call button of its own. */
@Composable
fun PersonRow(
    name: String,
    detail: String,
    photoUri: String?,
    onOpen: () -> Unit,
    onCall: () -> Unit,
    onLong: (() -> Unit)? = null,
    hero: String? = null,
) {
    val line = BubbleColors.Border
    // With [hero], the key of the page it opens, the picture flies into that page when this row is tapped.
    val pick = "row/$hero"
    Row(
        Modifier
            .then(if (hero != null) Modifier.heroPick(pick) else Modifier)
            .fillMaxWidth()
            .background(BubbleColors.Surface)
            .drawBehind { drawLine(line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .combinedClickable(
                onLongClickLabel = onLong?.let { stringResource(R.string.menu_more, name) },
                onLongClick = onLong,
                onClick = onOpen,
            ).heightIn(min = 60.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Avatar(
            name,
            photoUri,
            44.dp,
            if (hero != null) Modifier.heroFrom(personHeroKey(hero), pick) else Modifier,
            initialSize = 17.sp,
        )
        Column(Modifier.weight(1f)) {
            Text(
                name,
                color = BubbleColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 1.3.em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                color = BubbleColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 1.3.em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RoundButton(
            BubbleIcons.Call,
            stringResource(R.string.call_person, name),
            onCall,
            Color.Transparent,
            BubbleColors.Link,
            size = 44.dp,
        )
    }
}
