package io.github.saif64.bubblephone.phone

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager

/** Places calls through Telecom. */
class Dialer(
    private val context: Context,
) {
    /** On [sim], or the one Android picks or asks for. Codes such as *121# go the same way. False if Android refused. */
    fun call(
        number: String,
        sim: Sim? = null,
    ): Boolean {
        if (number.isBlank() ||
            context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val extras = Bundle()
        sim?.let { extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it.handle) }
        context.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", number, null), extras)
        return true
    }

    /**
     * A code such as *#*#4636#*#*, which a phone's own dialer passes to the system as soon as the last key is typed.
     * Android takes it only from the default phone app. True if it was passed on.
     */
    fun secretCode(typed: String): Boolean {
        val code = SECRET.matchEntire(typed)?.groupValues?.get(1) ?: return false
        return runCatching { context.getSystemService(TelephonyManager::class.java).sendDialerSpecialCode(code) }.isSuccess
    }

    private companion object {
        val SECRET = Regex("""\*#\*#([0-9A-Za-z]+)#\*#\*""")
    }
}
