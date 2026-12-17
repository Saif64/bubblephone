package io.github.saif64.bubblephone.keypad

import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.numberKey
import java.text.Normalizer

/** The letters under each key. */
val KeyLetters =
    mapOf('2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ")

/** A contact the typed digits find. [range] is the part of the name they spell, null when they are in [number]. */
data class KeypadMatch(
    val contact: Contact,
    val number: String,
    val range: IntRange?,
)

/** The part of [name] that [digits] spell, from the start of any word: 7234 is Rafi, and Safi in Safia. */
fun spelled(
    name: String,
    digits: String,
): IntRange? = spelledKeys(keysOf(name), digits)

/** People whose name is spelled by [typed] first, then those with it anywhere in a number. */
fun matches(
    contacts: List<Contact>,
    typed: String,
): List<KeypadMatch> = KeypadIndex(contacts).find(typed)

/**
 * The contacts with each name already turned into the keys that spell it, and each number into its digits. Built
 * once when the contacts load, so a key press only compares characters: no accents are taken apart while typing.
 */
class KeypadIndex(
    contacts: List<Contact>,
) {
    private class Entry(
        val contact: Contact,
        val keys: String,
        val digits: List<String>,
    )

    private val entries = contacts.map { c -> Entry(c, keysOf(c.name), c.numbers.map { it.filter(Char::isDigit) }) }

    /** People whose name is spelled by [typed] first, then those with it anywhere in a number. */
    fun find(typed: String): List<KeypadMatch> {
        val digits = typed.filter(Char::isDigit)
        if (digits.isEmpty() || typed.any { it == '*' || it == '#' }) return emptyList()
        // A country code is not in most saved numbers, so a long number is compared the way numbers are elsewhere.
        val wanted = if (digits.length > 10) numberKey(digits) else digits
        val names = ArrayList<KeypadMatch>()
        val numbers = ArrayList<KeypadMatch>()
        for (e in entries) {
            val range = spelledKeys(e.keys, digits)
            if (range != null) {
                names += KeypadMatch(e.contact, e.contact.numbers.first(), range)
                continue
            }
            val at = e.digits.indexOfFirst { wanted in it }
            if (at >= 0) numbers += KeypadMatch(e.contact, e.contact.numbers[at], null)
        }
        return names + numbers
    }
}

/** Not typed: spaces, dots and the like, which a word runs on across. */
private const val SKIP = ' '

/** A letter on no key, such as Bangla: it stops a word from being spelled. */
private const val NONE = '\u0000'

/** [name] as one key for each character, [SKIP] or [NONE] where there is none. */
internal fun keysOf(name: String): String =
    buildString(name.length) {
        for (c in name) append(if (c.isLetterOrDigit()) keyOf(c) ?: NONE else SKIP)
    }

internal fun spelledKeys(
    keys: String,
    digits: String,
): IntRange? {
    if (digits.isEmpty()) return null
    for (start in keys.indices) {
        // Only from the start of a word.
        if (keys[start] == SKIP || (start > 0 && keys[start - 1] != SKIP)) continue
        var typed = 0
        for (i in start until keys.length) {
            // Spaces and dots are not typed, so "Abdur Rahman" is one long word from its start.
            val key = keys[i]
            if (key == SKIP) continue
            if (key != digits[typed]) break
            if (++typed == digits.length) return start..i
        }
    }
    return null
}

/** The A to Z keys, looked up by place; anything else is taken apart to its plain letter first. */
private val Latin = CharArray(26) { i -> KeyLetters.entries.first { ('A' + i) in it.value }.key }

private fun keyOf(c: Char): Char? {
    if (c in '0'..'9') return c
    if (c.isDigit()) return Character.digit(c, 10).takeIf { it >= 0 }?.digitToChar()
    val upper = c.uppercaseChar()
    if (upper in 'A'..'Z') return Latin[upper - 'A']
    val plain = Normalizer.normalize(c.toString(), Normalizer.Form.NFD).first().uppercaseChar()
    return if (plain in 'A'..'Z') Latin[plain - 'A'] else null
}
