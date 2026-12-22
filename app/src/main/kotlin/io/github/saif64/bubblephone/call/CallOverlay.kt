package io.github.saif64.bubblephone.call

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.AnswerGreen
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.text.Clue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class OverlayKind { Banner, Pill, Island }

/**
 * Over other apps, if allowed: the call grows out of the camera. It opens wide while a call rings, closes to a
 * black island around the camera while you talk with the call screen shut, and opens again when you hold it.
 */
class CallOverlay(
    context: Context,
    private val calls: CallHub,
    private val side: CallSide,
    /** The app's light, dark or follow-the-phone choice, so the sheet and the island match it. */
    private val theme: () -> ThemeMode = { ThemeMode.Auto },
    private val onOpen: () -> Unit,
) {
    private val window =
        context
            .getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
            .let { context.createDisplayContext(it).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null) }
    private val manager = window.getSystemService(WindowManager::class.java)
    private var shown: Shown? = null

    /** What the call wants shown; the person may have tucked the ringing call away or held the island open. */
    private var asked: OverlayKind? = null

    /** The ringing call swiped up into the island; it keeps ringing there. */
    private var tucked: Int? = null
    private var held = false

    fun show(kind: OverlayKind?) {
        asked = kind
        refresh()
    }

    private fun refresh() {
        val ringing = calls.state.value.ringing
        if (ringing?.id != tucked) tucked = null
        val kind =
            when (asked) {
                OverlayKind.Banner -> if (ringing != null && ringing.id == tucked) OverlayKind.Pill else OverlayKind.Banner
                OverlayKind.Pill, OverlayKind.Island -> if (held) OverlayKind.Island else OverlayKind.Pill
                null -> null
            }
        if (kind == null) held = false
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
                if (kind == OverlayKind.Pill) WindowManager.LayoutParams.WRAP_CONTENT else WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            )
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        // The island grows out of the camera, in the status bar, so its window may go there.
        params.flags = params.flags or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        params.fitInsetsTypes = 0
        place(kind, params)
        val view = ComposeView(window)
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        view.setContent {
            val state by calls.state.collectAsStateWithLifecycle()
            val info by side.info.collectAsStateWithLifecycle()
            // Turning the phone moves the camera, so the island follows it.
            val turned = LocalConfiguration.current.orientation
            val fit = remember(turned) { place(kind, params) }
            LaunchedEffect(fit) { if (view.isAttachedToWindow) manager.updateViewLayout(view, params) }
            BubbleTheme(theme()) {
                when (kind) {
                    OverlayKind.Banner -> {
                        state.ringing?.let { call ->
                            CallBanner(
                                call,
                                info[call.id]?.clue,
                                onOpen,
                                // Pocket: answering keeps you where you were; the sheet folds into the island.
                                onAnswer = { calls.answer(call.id) },
                                onDecline = { calls.decline(call.id) },
                                onTuck = {
                                    tucked = call.id
                                    refresh()
                                },
                            )
                        }
                    }

                    OverlayKind.Pill -> {
                        (state.current ?: state.ringing)?.let { call ->
                            CallPill(call, fit, onOpen, onExpand = {
                                if (state.current != null) {
                                    held = true
                                    refresh()
                                }
                            }, onFull = onOpen)
                        }
                    }

                    OverlayKind.Island -> {
                        state.current?.let { call ->
                            CallIsland(
                                call,
                                muted = state.muted,
                                speaker = state.route == AudioRoute.Speaker,
                                onCollapse = {
                                    held = false
                                    refresh()
                                },
                                onOpen = onOpen,
                                onMute = { calls.mute(!state.muted) },
                                onSpeaker = { calls.speaker(state.route != AudioRoute.Speaker) },
                                onEnd = { calls.end(call.id) },
                                held = call.phase == Phase.Held,
                                onHold =
                                    if (call.canHold &&
                                        call.activeSince != null
                                    ) {
                                        ({ calls.hold(call.id, call.phase != Phase.Held) })
                                    } else {
                                        null
                                    },
                            )
                        }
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
     * or with none, gets a plain island at the top middle. An open island lines its drawn camera up with the hole.
     */
    private fun place(
        kind: OverlayKind,
        params: WindowManager.LayoutParams,
    ): IslandFit {
        val density = window.resources.displayMetrics.density
        val metrics = manager.currentWindowMetrics
        val screen = metrics.bounds
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val hole =
            metrics.windowInsets.displayCutout
                ?.boundingRectTop
                ?.takeUnless { it.isEmpty || abs(it.exactCenterX() - screen.exactCenterX()) > screen.width() * 0.15f }
        if (kind != OverlayKind.Pill) {
            val camera = if (kind == OverlayKind.Banner) BANNER_CAMERA_MIDDLE else ISLAND_CAMERA_MIDDLE
            params.x = 0
            params.y = hole?.let { max(0f, it.exactCenterY() - camera.value * density).roundToInt() } ?: 0
            return IslandFit()
        }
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

/** Where the camera drawn in the ringing card sits, from the top of its window. */
private val BANNER_CAMERA_MIDDLE = 21.dp

/** Where the camera drawn in the open island sits, from the top of its window. */
private val ISLAND_CAMERA_MIDDLE = 21.dp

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

/**
 * The Pocket sheet (2026-12-22): a call on an unlocked phone drops in from the camera as a sheet over the open app and
 * never takes the whole screen. Answer keeps you where you were and folds it into the island; swipe it up to tuck the
 * ringing call into the island; pull it down, or tap it, for the full-screen Poster.
 */
@Composable
fun CallBanner(
    call: LiveCall,
    clue: Clue?,
    onOpen: () -> Unit,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onTuck: () -> Unit = {},
) {
    val g = glassColors
    val name = call.title(LocalContext.current)
    val known = call.contact.name != null
    val header =
        when {
            known -> {
                call.sim?.let { stringResource(R.string.call_ringing_on, it.label) }
                    ?: stringResource(R.string.call_ringing)
            }

            clue?.name != null -> {
                stringResource(R.string.clue_rider, clue.name)
            }

            clue != null -> {
                stringResource(R.string.clue_delivery)
            }

            call.number == null -> {
                stringResource(R.string.ring_tag_private)
            }

            else -> {
                stringResource(R.string.call_not_in_contacts)
            }
        }
    IslandCard(
        ground = sheetGround(g),
        camera = 24.dp,
        cameraTop = 5.dp,
        cameraColor = Color(0xFF111113),
        modifier =
            Modifier
                .pocketDrag(onUp = onTuck, onDown = onOpen)
                .clickable(onClick = onOpen),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                name,
                call.contact.photoUri ?: call.contact.thumbnailUri,
                60.dp,
                initialSize = 26.sp,
                shape = if (known) call.shape.shape else CircleShape,
                ground = if (known) call.colors.ground else g.track,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    header.uppercase(),
                    color = if (known) g.soft else StrangerInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.08.em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    name,
                    Modifier.padding(top = 2.dp),
                    color = g.text,
                    style = BubbleType.headline(24f, 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (known) {
                    call.sim?.let { SimLabel(it, g.soft, Modifier.padding(top = 4.dp)) }
                }
            }
        }
        Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
            IslandButton(
                stringResource(R.string.call_decline),
                EndRed.copy(alpha = if (g.light) 0.12f else 0.2f),
                if (g.light) Color(0xFFB42318) else Color(0xFFFF6B62),
                Modifier.weight(1f),
                onDecline,
                height = 56.dp,
            )
            IslandButton(stringResource(R.string.call_answer), AnswerGreen, Color.White, Modifier.weight(1f), onAnswer, height = 56.dp)
        }
        Grabber(g, stringResource(R.string.pocket_pull_down))
    }
}

/** A light sheet by day, a deep one by night: opaque, so it reads over any app. */
private fun sheetGround(g: GlassColors): Color = if (g.light) Color.White else Color(0xFF171B23)

private val StrangerInk = Color(0xFFB45309)

/** The line under a sheet, and what pulling does. */
@Composable
private fun Grabber(
    g: GlassColors,
    hint: String,
) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Box(Modifier.width(40.dp).height(4.dp).background(g.track, CircleShape))
        Text(hint, color = g.soft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Swipe up for [onUp], pull down for [onDown]. Short drags do nothing, so a tap still taps. */
private fun Modifier.pocketDrag(
    onUp: () -> Unit,
    onDown: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        var pulled = 0f
        detectVerticalDragGestures(
            onDragStart = { pulled = 0f },
            onDragEnd = {
                when {
                    pulled < -24.dp.toPx() -> onUp()
                    pulled > 48.dp.toPx() -> onDown()
                }
            },
        ) { change, by ->
            change.consume()
            pulled += by
        }
    }

/** The island's open shape: a card from edge to edge whose top holds the camera. */
@Composable
private fun IslandCard(
    ground: Color,
    camera: Dp,
    cameraTop: Dp,
    cameraColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = ISLAND_CARD_TOP, bottom = 24.dp)) {
        Column(
            modifier
                .fillMaxWidth()
                .shadow(24.dp, shape, ambientColor = Color(0x40111113), spotColor = Color(0x40111113))
                .clip(shape)
                .background(ground)
                .padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 16.dp),
            content = content,
        )
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = cameraTop)
                .size(camera)
                .background(cameraColor, CircleShape),
        )
    }
}

@Composable
private fun IslandButton(
    text: String,
    ground: Color,
    ink: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    shape: Shape = RoundedCornerShape(24.dp),
    size: TextUnit = 15.sp,
    on: Boolean? = null,
    height: Dp = 48.dp,
) {
    Box(
        modifier
            .then(if (on == null) Modifier else Modifier.semantics { selected = on })
            .squashClickable(Modifier.height(height).clip(shape).background(ground), onClick = onClick),
        Alignment.Center,
    ) {
        Text(text, color = ink, fontSize = size, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** How wide the camera in the island's middle is, and how tall the island is. */
data class IslandFit(
    val gap: Dp = 0.dp,
    val height: Dp = ISLAND_HEIGHT,
)

private val ISLAND_HEIGHT = 34.dp

/** The narrowest the closed island gets, as in the mockup. */
private val ISLAND_WIDTH = 186.dp

/** Black all round the camera hole, so the hole reads as part of the island. */
private val ISLAND_MARGIN = 7.dp

/** How far below the status bar the island reaches, to take a tap. */
private val ISLAND_TOUCH = 12.dp

/** The open island's card starts this far below its window's top. */
internal val ISLAND_CARD_TOP = 4.dp

/**
 * The call on the line, as one black island around the camera: their face on one side of the hole, how long
 * on the other in lime. Tap to go back to the call, hold to open the island in place.
 */
@Composable
fun CallPill(
    call: LiveCall,
    fit: IslandFit,
    onOpen: () -> Unit,
    onExpand: () -> Unit = {},
    onFull: () -> Unit = onOpen,
) {
    val name = call.title(LocalContext.current)
    val elapsed by elapsedSince(call.activeSince)
    val avatar = 24.dp
    val time = if (call.activeSince == null) stringResource(call.phase.label) else clock(elapsed / 1000)
    val back = stringResource(R.string.call_back_to)
    val open = stringResource(R.string.call_island_open)
    Layout(
        content = {
            Avatar(name, call.contact.photoUri ?: call.contact.thumbnailUri, avatar, initialSize = 11.sp)
            Text(
                time,
                color = BubbleColors.Lime,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
            )
        },
        modifier =
            Modifier
                .clip(CircleShape)
                .background(Color.Black)
                // Pull the island down for its controls; tap it to go back to the call.
                .pocketDrag(onUp = {}, onDown = onExpand)
                .combinedClickable(onClickLabel = back, onLongClickLabel = open, onLongClick = onExpand, onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = "$name, $time" }
                .height(fit.height),
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val who = measurables[0].measure(loose)
        val clockText = measurables[1].measure(loose)
        val tall = constraints.minHeight
        val start = 5.dp.roundToPx()
        val end = 10.dp.roundToPx()
        // Both sides as wide as the wider, so the camera stays in the middle.
        val side = maxOf(start + who.width, end + clockText.width) + 8.dp.roundToPx()
        val width = maxOf(side * 2 + fit.gap.roundToPx(), ISLAND_WIDTH.roundToPx())
        layout(width, tall) {
            who.place(start, (tall - who.height) / 2)
            clockText.place(width - end - clockText.width, (tall - clockText.height) / 2)
        }
    }
}

/**
 * The island pulled down (Pocket, 2026-12-22): a sheet with who and how long, End, and the call's buttons, over the app
 * you are in. Swipe it up to tuck it back into the island; pull it down again, or tap Full screen, for the Poster.
 * A button that is on turns solid.
 */
@Composable
fun CallIsland(
    call: LiveCall,
    muted: Boolean,
    speaker: Boolean,
    onCollapse: () -> Unit,
    onOpen: () -> Unit,
    onMute: () -> Unit,
    onSpeaker: () -> Unit,
    onEnd: () -> Unit,
    held: Boolean = false,
    onHold: (() -> Unit)? = null,
) {
    val g = glassColors
    val name = call.title(LocalContext.current)
    val elapsed by elapsedSince(call.activeSince)
    val known = call.contact.name != null
    IslandCard(
        ground = sheetGround(g),
        camera = 16.dp,
        cameraTop = 9.dp,
        cameraColor = Color(0xFF111113),
        modifier = Modifier.pocketDrag(onUp = onCollapse, onDown = onOpen),
    ) {
        Row(
            Modifier.clickable(onClickLabel = stringResource(R.string.call_island_close), onClick = onCollapse),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Avatar(
                name,
                call.contact.photoUri ?: call.contact.thumbnailUri,
                46.dp,
                initialSize = 20.sp,
                shape = if (known) call.shape.shape else CircleShape,
                ground = if (known) call.colors.ground else g.track,
            )
            Column(Modifier.weight(1f)) {
                Text(name, color = g.text, style = BubbleType.headline(20f, 1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 3.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(AnswerGreen, CircleShape))
                    Text(
                        if (call.activeSince == null) stringResource(call.phase.label) else clock(elapsed / 1000),
                        color = if (g.light) Color(0xFF15874F) else Color(0xFF43D38A),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
            Box(
                Modifier.squashClickable(
                    Modifier.size(52.dp).clip(CircleShape).background(EndRed),
                    onClickLabel = stringResource(R.string.call_end),
                    onClick = onEnd,
                ),
                Alignment.Center,
            ) {
                Icon(painterResource(BubbleIcons.EndCall), contentDescription = null, Modifier.size(22.dp), tint = Color.White)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceBetween) {
            SheetButton(stringResource(R.string.call_mute), BubbleIcons.Mute, g, muted, onMute)
            SheetButton(stringResource(R.string.call_speaker), BubbleIcons.Speaker, g, speaker, onSpeaker)
            SheetButton(stringResource(R.string.call_hold), BubbleIcons.Hold, g, held, onHold ?: {}, enabled = onHold != null)
            SheetButton(stringResource(R.string.pocket_full_screen), BubbleIcons.Show, g, null, onOpen)
        }
        Grabber(g, stringResource(R.string.pocket_tuck))
    }
}

/** A rounded square on the sheet with its name under it; solid when it is on. */
@Composable
private fun SheetButton(
    label: String,
    icon: Int,
    g: GlassColors,
    on: Boolean?,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(20.dp)
    val lit = on == true
    Column(
        Modifier
            .width(72.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (on == null) Modifier else Modifier.semantics { selected = on }),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.squashClickable(
                Modifier.size(56.dp).clip(shape).background(if (lit) g.accent else g.track, shape),
                onClickLabel = label,
                onClick = { if (enabled) onClick() },
            ),
            Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = if (lit) g.onAccent else g.text)
        }
        Text(label, color = g.soft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
