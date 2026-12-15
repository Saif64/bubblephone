package io.github.saif64.bubblephone.phone

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

/** One SIM that can call, with the name it has in Android's settings. [index] counts from 0 and picks its colour. */
data class Sim(
    val handle: PhoneAccountHandle,
    val label: String,
    val index: Int,
)

class Sims(
    private val context: Context,
) {
    private val telecom = context.getSystemService(TelecomManager::class.java)

    fun all(): List<Sim> {
        if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return emptyList()
        return telecom.callCapablePhoneAccounts.mapIndexed { i, handle ->
            val label = telecom.getPhoneAccount(handle)?.label?.toString()
            Sim(handle, label?.takeIf { it.isNotBlank() } ?: "SIM ${i + 1}", i)
        }
    }

    fun of(handle: PhoneAccountHandle?): Sim? = all().find { it.handle == handle }
}
