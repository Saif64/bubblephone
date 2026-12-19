package io.github.saif64.bubblephone.ring

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall

/**
 * How many times a stranger rang in the last day and hung up before you answered, when that looks like spam: at
 * least [SPAM_TRIES] such calls, every one of them missed, and never a talk or a call from you. Null otherwise.
 *
 * It reads only this phone's own call log, so nothing leaves the phone and it costs one pass over a short list.
 * [past] is the stranger's calls before this one, newest first. A delivery text naming the number wins over this.
 */
fun spamTries(
    past: List<PastCall>,
    now: Long,
): Int? {
    if (past.any { it.kind == CallKind.Outgoing || it.kind == CallKind.Incoming }) return null
    val today = past.filter { it.at in now - DAY..now }
    if (today.size < SPAM_TRIES || today.any { it.kind != CallKind.Missed }) return null
    return today.size
}

const val SPAM_TRIES = 3
private const val DAY = 24 * 60 * 60 * 1000L
