package io.github.saif64.bubblephone

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.phone.PhoneRole
import io.github.saif64.bubblephone.welcome.FullScreenCallsScreen
import io.github.saif64.bubblephone.welcome.OverlayScreen
import io.github.saif64.bubblephone.welcome.WelcomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as PhoneApp).graph
        setContent { BubbleTheme { PhoneRoot(graph) } }
    }
}

private val RuntimePermissions =
    arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.POST_NOTIFICATIONS,
    )

/** The welcome screen until bubblePhone holds the phone role, then the app. */
@Composable
private fun PhoneRoot(graph: AppGraph) {
    val context = LocalContext.current
    var isDefault by remember { mutableStateOf(PhoneRole.isHeld(context)) }
    var fullScreen by remember { mutableStateOf(canShowFullScreen(context)) }
    val prefs = remember { context.getSharedPreferences("app", 0) }
    var overlaySettled by remember { mutableStateOf(Settings.canDrawOverlays(context) || prefs.getBoolean(KEY_OVERLAY_SKIPPED, false)) }
    LifecycleResumeEffect(Unit) {
        isDefault = PhoneRole.isHeld(context)
        fullScreen = canShowFullScreen(context)
        overlaySettled = Settings.canDrawOverlays(context) || prefs.getBoolean(KEY_OVERLAY_SKIPPED, false)
        onPauseOrDispose { }
    }
    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { graph.contacts.clear() }
    var blocked by rememberSaveable { mutableStateOf(false) }
    val askRole =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            isDefault = PhoneRole.isHeld(context)
            blocked = !isDefault
            if (isDefault) askPermissions.launch(RuntimePermissions)
        }

    when {
        !isDefault -> {
            WelcomeScreen(
                blocked = blocked,
                onSetDefault = { askRole.launch(PhoneRole.requestIntent(context)) },
                onOpenAppInfo = { context.open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) },
            )
        }

        !fullScreen -> {
            FullScreenCallsScreen(onOpenSetting = { context.open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT) })
        }

        !overlaySettled -> {
            OverlayScreen(
                onOpenSetting = { context.open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) },
                onSkip = {
                    prefs.edit { putBoolean(KEY_OVERLAY_SKIPPED, true) }
                    overlaySettled = true
                },
            )
        }

        else -> {
            // Only the name until the keypad (slice 1, task 5).
            Box(Modifier.fillMaxSize().background(BubbleColors.Background).safeDrawingPadding(), Alignment.Center) {
                Text(stringResource(R.string.app_name), style = BubbleType.headline(35f), color = BubbleColors.Headline)
            }
        }
    }
}

private const val KEY_OVERLAY_SKIPPED = "overlay_skipped"

private fun canShowFullScreen(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

/** Opens one of Android's settings pages about this app. */
private fun Context.open(settingsPage: String) = startActivity(Intent(settingsPage, Uri.fromParts("package", packageName, null)))
