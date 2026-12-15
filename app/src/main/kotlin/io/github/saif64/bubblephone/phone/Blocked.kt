package io.github.saif64.bubblephone.phone

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers

/** Android's own blocked list. It also makes Android delete the number's new texts. */
class Blocked(
    private val context: Context,
) {
    fun has(number: String): Boolean = allowed() && BlockedNumberContract.isBlocked(context, number)

    fun add(number: String): Boolean {
        if (!allowed()) return false
        val values = ContentValues().apply { put(BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) }
        return context.contentResolver.insert(BlockedNumbers.CONTENT_URI, values) != null
    }

    fun remove(number: String) {
        if (allowed()) BlockedNumberContract.unblock(context, number)
    }

    /** Only the phone app and the SMS app may, and only for the phone's main user. */
    private fun allowed() = BlockedNumberContract.canCurrentUserBlockNumbers(context) && PhoneRole.isHeld(context)
}
