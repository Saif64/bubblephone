package io.github.saif64.bubblephone.call

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.home.parseBirthday
import io.github.saif64.bubblephone.text.Clue
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/** Something the phone already knows that is worth seeing while you talk, most useful first (1.4.1). */
sealed interface CallFact {
    /** A delivery text that matches this number. */
    data class Delivery(
        val clue: Clue,
    ) : CallFact

    /** What you meant to bring up with them, and how many more things. */
    data class WantedToSay(
        val text: String,
        val more: Int,
    ) : CallFact

    /** Their birthday from the contact card, today or within the week. */
    data class Birthday(
        val date: LocalDate,
        val daysAway: Int,
        val turns: Int?,
    ) : CallFact

    /** The note you saved with your last call with them. */
    data class LastNote(
        val text: String,
        val at: Long,
    ) : CallFact

    /** How long you talked last time, and when. */
    data class LastCall(
        val call: PastCall,
    ) : CallFact
}

/**
 * What the card can show for a call, most useful first, from what the phone already has: no new permission, nothing
 * guessed. On a locked phone nothing with your own words or a text's sender shows, as the app shows nothing of them
 * there today; [hidden] (names hidden when locked) shows nothing at all.
 */
fun callFacts(
    info: SideInfo,
    birthday: String?,
    locked: Boolean,
    hidden: Boolean,
    today: LocalDate,
): List<CallFact> {
    if (hidden) return emptyList()
    val facts = mutableListOf<CallFact>()
    if (!locked) info.clue?.let { facts += CallFact.Delivery(it) }
    val open = info.nextTimes.filter { !it.done }
    if (!locked && open.isNotEmpty()) facts += CallFact.WantedToSay(open.first().text, open.size - 1)
    birthday?.let(::parseBirthday)?.let { (year, month, day) ->
        val days = (0..7).firstOrNull { today.plusDays(it.toLong()).let { d -> d.monthValue == month && d.dayOfMonth == day } }
        if (days != null) {
            val date = today.plusDays(days.toLong())
            facts += CallFact.Birthday(date, days, year?.let { date.year - it }?.takeIf { it in 1..120 })
        }
    }
    if (!locked) info.lastNote?.takeIf { it.text.isNotBlank() }?.let { facts += CallFact.LastNote(it.text, it.callAt) }
    info.lastTalk?.let { facts += CallFact.LastCall(it) }
    return facts
}

/** One card's words, ready to draw: what the iOS card shows in the same places. */
@Immutable
data class FactCard(
    val icon: Int,
    /** The small line at the top: where it comes from and what it is. */
    val caption: String,
    /** The one large thing. */
    val value: String,
    /** The two ends joined by the dotted line, when the fact has a from and a to. */
    val from: String? = null,
    val to: String? = null,
    /** The small lines under each end, or under the value when there are no ends. */
    val fromDetail: List<String> = emptyList(),
    val toDetail: List<String> = emptyList(),
    /** The same fact in a few words, for the island's black row. */
    val short: String,
)

/** The words for each fact, in the phone's language and its date and time formats. */
@Composable
fun factCards(
    facts: List<CallFact>,
    phrases: Phrases,
    now: Long,
): List<FactCard> =
    facts.map { fact ->
        when (fact) {
            is CallFact.Delivery -> {
                val rider = fact.clue.name
                FactCard(
                    CallIcons.Delivery,
                    stringResource(R.string.fact_delivery_caption),
                    rider ?: stringResource(R.string.fact_delivery_value),
                    from = stringResource(R.string.fact_text),
                    to = stringResource(R.string.fact_this_call),
                    fromDetail = listOf(phrases.time(fact.clue.text.at), fact.clue.text.sender),
                    toDetail = listOf(stringResource(R.string.fact_check)),
                    short = rider?.let { stringResource(R.string.clue_rider, it) } ?: stringResource(R.string.clue_delivery),
                )
            }

            is CallFact.WantedToSay -> {
                FactCard(
                    CallIcons.Note,
                    stringResource(R.string.fact_wanted_caption),
                    fact.text,
                    fromDetail =
                        if (fact.more >
                            0
                        ) {
                            listOf(pluralStringResource(R.plurals.fact_more_to_say, fact.more, fact.more))
                        } else {
                            emptyList()
                        },
                    short = stringResource(R.string.fact_wanted_short),
                )
            }

            is CallFact.Birthday -> {
                val day =
                    when (fact.daysAway) {
                        0 -> {
                            stringResource(R.string.fact_today)
                        }

                        1 -> {
                            stringResource(R.string.fact_tomorrow)
                        }

                        else -> {
                            phrases.weekday(
                                fact.date
                                    .atStartOfDay(ZoneId.systemDefault())
                                    .toInstant()
                                    .toEpochMilli(),
                            )
                        }
                    }
                FactCard(
                    CallIcons.Birthday,
                    stringResource(R.string.fact_birthday_caption),
                    day,
                    fromDetail = listOfNotNull(phrases.fullDay(fact.date), fact.turns?.let { stringResource(R.string.fact_turns, it) }),
                    short = stringResource(R.string.fact_birthday_short, day.lowercase().takeIf { fact.daysAway < 2 } ?: day),
                )
            }

            is CallFact.LastNote -> {
                val day =
                    if (phrases.dateOf(fact.at) ==
                        phrases.dateOf(now)
                    ) {
                        stringResource(R.string.fact_today)
                    } else {
                        NOTE_DAY.format(phrases.dateOf(fact.at))
                    }
                FactCard(CallIcons.Note, stringResource(R.string.fact_note_caption, day), fact.text, short = phrases.noteFrom(fact.at, now))
            }

            is CallFact.LastCall -> {
                val call = fact.call
                FactCard(
                    CallIcons.Answer,
                    stringResource(R.string.fact_last_call_caption),
                    pluralStringResource(R.plurals.minutes_long, call.minutes, call.minutes),
                    from = WEEKDAY.format(phrases.dateOf(call.at)),
                    to = stringResource(R.string.fact_today),
                    fromDetail =
                        listOf(
                            DAY_MONTH.format(phrases.dateOf(call.at)) + " · " + phrases.time(call.at),
                            stringResource(if (call.kind == CallKind.Outgoing) R.string.fact_you_called else R.string.fact_they_called),
                        ),
                    toDetail =
                        listOf(
                            DAY_MONTH.format(phrases.dateOf(now)) + " · " + phrases.time(now),
                            stringResource(R.string.fact_this_call),
                        ),
                    short = phrases.lastTalk(call, now),
                )
            }
        }
    }

/**
 * The information card, as on iOS 27 (1.4.1, from the owner's picture): frosted so it reads over the person, a small
 * caption, one large value, a round button at the top right that opens the notes for this call, and, when the fact has
 * two ends, both joined by a dotted line with small details under each. More than one fact: swipe between them.
 */
@Composable
internal fun InfoCard(
    cards: List<FactCard>,
    g: GlassColors,
    onWrite: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val cardW = maxWidth
        val cardH = maxHeight
        val shape = RoundedCornerShape(cardW * CORNER)
        Box(Modifier.fillMaxSize().frosted(g, shape)) {
            val pager = rememberPagerState { cards.size }
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                FactFace(cards[page], g, cardW, cardH)
            }
            if (onWrite != null) {
                val label = stringResource(R.string.call_write_note)
                Spot(
                    with(LocalDensity.current) { (cardW * (1f - PAD_X) - cardW * BUTTON / 2f).toPx() },
                    with(LocalDensity.current) { (cardH * BUTTON_Y).toPx() },
                ) {
                    Box(
                        Modifier.squashClickable(
                            Modifier.size(cardW * BUTTON).clip(CircleShape).background(g.text.copy(alpha = 0.14f)),
                            onClickLabel = label,
                            onClick = onWrite,
                        ),
                        Alignment.Center,
                    ) {
                        Icon(
                            painterResource(CallIcons.Edit),
                            contentDescription = label,
                            Modifier.size(cardW * BUTTON * 0.46f),
                            tint = g.text,
                        )
                    }
                }
            }
            if (cards.size > 1) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                    Arrangement.spacedBy(6.dp),
                ) {
                    repeat(cards.size) {
                        Box(
                            Modifier.size(6.dp).clip(CircleShape).background(
                                g.text.copy(
                                    alpha =
                                        if (it ==
                                            pager.currentPage
                                        ) {
                                            0.8f
                                        } else {
                                            0.3f
                                        },
                                ),
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FactFace(
    card: FactCard,
    g: GlassColors,
    w: Dp,
    h: Dp,
) {
    val density = LocalDensity.current
    // Text sizes from the owner's picture, for a card 342 dp wide; they grow and shrink with the card.
    val k = w.value / CARD_REF
    val left = with(density) { (w * PAD_X).toPx() }
    val right = with(density) { (w * (1f - PAD_X)).toPx() }
    val inner = right - left

    fun y(share: Float) = with(density) { (h * share).toPx() }
    Box(Modifier.fillMaxSize().semantics(mergeDescendants = true) {}) {
        Spot(left, y(CAPTION_Y), ax = 0f, maxWidth = inner - with(density) { (w * BUTTON).toPx() }) {
            Text(
                card.caption,
                color = g.soft,
                fontSize = (13 * k).sp,
                lineHeight = (16 * k).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val long = card.from == null && card.value.length > LONG_VALUE
        Spot(left, y(if (long) VALUE_LONG_Y else VALUE_Y), ax = 0f, maxWidth = inner - with(density) { (w * BUTTON).toPx() }) {
            Text(
                card.value,
                color = g.text,
                fontSize = ((if (long) 24 else 40) * k).sp,
                lineHeight = ((if (long) 29 else 46) * k).sp,
                fontWeight = if (long) FontWeight.SemiBold else FontWeight.Bold,
                maxLines = if (long) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (card.from != null && card.to != null) {
            Spot(left, y(ENDS_Y), ax = 0f, maxWidth = inner) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(card.from, color = g.text, fontSize = (24 * k).sp, lineHeight = (28 * k).sp, maxLines = 1)
                    Icon(
                        painterResource(card.icon),
                        contentDescription = null,
                        Modifier.padding(start = 8.dp).size((20 * k).dp),
                        tint = g.text,
                    )
                    DottedLine(g.text, Modifier.weight(1f).height(ARC_HEIGHT.dp).padding(horizontal = 8.dp))
                    Text(card.to, color = g.text, fontSize = (24 * k).sp, lineHeight = (28 * k).sp, maxLines = 1)
                }
            }
        }
        val details = if (long) DETAIL_LONG else DETAIL
        card.fromDetail.take(2).forEachIndexed { i, line ->
            Spot(left, y(details[i]), ax = 0f, maxWidth = inner * (if (card.to != null) 0.55f else 1f)) {
                Text(line, color = g.soft, fontSize = (13 * k).sp, lineHeight = (16 * k).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        card.toDetail.take(2).forEachIndexed { i, line ->
            Spot(right, y(details[i]), ax = 1f, maxWidth = inner * 0.5f) {
                Text(
                    line,
                    color = g.soft,
                    fontSize = (13 * k).sp,
                    lineHeight = (16 * k).sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The dotted line between the two ends: a shallow arc of round dots, as iOS draws a flight. */
@Composable
private fun DottedLine(
    color: Color,
    modifier: Modifier,
) {
    Canvas(modifier) {
        val r = 1.5.dp.toPx()
        val rise = ARC_RISE.dp.toPx()
        val base = size.height - r
        for (i in 0 until ARC_DOTS) {
            val t = i / (ARC_DOTS - 1f)
            val x = r + t * (size.width - 2 * r)
            val y = base - rise * sin(PI.toFloat() * t)
            drawCircle(color.copy(alpha = 0.85f), r, Offset(x, y))
        }
    }
}

/**
 * Frosted glass for a card over the person: tinted enough that every word reads over a bright face or shirt, with
 * the thin light edge iOS draws. The phone can't blur what is behind a card for free, so the tint does that work.
 */
internal fun Modifier.frosted(
    g: GlassColors,
    shape: Shape,
): Modifier =
    clip(shape)
        .background(if (g.light) Color.White.copy(alpha = 0.7f) else Color(0xFF1E1B1A).copy(alpha = 0.62f), shape)
        .border(1.dp, Color.White.copy(alpha = if (g.light) 0.7f else 0.2f), shape)

// Measured from the owner's picture, as shares of the card's width (CORNER, PAD_X, BUTTON) or height (_Y).
private const val CARD_REF = 342f
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
private val NOTE_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private const val CORNER = 0.085f
private const val PAD_X = 0.062f
private const val BUTTON = 0.14f
private const val BUTTON_Y = 0.3f
private const val CAPTION_Y = 0.17f
private const val VALUE_Y = 0.335f
private const val VALUE_LONG_Y = 0.42f
private const val ENDS_Y = 0.63f
private val DETAIL = listOf(0.78f, 0.875f)
private val DETAIL_LONG = listOf(0.74f, 0.84f)
private const val LONG_VALUE = 12
private const val ARC_DOTS = 17
private const val ARC_RISE = 6f
private const val ARC_HEIGHT = 12
