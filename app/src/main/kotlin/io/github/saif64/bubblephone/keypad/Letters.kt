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
): IntRange? {
    if (digits.isEmpty()) return null
    val starts = name.indices.filter { name[it].isLetterOrDigit() && (it == 0 || !name[it - 1].isLetterOrDigit()) }
    for (start in starts) {
        var typed = 0
        for (i in start until name.length) {
            // Spaces and dots are not typed, so "Abdur Rahman" is one long word from its start.
            if (!name[i].isLetterOrDigit()) continue
            if (keyOf(name[i]) != digits[typed]) break
            if (++typed == digits.length) return start..i
        }
    }
    return null
}

/** People whose name is spelled by [typed] first, then those with it anywhere in a number. */
fun matches(
    contacts: List<Contact>,
    typed: String,
): List<KeypadMatch> {
    val digits = typed.filter(Char::isDigit)
    if (digits.isEmpty() || typed.any { it == '*' || it == '#' }) return emptyList()
    val names = contacts.mapNotNull { c -> spelled(c.name, digits)?.let { KeypadMatch(c, c.numbers.first(), it) } }
    val named = names.mapTo(HashSet()) { it.contact.id }
    // A country code is not in most saved numbers, so a long number is compared the way numbers are elsewhere.
    val wanted = if (digits.length > 10) numberKey(digits) else digits
    val numbers =
        contacts.filter { it.id !in named }.mapNotNull { c ->
            c.numbers.find { wanted in it.filter(Char::isDigit) }?.let { KeypadMatch(c, it, null) }
        }
    return names + numbers
}

private fun keyOf(c: Char): Char? {
    if (c.isDigit()) return Character.digit(c, 10).digitToChar()
    val plain = Normalizer.normalize(c.toString(), Normalizer.Form.NFD).first().uppercaseChar()
    return KeyLetters.entries.find { plain in it.value }?.key
}
