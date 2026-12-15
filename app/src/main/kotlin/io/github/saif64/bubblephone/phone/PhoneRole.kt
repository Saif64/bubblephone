package io.github.saif64.bubblephone.phone

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent

/** Whether bubblePhone is the phone app, and the system prompt that makes it so. */
object PhoneRole {
    fun isHeld(context: Context): Boolean = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)

    fun requestIntent(context: Context): Intent =
        context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_DIALER)
}
