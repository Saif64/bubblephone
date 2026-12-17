package io.github.saif64.bubblephone.edit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.saif64.bubblephone.PhoneApp
import io.github.saif64.bubblephone.data.ContactWriter
import io.github.saif64.bubblephone.design.BubbleTheme

/**
 * Creates or edits a contact: for bubblePhone's own screens and for any app that asks Android to
 * add or edit one (ADR-007). Answers with the contact's URI, as the stock editor does.
 */
class ContactEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as PhoneApp).graph
        val ask = EditAsk.fromIntent(intent, ContactWriter(applicationContext))
        if (ask == null) {
            finish()
            return
        }
        setContent {
            val settings by graph.settings.settings.collectAsStateWithLifecycle()
            BubbleTheme(settings.theme) {
                val bars = WindowInsets.safeDrawing.asPaddingValues()
                ContactEditRoute(
                    ask = ask,
                    top = maxOf(44.dp, bars.calculateTopPadding() + 8.dp),
                    bottom = maxOf(24.dp, bars.calculateBottomPadding() + 16.dp),
                ) { saved ->
                    if (saved != null) setResult(Activity.RESULT_OK, Intent().setData(saved)) else setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            }
        }
    }
}
