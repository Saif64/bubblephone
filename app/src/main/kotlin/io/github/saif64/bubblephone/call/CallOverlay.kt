package io.github.saif64.bubblephone.call

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.design.rememberPhoto
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.text.Clue
import kotlin.math.roundToInt

enum class OverlayKind { Banner, Pill }

/** Over other apps, if allowed: a banner while a call rings, and a pill while you talk with the call screen closed. */
class CallOverlay(
    context: Context,
    private val calls: CallHub,
    private val side: CallSide,
    private val onOpen: () -> Unit,
) {
    private val window =
        context
            .getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
            .let { context.createDisplayContext(it).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null) }
    private val manager = window.getSystemService(WindowManager::class.java)
    private var shown: Shown? = null

    fun show(kind: OverlayKind?) {
        if (shown?.kind == kind) return
        shown?.let {
            manager.removeView(it.view)
            it.owner.end()
        }
        shown = kind?.let(::open)
    }

    private fun open(kind: OverlayKind): Shown {
        val owner = OverlayOwner()
        val params =
            WindowManager.LayoutParams(
                if (kind == OverlayKind.Banner) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            )
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        val view = ComposeView(window)
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        view.setContent {
            val state by calls.state.collectAsStateWithLifecycle()
            val info by side.info.collectAsStateWithLifecycle()
            BubbleTheme(ThemeMode.Day) {
                when (kind) {
                    OverlayKind.Banner -> {
                        state.ringing?.let { call ->
                            CallBanner(call, info[call.id]?.clue, onOpen, onAnswer = {
                                calls.answer(call.id)
                                onOpen()
                            }, onDecline = { calls.decline(call.id) })
                        }
                    }

                    OverlayKind.Pill -> {
                        state.current?.let { call ->
                            CallPill(call, onOpen, onDrag = { by ->
                                params.x += by.x.roundToInt()
                                params.y = (params.y + by.y.roundToInt()).coerceAtLeast(0)
                                manager.updateViewLayout(view, params)
                            })
                        }
                    }
                }
            }
        }
        manager.addView(view, params)
        return Shown(kind, view, owner)
    }

    private class Shown(
        val kind: OverlayKind,
        val view: ComposeView,
        val owner: OverlayOwner,
    )
}

/** What Compose needs from an activity, for a window that has none. */
private class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun end() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/** The caller in their colour, with two echoes peeking out below like the missed calls on Home. */
@Composable
fun CallBanner(
    call: LiveCall,
    clue: Clue?,
    onOpen: () -> Unit,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    val colors = call.colors
    val name = call.title(LocalContext.current)
    val shape = RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 22.dp)) {
        if (colors.echoes.isNotEmpty()) {
            Echo(colors.echoes[1], shape, inset = 24.dp, drop = 14.dp)
            Echo(colors.echoes[2], shape, inset = 12.dp, drop = 7.dp)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.ground)
                .clickable(onClick = onOpen)
                .heightIn(min = 84.dp)
                .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            rememberPhoto(call.contact.photoUri ?: call.contact.thumbnailUri)?.let {
                Image(it, contentDescription = null, Modifier.size(56.dp).clip(call.shape.shape), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f)) {
                val header =
                    when {
                        call.contact.name != null -> stringResource(R.string.call_incoming)
                        clue?.name != null -> stringResource(R.string.clue_rider, clue.name)
                        clue != null -> stringResource(R.string.clue_delivery)
                        else -> stringResource(R.string.call_not_in_contacts)
                    }
                Text(
                    listOfNotNull(header, call.sim?.label).joinToString(" · "),
                    color = colors.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    name,
                    color = colors.text,
                    style = BubbleType.headline(26f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RoundAction(BubbleIcons.Close, R.string.call_decline, colors.bar, Color.White, CircleShape, 52.dp, onDecline)
            RoundAction(BubbleIcons.Call, R.string.call_answer, colors.knob, colors.bar, KnobShape, 60.dp, onAnswer)
        }
    }
}

@Composable
private fun BoxScope.Echo(
    color: Color,
    shape: Shape,
    inset: Dp,
    drop: Dp,
) = Box(
    Modifier
        .matchParentSize()
        .padding(horizontal = inset)
        .offset(y = drop)
        .background(color, shape),
)

@Composable
private fun RoundAction(
    icon: Int,
    label: Int,
    ground: Color,
    tint: Color,
    shape: Shape,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        Modifier.squashClickable(Modifier.size(size).clip(shape).background(ground), onClick = onClick),
        Alignment.Center,
    ) {
        Icon(painterResource(icon), stringResource(label), Modifier.size(24.dp), tint = tint)
    }
}

/** The call on the line, small: who, and for how long. Tap to go back, drag it out of the way. */
@Composable
fun CallPill(
    call: LiveCall,
    onOpen: () -> Unit,
    onDrag: (Offset) -> Unit,
) {
    val colors = call.colors
    val name = call.title(LocalContext.current)
    val elapsed by elapsedSince(call.activeSince)
    Row(
        Modifier
            .padding(6.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, by ->
                    change.consume()
                    onDrag(by)
                }
            }.squashClickable(Modifier.clip(CircleShape).background(colors.ground), stringResource(R.string.call_back_to), onOpen)
            .heightIn(min = 48.dp)
            .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        Arrangement.spacedBy(9.dp),
        Alignment.CenterVertically,
    ) {
        Avatar(name, call.contact.thumbnailUri, 36.dp)
        Text(
            name,
            Modifier.widthIn(max = 150.dp),
            color = colors.text,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (call.activeSince == null) stringResource(call.phase.label) else clock(elapsed / 1000),
            color = colors.text,
            fontWeight = FontWeight.SemiBold,
            style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
        )
    }
}
