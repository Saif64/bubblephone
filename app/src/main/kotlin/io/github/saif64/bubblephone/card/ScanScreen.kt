package io.github.saif64.bubblephone.card

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.PhotoShape
import io.github.saif64.bubblephone.data.ContactDraft
import io.github.saif64.bubblephone.data.ContactWriter
import io.github.saif64.bubblephone.data.Labelled
import io.github.saif64.bubblephone.data.PhotoChange
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the scanner has found. */
sealed interface Scanned {
    /** A card that isn't saved yet. */
    data class Found(
        val card: Card,
    ) : Scanned

    /** A card whose number is already one of your contacts. */
    data class Known(
        val card: Card,
    ) : Scanned

    /** Saved to the phone's contacts just now; [uri] undoes it. */
    data class Saved(
        val card: Card,
        val uri: Uri?,
    ) : Scanned

    /** A code that holds no contact, such as a link. */
    data object NotACard : Scanned
}

/** The scanner with its camera, its saving and its undo. */
@Composable
fun ScanRoute(
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onCall: (String) -> Unit,
) {
    val context = LocalContext.current
    val writer = remember(context) { ContactWriter(context) }
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.CAMERA) }
    var torch by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf<Scanned?>(null) }
    val read = { text: String? ->
        if (scanned == null || scanned == Scanned.NotACard) {
            val card = text?.let(::parseCard)
            scope.launch {
                scanned =
                    when {
                        card == null -> Scanned.NotACard
                        withContext(Dispatchers.IO) { card.numbers.any { writer.contactWithNumber(it) != null } } -> Scanned.Known(card)
                        else -> Scanned.Found(card)
                    }
            }
        }
    }
    // "Not a contact card" goes away by itself, and the camera keeps looking.
    LaunchedEffect(scanned) {
        if (scanned == Scanned.NotACard) {
            delay(NOT_A_CARD_MS)
            scanned = null
        }
    }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { read(withContext(Dispatchers.IO) { readPicture(context.contentResolver, uri) }) }
        }
    ScanScreen(
        scanned = scanned,
        torch = torch,
        top = top,
        bottom = bottom,
        onBack = onBack,
        onTorch = { torch = !torch },
        onPhoto = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onAllow = { ask.launch(Manifest.permission.CAMERA) },
        allowed = allowed,
        onDismiss = { scanned = null },
        onSave = { card ->
            scope.launch {
                val uri =
                    withContext(Dispatchers.IO) {
                        val draft =
                            ContactDraft(
                                name = card.name,
                                numbers = card.numbers.map { Labelled(it, Phone.TYPE_MOBILE) },
                                account = writer.defaultAccount(),
                            )
                        writer.save(null, draft, PhotoChange.None)
                    }
                scanned = Scanned.Saved(card, uri)
            }
        },
        onUndo = { saved ->
            scope.launch {
                withContext(Dispatchers.IO) { saved.uri?.let(writer::delete) }
                scanned = Scanned.Found(saved.card)
            }
        },
        onOpen = onOpen,
        onCall = onCall,
    ) { modifier -> if (allowed) CameraFeed(torch, scanned != null && scanned != Scanned.NotACard, { read(it) }, modifier) }
}

/** The scanner's screen, with the camera passed in so it can be drawn without one. */
@Composable
fun ScanScreen(
    scanned: Scanned?,
    torch: Boolean,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onTorch: () -> Unit,
    onPhoto: () -> Unit,
    onAllow: () -> Unit,
    allowed: Boolean,
    onDismiss: () -> Unit,
    onSave: (Card) -> Unit,
    onUndo: (Scanned.Saved) -> Unit,
    onOpen: (String) -> Unit,
    onCall: (String) -> Unit,
    camera: @Composable (Modifier) -> Unit,
) {
    val g = glassColors
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        camera(Modifier.fillMaxSize())
        // The frame to aim with, and a dim edge around it.
        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension * FRAME_PART
            val corner = Offset((size.width - side) / 2, size.height * FRAME_TOP)
            val frame = RoundRect(Rect(corner, Size(side, side)), CornerRadius(36.dp.toPx()))
            val dim =
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addRoundRect(frame)
                }
            drawPath(dim, Color.Black.copy(alpha = DIM))
            drawPath(Path().apply { addRoundRect(frame) }, Color.White, style = Stroke(3.dp.toPx()))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = top),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            RoundButton(BubbleIcons.Back, stringResource(R.string.back), onBack, Color.White.copy(alpha = 0.18f), Color.White, size = 44.dp)
            Text(
                stringResource(R.string.card_scan),
                Modifier.weight(1f),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            RoundButton(
                if (torch) BubbleIcons.FlashOff else BubbleIcons.Flash,
                stringResource(if (torch) R.string.card_torch_off else R.string.card_torch_on),
                onTorch,
                if (torch) Color.White else Color.White.copy(alpha = 0.18f),
                if (torch) Color.Black else Color.White,
                size = 44.dp,
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                scanned,
                transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith (fadeOut() + slideOutVertically { it / 3 }) },
                contentKey = { it?.javaClass },
                label = "scanned",
            ) { now ->
                when (now) {
                    null, Scanned.NotACard -> {
                        Aim(now == Scanned.NotACard, allowed, onPhoto, onAllow)
                    }

                    is Scanned.Found -> {
                        Result(
                            now.card,
                            g,
                            stringResource(R.string.card_new),
                            onDismiss,
                            stringResource(R.string.card_save),
                            BubbleIcons.AddPerson,
                        ) {
                            onSave(now.card)
                        }
                    }

                    is Scanned.Known -> {
                        Result(
                            now.card,
                            g,
                            stringResource(R.string.card_known),
                            onDismiss,
                            stringResource(R.string.card_open),
                            BubbleIcons.UserCheck,
                        ) {
                            onOpen(now.card.numbers.first())
                        }
                    }

                    is Scanned.Saved -> {
                        Saved(now, g, onOpen, onCall) { onUndo(now) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Aim(
    notACard: Boolean,
    allowed: Boolean,
    onPhoto: () -> Unit,
    onAllow: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(
                when {
                    !allowed -> R.string.card_camera_needed
                    notACard -> R.string.card_not_a_card
                    else -> R.string.card_aim
                },
            ),
            Modifier
                .padding(horizontal = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = Color.White,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!allowed) {
                PillButton(
                    stringResource(R.string.card_allow_camera),
                    onAllow,
                    Color.White,
                    Color.Black,
                    icon = BubbleIcons.Camera,
                    height = 50.dp,
                )
            }
            PillButton(
                stringResource(R.string.card_from_photo),
                onPhoto,
                Color.White.copy(alpha = 0.18f),
                Color.White,
                icon = BubbleIcons.Photo,
                height = 50.dp,
            )
        }
    }
}

/** The card the code holds, with the two choices. */
@Composable
private fun Result(
    card: Card,
    g: GlassColors,
    badge: String,
    onDismiss: () -> Unit,
    action: String,
    @DrawableRes icon: Int,
    onAction: () -> Unit,
) {
    Panel(g) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Avatar(card.name.ifBlank { card.numbers.first() }, null, 56.dp, shape = PhotoShape.Cookie.shape)
            Column(Modifier.weight(1f)) {
                Text(card.name.ifBlank { card.numbers.first() }, style = BubbleType.headline(24f).copy(color = g.text), maxLines = 2)
                Text(card.numbers.joinToString(" · "), Modifier.padding(top = 4.dp), color = g.soft, fontSize = 14.sp)
            }
            Text(
                badge,
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(g.track)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = g.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
            PillButton(
                stringResource(R.string.card_not_now),
                onDismiss,
                g.button,
                g.text,
                Modifier.weight(1f),
                height = 52.dp,
                border = g.edge,
            )
            PillButton(action, onAction, g.accent, g.onAccent, Modifier.weight(1f), icon, 52.dp, side = 12.dp)
        }
    }
}

/** Saved, with a way to call, open or take it back. */
@Composable
private fun Saved(
    saved: Scanned.Saved,
    g: GlassColors,
    onOpen: (String) -> Unit,
    onCall: (String) -> Unit,
    onUndo: () -> Unit,
) {
    val card = saved.card
    val number = card.numbers.first()
    Panel(g) {
        Box {
            Avatar(card.name.ifBlank { number }, null, 72.dp, shape = PhotoShape.Cookie.shape)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(26.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(g.accent),
                Alignment.Center,
            ) {
                Icon(painterResource(BubbleIcons.Check), contentDescription = null, Modifier.size(16.dp), g.onAccent)
            }
        }
        Text(
            card.name.ifBlank { number },
            Modifier.padding(top = 12.dp),
            style = BubbleType.headline(26f).copy(color = g.text, textAlign = TextAlign.Center),
        )
        Text(
            stringResource(if (saved.uri != null) R.string.card_saved else R.string.card_save_failed),
            Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = g.soft,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.card_open), {
                onOpen(number)
            }, g.button, g.text, Modifier.weight(1f), BubbleIcons.People, 52.dp, border = g.edge, side = 12.dp)
            PillButton(stringResource(R.string.menu_call), {
                onCall(number)
            }, g.accent, g.onAccent, Modifier.weight(1f), BubbleIcons.Call, 52.dp, side = 12.dp)
        }
        if (saved.uri != null) {
            PillButton(
                stringResource(R.string.card_undo),
                onUndo,
                Color.Transparent,
                g.soft,
                Modifier.padding(top = 6.dp),
                BubbleIcons.Undo,
                44.dp,
                14.sp,
            )
        }
    }
}

@Composable
private fun Panel(
    g: GlassColors,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(32.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(g.ground)
            .glass(g, shape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

private const val NOT_A_CARD_MS = 2500L
private const val FRAME_PART = 0.68f
private const val FRAME_TOP = 0.2f
private const val DIM = 0.45f
