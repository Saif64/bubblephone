package io.github.saif64.bubblephone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.BubbleType

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BubbleTheme {
                // Only the name until the welcome screen (slice 1, task 2).
                Box(Modifier.fillMaxSize().background(BubbleColors.Background).safeDrawingPadding(), Alignment.Center) {
                    Text(stringResource(R.string.app_name), style = BubbleType.Headline, color = BubbleColors.Headline)
                }
            }
        }
    }
}
