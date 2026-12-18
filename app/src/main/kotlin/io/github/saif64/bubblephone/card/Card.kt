package io.github.saif64.bubblephone.card

/** A contact card as it travels in a QR code: a name and the numbers to save. */
data class Card(
    val name: String,
    val numbers: List<String>,
)

/** [card] as a vCard 3.0, the format every phone's camera and contacts app reads. */
fun vCard(card: Card): String =
    buildString {
        append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
        val name = escape(card.name.trim())
        append("N:;").append(name).append(";;;\r\n")
        append("FN:").append(name).append("\r\n")
        for (number in card.numbers) append("TEL;TYPE=CELL:").append(escape(number.trim())).append("\r\n")
        append("END:VCARD")
    }

/** The contact in a scanned code, a vCard or a MECARD; null when the code holds something else. */
fun parseCard(text: String): Card? {
    val trimmed = text.trim()
    return when {
        trimmed.startsWith("BEGIN:VCARD", ignoreCase = true) -> parseVCard(trimmed)
        trimmed.startsWith("MECARD:", ignoreCase = true) -> parseMeCard(trimmed.substring(MECARD.length))
        else -> null
    }?.takeIf { it.numbers.isNotEmpty() }
}

private const val MECARD = "MECARD:"

private fun parseVCard(text: String): Card {
    // Long lines are folded: a line starting with a space or a tab carries on the one before.
    val lines = text.replace("\r\n", "\n").replace(Regex("\n[ \t]"), "").split('\n')
    var full: String? = null
    var parts: String? = null
    val numbers = ArrayList<String>()
    for (line in lines) {
        val colon = unescapedIndex(line, ':')
        if (colon < 0) continue
        val property =
            line
                .substring(0, colon)
                .substringBefore(';')
                .substringAfterLast('.')
                .uppercase()
        val value = line.substring(colon + 1)
        when (property) {
            "FN" -> full = unescape(value)
            "N" -> parts = givenFirst(splitUnescaped(value, ';').map(::unescape))
            "TEL" -> number(unescape(value))?.let(numbers::add)
        }
    }
    return Card(full?.takeIf { it.isNotBlank() } ?: parts.orEmpty(), numbers.distinct())
}

/** "Family;Given" as people say it: given name first. */
private fun givenFirst(parts: List<String>) =
    listOf(parts.getOrNull(1), parts.getOrNull(0)).filterNot { it.isNullOrBlank() }.joinToString(" ")

private fun parseMeCard(body: String): Card {
    var name = ""
    val numbers = ArrayList<String>()
    for (field in splitUnescaped(body, ';')) {
        val colon = unescapedIndex(field, ':')
        if (colon < 0) continue
        val value = unescape(field.substring(colon + 1))
        when (field.substring(0, colon).uppercase()) {
            // "Family,Given" puts the given name first, as people say it.
            "N" -> {
                name =
                    value
                        .split(',')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .reversed()
                        .joinToString(" ")
            }

            "TEL" -> {
                number(value)?.let(numbers::add)
            }
        }
    }
    return Card(name, numbers.distinct())
}

/** A dialable number: digits, with a leading + kept. Null when there are too few digits to call. */
private fun number(raw: String): String? {
    val value = raw.trim().removePrefix("tel:")
    val digits = value.filter { it.isDigit() }
    if (digits.length < MIN_DIGITS) return null
    return if (value.startsWith("+")) "+$digits" else digits
}

private const val MIN_DIGITS = 3

private fun escape(value: String) =
    value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\n", "\\n")

private fun unescape(value: String): String {
    val out = StringBuilder(value.length)
    var i = 0
    while (i < value.length) {
        val c = value[i]
        if (c == '\\' && i + 1 < value.length) {
            val next = value[i + 1]
            out.append(if (next == 'n' || next == 'N') '\n' else next)
            i += 2
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

private fun unescapedIndex(
    value: String,
    char: Char,
): Int {
    var i = 0
    while (i < value.length) {
        if (value[i] == '\\') {
            i += 2
            continue
        }
        if (value[i] == char) return i
        i++
    }
    return -1
}

private fun splitUnescaped(
    value: String,
    char: Char,
): List<String> {
    val parts = ArrayList<String>()
    var start = 0
    var i = 0
    while (i < value.length) {
        if (value[i] == '\\') {
            i += 2
            continue
        }
        if (value[i] == char) {
            parts += value.substring(start, i)
            start = i + 1
        }
        i++
    }
    parts += value.substring(start)
    return parts
}
