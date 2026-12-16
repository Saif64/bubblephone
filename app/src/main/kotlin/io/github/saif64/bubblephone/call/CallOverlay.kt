package io.github.saif64.bubblephone.call

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlin.math.abs
import kotlin.math.max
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
        if (kind == OverlayKind.Pill) {
            // The island sits in the status bar, around the camera, so its window may go there.
            params.flags = params.flags or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
            place(params)
        }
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
                        // Turning the phone moves the camera, so the island follows it.
                        val turned = LocalConfiguration.current.orientation
                        val fit = remember(turned) { place(params) }
                        LaunchedEffect(fit) { if (view.isAttachedToWindow) manager.updateViewLayout(view, params) }
                        state.current?.let { call -> CallPill(call, fit, onOpen) }
                    }
                }
            }
        }
        manager.addView(view, params)
        return Shown(kind, view, owner)
    }

    /**
     * Puts the island's window over the camera hole when the hole is near the middle of the top edge, as
     * iPhone's island sits over its cameras, and returns its size. One black shape then holds both the
     * camera and the call, instead of a second island under the first. A phone with the hole in a corner,
     * or with none, gets a plain island at the top middle.
     */
    private fun place(params: WindowManager.LayoutParams): IslandFit {
        val density = window.resources.displayMetrics.density
        val metrics = manager.currentWindowMetrics
        val screen = metrics.bounds
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val hole =
            metrics.windowInsets.displayCutout
                ?.boundingRectTop
                ?.takeUnless { it.isEmpty || abs(it.exactCenterX() - screen.exactCenterX()) > screen.width() * 0.15f }
        val margin = ISLAND_MARGIN.value * density
        var height = max(ISLAND_HEIGHT.value * density, (hole?.height() ?: 0) + 2 * margin)
        val top =
            if (hole != null) {
                max(0f, hole.exactCenterY() - height / 2)
            } else {
                max(margin, (statusBar - height) / 2)
            }
        // The status bar lies above every app's overlay and takes the touches over it, so the island
        // reaches a little below it, where a tap can open the call.
        height = max(height, statusBar + ISLAND_TOUCH.value * density - top)
        params.x = hole?.let { (it.exactCenterX() - screen.exactCenterX()).roundToInt() } ?: 0
        params.y = top.roundToInt()
        return IslandFit(
            gap = hole?.let { ((it.width() + 2 * margin) / density).dp } ?: 0.dp,
            height = (height / density).dp,
        )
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
            rememberPhoto(call.contact.photoUri ?: call.contact.thumbnailUri, 56.dp)?.let {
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

/** How wide the camera in the island's middle is, and how tall the island is. */
data class IslandFit(
    val gap: Dp = 0.dp,
    val height: Dp = ISLAND_HEIGHT,
)

private val ISLAND_HEIGHT = 36.dp

/** Black all round the camera hole, so the hole reads as part of the island. */
private val ISLAND_MARGIN = 7.dp

/** How far below the status bar the island reaches, to take a tap. */
private val ISLAND_TOUCH = 12.dp

/**
 * The call on the line, as one black island around the camera: who on one side of the hole, how long on
 * the other, like iPhone's. Tap to go back to the call.
 */
@Composable
fun CallPill(
    call: LiveCall,
    fit: IslandFit,
    onOpen: () -> Unit,
) {
    val colors = call.colors
    val name = call.title(LocalContext.current)
    val elapsed by elapsedSince(call.activeSince)
    val avatar = 24.dp
    Layout(
        content = {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(name, call.contact.photoUri ?: call.contact.thumbnailUri, avatar, initialSize = 11.sp)
                Text(
                    name,
                    Modifier.widthIn(max = 96.dp),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                if (call.activeSince == null) stringResource(call.phase.label) else clock(elapsed / 1000),
                color = colors.knob,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
            )
        },
        modifier =
            Modifier
                .squashClickable(Modifier.clip(CircleShape).background(Color.Black), stringResource(R.string.call_back_to), onOpen)
                .height(fit.height),
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val who = measurables[0].measure(loose)
        val time = measurables[1].measure(loose)
        val tall = constraints.minHeight
        // The avatar sits in the round end like a ball in a cup; the time keeps the same distance on its side.
        val start = ((tall - avatar.roundToPx()) / 2).coerceAtLeast(6.dp.roundToPx())
        val end = start + 6.dp.roundToPx()
        val side = maxOf(start + who.width, end + time.width) + 10.dp.roundToPx()
        // Both sides as wide as the wider, so the camera stays in the middle.
        val width = side * 2 + fit.gap.roundToPx()
        layout(width, tall) {
            who.place(start, (tall - who.height) / 2)
            time.place(width - end - time.width, (tall - time.height) / 2)
        }
    }
}
