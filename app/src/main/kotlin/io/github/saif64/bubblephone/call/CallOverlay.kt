package io.github.saif64.bubblephone.call

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.design.AnswerGreen
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.text.Clue
import java.time.ZoneId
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
            val phrases = remember { Phrases(this@CallOverlay.window, ZoneId.systemDefault()) }
            // Turning the phone moves the camera, so the island follows it.
            val turned = LocalConfiguration.current.orientation
            val fit = remember(turned) { place(kind, params) }
            LaunchedEffect(fit) { if (view.isAttachedToWindow) manager.updateViewLayout(view, params) }
            BubbleTheme(theme()) {
                GrowFromCamera {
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
                                    fact =
                                        info[call.id]?.let { side ->
                                            val now = System.currentTimeMillis()
                                            factCards(
                                                callFacts(side, call.contact.birthday, false, false, phrases.dateOf(now)),
                                                phrases,
                                                now,
                                            ).firstOrNull()
                                        },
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

/**
 * Each island window grows out of the camera on a spring, as the Dynamic Island does: wider before taller, settling
 * without a visible bounce. The spring is an estimate of iOS's, not measured from it.
 */
@Composable
private fun GrowFromCamera(content: @Composable () -> Unit) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = GROW_DAMPING, stiffness = GROW_STIFFNESS)) }
    Box(
        Modifier.graphicsLayer {
            val k = grow.value
            scaleX = GROW_FROM_X + (1f - GROW_FROM_X) * k
            scaleY = GROW_FROM_Y + (1f - GROW_FROM_Y) * k
            alpha = (k * 2f).coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(0.5f, 0f)
        },
    ) { content() }
}

private const val GROW_DAMPING = 0.8f
private const val GROW_STIFFNESS = 420f
private const val GROW_FROM_X = 0.4f
private const val GROW_FROM_Y = 0.2f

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
    // iOS 27: the ringing call is the island grown wide, black by day and by night, with red and green on the right.
    IslandCard(
        ground = Color.Black,
        camera = 24.dp,
        cameraTop = 5.dp,
        cameraColor = CameraInk,
        modifier =
            Modifier
                .pocketDrag(onUp = onTuck, onDown = onOpen)
                .clickable(onClick = onOpen),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                name,
                call.contact.photoUri ?: call.contact.thumbnailUri,
                54.dp,
                initialSize = 22.sp,
                shape = CircleShape,
                ground = if (known) call.colors.ground else IslandKey,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    header,
                    color = if (known) IslandSoft else StrangerInk,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    name,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IslandRound(stringResource(R.string.call_decline), CallIcons.End, EndRed, Color.White, onDecline)
            IslandRound(stringResource(R.string.call_answer), CallIcons.Answer, AnswerGreen, Color.White, onAnswer)
        }
    }
}

/** A round island button with no name under it, as on iOS; its name is still read out. */
@Composable
private fun IslandRound(
    label: String,
    icon: Int,
    ground: Color,
    ink: Color,
    onClick: () -> Unit,
    on: Boolean? = null,
    enabled: Boolean = true,
) {
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .then(if (on == null) Modifier else Modifier.semantics { selected = on })
            .squashClickable(
                Modifier.size(ISLAND_ROUND).clip(CircleShape).background(ground),
                onClickLabel = label,
                onClick = { if (enabled) onClick() },
            ).semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), tint = ink)
    }
}

private val ISLAND_ROUND = 54.dp

/** iOS's island colours: grey words, dark grey keys, its green for the time. */
private val IslandSoft = Color(0xFF98989F)
private val IslandKey = Color(0xFF2C2C2E)
private val IslandGreen = Color(0xFF30D158)
private val CameraInk = Color(0xFF111113)

private val StrangerInk = Color(0xFFB45309)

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
    // Sized from the owner's iOS 27 picture of the open island: 14 dp from the screen's sides, 22 dp inside.
    val shape = RoundedCornerShape(40.dp)
    Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = ISLAND_CARD_TOP, bottom = 24.dp)) {
        Column(
            modifier
                .fillMaxWidth()
                .shadow(24.dp, shape, ambientColor = Color(0x40111113), spotColor = Color(0x40111113))
                .clip(shape)
                .background(ground)
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 21.dp),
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
                color = IslandGreen,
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
    /** The first thing the information card would show, for the black row under the keys. */
    fact: FactCard? = null,
) {
    val name = call.title(LocalContext.current)
    val elapsed by elapsedSince(call.activeSince)
    val known = call.contact.name != null
    // iOS 27: black, the face, name and time, one row of round keys, and a row for what needs you.
    IslandCard(
        ground = Color.Black,
        camera = 16.dp,
        cameraTop = 9.dp,
        cameraColor = CameraInk,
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
                54.dp,
                initialSize = 20.sp,
                shape = CircleShape,
                ground = if (known) call.colors.ground else IslandKey,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (call.activeSince == null) stringResource(call.phase.label) else clock(elapsed / 1000),
                    color = IslandSoft,
                    fontSize = 19.sp,
                    maxLines = 1,
                    style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
                )
            }
            Box(
                Modifier.squashClickable(
                    Modifier.size(44.dp).clip(CircleShape),
                    onClickLabel = stringResource(R.string.pocket_full_screen),
                    onClick = onOpen,
                ),
                Alignment.Center,
            ) {
                Icon(painterResource(CallIcons.Info), contentDescription = null, Modifier.size(28.dp), tint = IslandSoft)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.SpaceBetween) {
            val speakerLabel = stringResource(R.string.call_speaker)
            IslandRound(
                speakerLabel,
                CallIcons.Speaker,
                if (speaker) Color.White else IslandKey,
                if (speaker) Color.Black else Color.White,
                onSpeaker,
                on = speaker,
            )
            IslandRound(
                stringResource(R.string.call_hold),
                CallIcons.Hold,
                if (held) Color.White else IslandKey,
                if (held) Color.Black else Color.White,
                onHold ?: {},
                on = held,
                enabled = onHold != null,
            )
            IslandRound(
                stringResource(R.string.call_mute),
                CallIcons.Mute,
                IslandKey,
                if (muted) EndRed else Color.White,
                onMute,
                on = muted,
            )
            IslandRound(stringResource(R.string.call_more), CallIcons.More, IslandKey, Color.White, onOpen)
            IslandRound(stringResource(R.string.call_end), CallIcons.End, EndRed, Color.White, onEnd)
        }
        val row: Triple<Int, String, Pair<String, () -> Unit>>? =
            when {
                held && onHold != null -> {
                    Triple(
                        CallIcons.Hold,
                        stringResource(R.string.call_on_hold),
                        stringResource(R.string.call_resume) to onHold,
                    )
                }

                fact != null -> {
                    Triple(fact.icon, fact.short, stringResource(R.string.fact_view) to onOpen)
                }

                else -> {
                    null
                }
            }
        if (row != null) {
            // The info row: only when something needs you, as iOS shows a birthday or a booking there.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 21.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(33.dp))
                    .background(IslandRow)
                    .padding(start = 20.dp, end = 11.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(row.first), contentDescription = null, Modifier.size(24.dp), tint = Color.White)
                Text(
                    row.second,
                    Modifier.weight(1f),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier.squashClickable(Modifier.height(44.dp).clip(CircleShape).background(Color.White), onClick = row.third.second),
                    Alignment.Center,
                ) {
                    Text(
                        row.third.first,
                        Modifier.padding(horizontal = 20.dp),
                        color = Color.Black,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private val IslandRow = Color(0xFF2C2C2E)
