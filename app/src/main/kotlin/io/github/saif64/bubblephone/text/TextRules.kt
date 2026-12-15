package io.github.saif64.bubblephone.text

import io.github.saif64.bubblephone.data.numberKey
import kotlin.math.max

/** A received text. Never stored: read from Android's own store when a stranger calls, and dropped when the call ends. */
data class Sms(
    val sender: String,
    val body: String,
    val at: Long,
)

/** What a delivery text says about a number. [name] only when the text names the rider clearly. */
data class Clue(
    val text: Sms,
    val name: String?,
)

/** A one-time code that arrived during a stranger's call. Kept in memory only. */
data class ArrivedCode(
    val sender: String,
    val code: String,
)

/** Bangla digits as ASCII ones, one for one, so an index still points at the same place. */
fun normalizeDigits(text: String): String =
    String(
        CharArray(text.length) {
            if (text[it] in
                '০'..'৯'
            ) {
                '0' + (text[it] - '০')
            } else {
                text[it]
            }
        },
    )

private val deliveryWords =
    Regex(
        """(?<![a-z])(?:parcel|shipment|consignment|courier|out for delivery|delivery (?:man|agent|hero|rider)""" +
            """|(?:your|the) (?:order|rider|package)|rider|(?:been|be|is) delivered)(?![a-z])|পার্সেল|ডেলিভারি|রাইডার|কুরিয়ার""",
        RegexOption.IGNORE_CASE,
    )

/** "Rider Karim" or "Delivery man: Abdul Karim". A capital letter is needed, so "rider will" names nobody. */
private val riderName =
    Regex(
        """(?:[Rr]ider|[Dd]elivery (?:man|agent|hero|rider)|[Aa]gent)(?:'s)?(?: name)?(?: is)?\s*[:,-]?\s+([A-Z][a-z]+(?: [A-Z][a-z]+)?)""",
    )

/** The newest delivery text that holds [number], if any. */
fun clueFor(
    number: String,
    texts: List<Sms>,
): Clue? {
    val key = numberKey(number)
    // Short codes are in many texts by chance.
    if (key.length < 10) return null
    val text =
        texts.sortedByDescending { it.at }.find { sms ->
            val body = normalizeDigits(sms.body)
            deliveryWords.containsMatchIn(body) && phoneNumbers.findAll(body).any { numberKey(it.value) == key }
        } ?: return null
    return Clue(text, riderName.find(text.body)?.groupValues?.get(1))
}

/** Digits with the spaces and dashes people put in phone numbers. */
private val phoneNumbers = Regex("""\+?\d[\d -]{8,16}\d""")

/**
 * Finds a one-time code, with Bubble's rules: a 4–8 digit token, or 3+3 digits split by a space or hyphen, within 40
 * characters of a code keyword.
 */
fun codeIn(message: String): String? {
    val text = normalizeDigits(message)
    val tokens =
        token
            .findAll(text)
            .map { it.range }
            .filter { plausible(text, it) }
            .toList()
    val excluded = notACode.findAll(text).map { it.range }.toList()
    val keywords =
        keyword
            .findAll(text)
            .map { it.range }
            .filter { k -> excluded.none { k.first in it } }
            .toList()
    if (keywords.isEmpty()) return null
    val near = tokens.map { t -> t to keywords.minOf { gap(t, it) } }.filter { it.second <= WINDOW }.minByOrNull { it.second }
    return near?.let { text.substring(it.first).filter(Char::isDigit) }
}

private const val WINDOW = 40

private val keyword =
    Regex(
        """(?<![A-Za-z])(?:code|otp|pin|passcode|verification|one[- ]?time)(?![A-Za-z])|কোড|ওটিপি|পিন|ভেরিফিকেশন""",
        RegexOption.IGNORE_CASE,
    )

/** "promo code", "zip code" and the like name a code nobody asks for on the phone. */
private val notACode =
    Regex(
        """(?:promo|coupon|voucher|referral|discount|gift|zip|postal|area|country|প্রোমো|কুপন|ভাউচার|রেফারেল|ডিসকাউন্ট)[\s-]*(?:code|কোড)""",
        RegexOption.IGNORE_CASE,
    )

private val token = Regex("""(?<![0-9])(?:[0-9]{4,8}|[0-9]{3}[- ][0-9]{3})(?![0-9])""")

/** Currency next to the digits makes them an amount. */
private val currencyBefore = Regex("""(?:(?<![a-z])(?:tk|bdt|taka)\.?|৳|টাকা)[\s:]*$""")
private val currencyAfter = Regex("""^\s*(?:/-|(?:tk|bdt|taka)(?![a-z])|টাকা)""")

/** Labels that make the digits a phone number, a transaction or an account. */
private val labelBefore =
    Regex(
        """(?:(?<![a-z])(?:trx ?id|txn ?id|trx|txn|ref|invoice|order|call|dial|hotline|helpline|a/c|account|id)|কল|ডায়াল|হটলাইন|হেল্পলাইন|আইডি)[\s:.#-]*$""",
    )

private const val NUMBER_JOINERS = ".,:/-"

private fun gap(
    a: IntRange,
    b: IntRange,
): Int =
    when {
        b.last < a.first -> a.first - b.last - 1
        a.last < b.first -> b.first - a.last - 1
        else -> 0
    }

private fun plausible(
    text: String,
    range: IntRange,
): Boolean {
    val b1 = text.getOrNull(range.first - 1)
    val b2 = text.getOrNull(range.first - 2)
    val a1 = text.getOrNull(range.last + 1)
    val a2 = text.getOrNull(range.last + 2)
    // Part of a longer number: a time, a date, a decimal or a grouped amount.
    if (b1 != null && b1 in NUMBER_JOINERS && b2?.isDigit() == true) return false
    if (a1 != null && a1 in NUMBER_JOINERS && a2?.isDigit() == true) return false
    // Part of an ID such as "A/C XXXX1234", a phone number, a USSD string or a percentage.
    if (b1 != null && (isLetter(b1) || b1 == '+' || b1 == '*')) return false
    if (a1 != null && (isLetter(a1) || a1 == '%' || a1 == '#' || a1 == '*')) return false
    val before = text.substring(max(0, range.first - 16), range.first).lowercase()
    if (currencyBefore.containsMatchIn(before) || labelBefore.containsMatchIn(before)) return false
    return !currencyAfter.containsMatchIn(text.substring(range.last + 1).take(8).lowercase())
}

private fun isLetter(c: Char) = c in 'a'..'z' || c in 'A'..'Z'
