package io.github.saif64.bubblephone.phone

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager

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
}
