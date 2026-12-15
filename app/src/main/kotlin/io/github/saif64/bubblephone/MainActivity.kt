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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.saif64.bubblephone.app.Shell
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.phone.PhoneRole
import io.github.saif64.bubblephone.welcome.FullScreenCallsScreen
import io.github.saif64.bubblephone.welcome.OverlayScreen
import io.github.saif64.bubblephone.welcome.WelcomeScreen

class MainActivity : ComponentActivity() {
    /** A number another app asked to dial. */
    private var dialed by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as PhoneApp).graph
        if (savedInstanceState == null) dialed = numberIn(intent)
        setContent {
            val settings by graph.settings.settings.collectAsStateWithLifecycle()
            BubbleTheme(settings.theme) { PhoneRoot(graph, dialed, onDialedShown = { dialed = null }) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dialed = numberIn(intent)
    }

    private fun numberIn(intent: Intent): String? =
        intent.data
            ?.takeIf {
                intent.action == Intent.ACTION_DIAL && it.scheme == "tel"
            }?.schemeSpecificPart
}

private val RuntimePermissions =
    arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.WRITE_CALL_LOG,
        Manifest.permission.READ_SMS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.POST_NOTIFICATIONS,
    )

/** The welcome screen until bubblePhone holds the phone role, then the app. */
@Composable
private fun PhoneRoot(
    graph: AppGraph,
    dialed: String?,
    onDialedShown: () -> Unit,
) {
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
            Shell(graph, dialed, onDialedShown)
        }
    }
}

private const val KEY_OVERLAY_SKIPPED = "overlay_skipped"

private fun canShowFullScreen(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

/** Opens one of Android's settings pages about this app. */
private fun Context.open(settingsPage: String) = startActivity(Intent(settingsPage, Uri.fromParts("package", packageName, null)))
