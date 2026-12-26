package io.github.saif64.bubblephone.call

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.telecom.PhoneAccountHandle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.data.ContactInfo
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.testing.MOCKUP
import io.github.saif64.bubblephone.testing.PHONE_SMALL
import io.github.saif64.bubblephone.testing.SAIF_PHONE
import io.github.saif64.bubblephone.testing.snap
import io.github.saif64.bubblephone.text.ArrivedCode
import io.github.saif64.bubblephone.text.Clue
import io.github.saif64.bubblephone.text.Sms
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.graphics.Color as AColor

/** The call screens with the mockups' own content, at the mockups' own size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = MOCKUP)
class CallScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val handle = PhoneAccountHandle(android.content.ComponentName("a", "b"), "1")
    private val personal = Sim(handle, "Personal", 0)
    private val work = Sim(handle, "Work", 1)
    private val busy = listOf("Can't talk, in a meeting", "I'll call at six")
    private val strangerReplies = listOf("Leave it with the guard", "Who is this?")

    @Test
    fun violet_18() =
        ringing("Rafi", CallPalette.Violet, RingingWords("Incoming call", "You said you would call at six.", null, busy), sim = work)

    @Test
    fun sky_19() =
        ringing(
            "Nusrat",
            CallPalette.Sky,
            RingingWords("Incoming call", "You talked today, for 12 minutes.", null, listOf("On my way", "Call you tonight")),
            PhotoShape.Cookie,
            "nusrat",
        )

    @Test
    fun mint_21() =
        ringing("ছোট মামা", CallPalette.Mint, RingingWords("Incoming call", "You last talked yesterday, for 8 minutes.", null, busy))

    @Test
    fun forest_22() =
        ringing(
            "Bhaiya",
            CallPalette.Forest,
            RingingWords("Incoming call", "It's 3:41 at night in Toronto.", null, listOf("Is everything ok?", "I'll call at six")),
            PhotoShape.Clover,
            "bhaiya",
        )

    @Test
    fun amber_23() =
        ringing(
            "Ammu",
            CallPalette.Amber,
            RingingWords("Incoming call", "Ask about Thursday's check-up.", null, busy),
            PhotoShape.Flower,
            "ammu-flower",
        )

    @Test
    fun coral_07() =
        ringing(
            "Ammu",
            CallPalette.Ocean,
            RingingWords(
                "Incoming call",
                withKind("Mobile", "You last talked yesterday, for 24 minutes."),
                "Ask about Thursday's check-up",
                busy,
            ),
        )

    @Test
    fun stranger() =
        ringing(
            null,
            CallPalette.Sky,
            RingingWords("Incoming call", "Called 3 times before, not saved.", null, strangerReplies, kind = CallerKind.Seen),
        )

    @Test
    fun stranger_new() =
        ringing(null, CallPalette.Sky, RingingWords("Incoming call", "First time calling", null, strangerReplies, kind = CallerKind.New))

    @Test
    fun stranger_new_night() =
        ringing(
            null,
            CallPalette.Sky,
            RingingWords("Incoming call", "First time calling", null, strangerReplies, kind = CallerKind.New),
            mode = ThemeMode.Night,
        )

    @Test
    fun possibleSpam() =
        ringing(
            null,
            CallPalette.Sky,
            RingingWords(
                "Incoming call",
                "Rang 4 times today and hung up each time.",
                null,
                listOf("Who is this?"),
                kind = CallerKind.Spam,
            ),
            number = "01977000431",
            sim = work,
        )

    @Test
    fun privateNumber() =
        ringing(
            null,
            CallPalette.Sky,
            RingingWords("Incoming call", "They hid their number, so you can't call or text back.", kind = CallerKind.Private),
            number = null,
            title = "Private number",
        )

    @Test
    fun shortNumber() =
        ringing(
            null,
            CallPalette.Sky,
            RingingWords("Incoming call", "Short numbers are usually a company or a service.", kind = CallerKind.Short),
            number = "16999",
            sim = work,
        )

    @Test
    fun locked() =
        ringing(
            "Someone you know",
            CallPalette.Ocean,
            RingingWords("Incoming call", "Unlock to see who it is", "Unlock to see your note", busy, kind = CallerKind.Locked),
            locked = true,
        )

    @Test
    fun secondCall() =
        ringing(
            "Rafi",
            CallPalette.Violet,
            RingingWords("Incoming call", "Nusrat goes on hold if you answer.", null, busy, onLine = "Nusrat"),
            sim = work,
            onEndAndAnswer = {},
        )

    @Test
    fun photo_night() =
        ringing(
            "Nusrat",
            CallPalette.Sky,
            RingingWords("Incoming call", "You talked today, for 12 minutes.", "Ask about the flat", busy),
            PhotoShape.Cookie,
            "nusrat",
            mode = ThemeMode.Night,
        )

    // The photo checks for 1.4.0: real-world shapes of photo, each with the faces Android's detector would report.

    /** Android's 720 px contact photo: sharp in a circle, never blown up. */
    @Test
    fun photo_small() = poster(scene(720, 720) { face(it, 0f, 0f, 720f) })

    /** A tall phone portrait: head and shoulders from the upper part. */
    @Test
    fun photo_tall() = poster(scene(1080, 1920) { face(it, 140f, 260f, 800f) })

    /** A wide photo with the person off to the right: the circle follows the face. */
    @Test
    fun photo_wide_off_centre() = poster(scene(1920, 1080) { face(it, 1180f, 140f, 640f) })

    /** A face close-up: the whole photo in the circle, not a crop of a nose. */
    @Test
    fun photo_close_up() = poster(scene(1080, 1080) { face(it, -410f, -380f, 1900f) })

    /** A group: everyone kept, in a soft square. */
    @Test
    fun photo_group() =
        poster(
            scene(1920, 1080) {
                face(it, 60f, 260f, 560f)
                face(it, 680f, 230f, 560f)
                face(it, 1300f, 260f, 560f)
            },
        )

    /** No person, a landscape: a 4:3 picture from the middle. */
    @Test
    fun photo_no_person() = poster(landscape())

    /** The same photo before its cut-out is made, or with no clear person: the sharp circle. */
    @Test
    fun photo_real_circle() = poster(astronaut(), name = ASTRONAUT)

    /** A red and orange photo by day: the blur behind reads warm grey, never pink. */
    @Test
    fun photo_red_night() = poster(scene(720, 720, 0xFFE8452C.toInt(), 0xFFF08A24.toInt()) { face(it, 60f, 60f, 600f) }, ThemeMode.Night)

    @Test
    fun letter_night() =
        ringing(
            "Rafi",
            CallPalette.Violet,
            RingingWords("Incoming call", "You said you would call at six.", null, busy),
            mode = ThemeMode.Night,
        )

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun longName_360x800_font130() =
        ringing(
            "Mohammad Abdur Rahman Chowdhury",
            CallPalette.Sky,
            RingingWords("Incoming call", "You last talked yesterday, for 8 minutes.", null, busy),
            fontScale = 1.3f,
        )

    @Test
    fun onCall_20() =
        compose.snap(mode = ThemeMode.Night) {
            OnCallScreen(
                title = "Nusrat",
                call = call("Nusrat", CallPalette.Sky).copy(phase = Phase.Active),
                timer = "06:20",
                chip = null,
                on = emptySet(),
                off = emptySet(),
                held = null,
                keys = emptyList(),
                routes = PHONE_SPEAKER,
                route = AudioRoute.Speaker,
                onControl = {},
                onRoute = {},
                onSwap = {},
                onMerge = {},
                onPressAgain = {},
                onLater = {},
                onEnd = {},
                notes = { NotesCard(emptyList(), "Dinner on Friday, 8 pm. Bring dessert", {}, {}, key = 1) },
            )
        }

    @Test
    fun onCall_08() =
        compose.snap(mode = ThemeMode.Night) {
            OnCallScreen(
                title = "Ammu",
                call = call("Ammu", CallPalette.Ocean).copy(phase = Phase.Active),
                timer = "04:12",
                chip = null,
                on = emptySet(),
                off = emptySet(),
                held = null,
                keys = emptyList(),
                routes = PHONE_SPEAKER,
                route = AudioRoute.Earpiece,
                onControl = {},
                onRoute = {},
                onSwap = {},
                onMerge = {},
                onPressAgain = {},
                onLater = {},
                onEnd = {},
                notes = {
                    NotesCard(
                        listOf(NextTime(1, "a", "Ask about Thursday's check-up", true)),
                        "Third floor. Bring the old reports",
                        {},
                        {},
                        key = 1,
                    )
                },
            )
        }

    /** The InCall board as drawn: the pack chip, a call on hold, the keys from last time and Galaxy Buds in use. */
    @Test
    fun inCall_board() =
        compose.snap(mode = ThemeMode.Night) {
            OnCallScreen(
                title = "Bank helpline",
                call = call("Bank helpline", CallPalette.Ocean).copy(phase = Phase.Active),
                timer = "04:12",
                chip = "6 min left on your pack",
                on = emptySet(),
                off = emptySet(),
                held = HeldCall("Rafi", "1:05", canMerge = true),
                keys = listOf(KeyPress('2', 0), KeyPress('1', 3_000), KeyPress('4', 2_000)),
                routes =
                    listOf(
                        RouteOption(AudioRoute.Earpiece),
                        RouteOption(AudioRoute.Speaker),
                        RouteOption(AudioRoute.Bluetooth, "Galaxy Buds"),
                    ),
                route = AudioRoute.Bluetooth,
                onControl = {},
                onRoute = {},
                onSwap = {},
                onMerge = {},
                onPressAgain = {},
                onLater = {},
                onEnd = {},
                ring = 0.62f,
            )
        }

    /** A saved contact's real photo in the call's shape, with the ring, and nothing else on the line. */
    @Test
    fun onCall_photo() =
        compose.snap(mode = ThemeMode.Night) {
            OnCallScreen(
                title = "Nusrat",
                call = call("Nusrat", CallPalette.Sky).copy(phase = Phase.Active),
                timer = "02:48",
                chip = null,
                on = setOf(CallControl.Mute),
                off = emptySet(),
                held = null,
                keys = emptyList(),
                routes = PHONE_SPEAKER,
                route = AudioRoute.Earpiece,
                onControl = {},
                onRoute = {},
                onSwap = {},
                onMerge = {},
                onPressAgain = {},
                onLater = {},
                onEnd = {},
                photo = photoIn("nusrat"),
                ring = 0.35f,
            )
        }

    /** The same on a small phone with large text: the picture shrinks or steps aside, and End call stays in reach. */
    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun onCall_photo_360x800_font130() =
        compose.snap(1.3f, ThemeMode.Night) {
            OnCallScreen(
                title = "Nusrat",
                call = call("Nusrat", CallPalette.Sky).copy(phase = Phase.Active),
                timer = "02:48",
                chip = "6 min left on your pack",
                on = emptySet(),
                off = emptySet(),
                held = HeldCall("Rafi", "1:05", canMerge = false),
                keys = emptyList(),
                routes = PHONE_SPEAKER,
                route = AudioRoute.Earpiece,
                onControl = {},
                onRoute = {},
                onSwap = {},
                onMerge = {},
                onPressAgain = {},
                onLater = {},
                onEnd = {},
                photo = photoIn("nusrat"),
                ring = 0.35f,
            )
        }

    @Test
    fun stranger_09() = ringing(null, CallPalette.Sky, clued)

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun stranger_360x800_font130() = ringing(null, CallPalette.Sky, clued, fontScale = 1.3f)

    private val clued =
        RingingWords(
            "Incoming call",
            replies = listOf("Leave it with the guard", "Who is this?"),
            kind = CallerKind.Delivery,
            clue =
                Clue(
                    Sms("City Courier", "Your parcel is out for delivery. Rider Karim, 01000 482 019, will call you.", 0),
                    "Karim",
                ),
            clueTime = "10:12",
        )

    @Test
    fun codeAlert_10() =
        compose.snap(mode = ThemeMode.Night) {
            CodeAlertScreen("01000 615 203", "1:52", ArrivedCode("My Bank", "482913"), false, {}, {}, {}, {})
        }

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun codeAlert_360x800_font130() =
        compose.snap(
            1.3f,
            ThemeMode.Night,
        ) { CodeAlertScreen("01000 615 203", "1:52", ArrivedCode("My Bank", "482913"), true, {}, {}, {}, {}) }

    @Test
    fun afterCall_11() = compose.snap { AfterCallScreen("01000 482 019", "2 min", "22 December", "Karim", {}, {}, {}, {}, {}, {}) }

    @Test
    fun afterCall_night() =
        compose.snap(mode = ThemeMode.Night) { AfterCallScreen("01000 482 019", "2 min", "22 December", null, {}, {}, {}, {}, {}, {}) }

    @Test
    fun banner() =
        compose.snap(mode = ThemeMode.Night) {
            CallBanner(call("Nusrat", CallPalette.Sky), null, {}, {}, {})
        }

    @Test
    fun pill() =
        compose.snap(mode = ThemeMode.Night) {
            CallPill(call("Nusrat", CallPalette.Violet).copy(phase = Phase.Dialing), IslandFit(gap = 26.dp), {})
        }

    @Test
    fun island() =
        compose.snap(mode = ThemeMode.Night) {
            CallIsland(
                call("Ammu", CallPalette.Ocean).copy(phase = Phase.Dialing),
                muted = false,
                speaker = true,
                onCollapse = {},
                onOpen = {},
                onMute = {},
                onSpeaker = {},
                onEnd = {},
            )
        }

    private fun ringing(
        name: String?,
        palette: CallPalette,
        words: RingingWords,
        shape: PhotoShape = PhotoShape.Cookie,
        photoFrom: String? = null,
        sim: Sim = personal,
        fontScale: Float = 1f,
        mode: ThemeMode = ThemeMode.Night,
        number: String? = "01000482019",
        title: String? = null,
        onEndAndAnswer: (() -> Unit)? = null,
        locked: Boolean = false,
    ) = compose.snap(fontScale, mode) {
        val call = call(name, palette).copy(shape = shape, sim = sim, number = number)
        RingingScreen(
            title ?: name ?: number ?: "",
            call,
            photoFrom?.let(::photoIn),
            words,
            {},
            {},
            {},
            onEndAndAnswer,
            locked = locked,
            onRemind = {}.takeIf { words.kind != CallerKind.Locked && words.kind != CallerKind.Private },
        )
    }

    private fun call(
        name: String?,
        palette: CallPalette,
    ) = LiveCall(1, "01000482019", ContactInfo(name), personal, Phase.Ringing, null, palette, PhotoShape.Cookie)

    /** A face cut from the first mockups, with their pink turned blue, and where the detector would find it. */
    private fun photoIn(name: String): PosterPhoto {
        val bitmap = BitmapFactory.decodeFile("src/test/resources/faces/$name.png")
        return posterPhotoOf(bitmap, listOf(faceAt(0f, 0f, bitmap.width.toFloat())), SCREEN)
    }

    /** Where a test face drawn at ([x], [y]) and [size] px wide has its eyes, as Android's detector reports them. */
    private fun faceAt(
        x: Float,
        y: Float,
        size: Float,
    ) = Face(x + size * FACE_X, y + size * FACE_Y, size * FACE_EYES)

    private class Scene(
        val bitmap: Bitmap,
        val canvas: Canvas,
        val faces: MutableList<Face> = mutableListOf(),
    )

    /** A [w] x [h] photo on a soft room-coloured ground, with faces drawn by [draw]. */
    private fun scene(
        w: Int,
        h: Int,
        from: Int = 0xFF8FB3D9.toInt(),
        to: Int = 0xFF3E5F7E.toInt(),
        draw: (Scene) -> Unit,
    ): PosterPhoto {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val sc = Scene(bitmap, Canvas(bitmap))
        val ground =
            Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), from, to, Shader.TileMode.CLAMP)
            }
        sc.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), ground)
        draw(sc)
        return posterPhotoOf(bitmap, sc.faces, SCREEN)
    }

    private fun face(
        sc: Scene,
        x: Float,
        y: Float,
        size: Float,
    ) {
        val img = BitmapFactory.decodeFile("src/test/resources/faces/nusrat.png")
        sc.canvas.drawBitmap(img, null, Rect(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt()), Paint(Paint.FILTER_BITMAP_FLAG))
        sc.faces += faceAt(x, y, size)
    }

    /** A 1600 x 1200 landscape with no one in it: sky, sun and two hills. */
    private fun landscape(): PosterPhoto {
        val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawRect(
            0f,
            0f,
            1600f,
            1200f,
            Paint().apply {
                shader =
                    LinearGradient(0f, 0f, 0f, 800f, 0xFF6FA8DC.toInt(), 0xFFE8D9A8.toInt(), Shader.TileMode.CLAMP)
            },
        )
        c.drawCircle(1150f, 380f, 110f, Paint().apply { color = 0xFFFFE7A3.toInt() })
        c.drawOval(-300f, 700f, 1100f, 1700f, Paint().apply { color = 0xFF3F7D5B.toInt() })
        c.drawOval(600f, 760f, 2000f, 1800f, Paint().apply { color = 0xFF2C5E45.toInt() })
        return posterPhotoOf(bitmap, emptyList(), SCREEN)
    }

    /** The astronaut photo from scikit-image (NASA, public domain), 512 px, with where its face is. */
    private fun astronaut(): PosterPhoto {
        val bitmap = BitmapFactory.decodeFile("src/test/resources/faces/astronaut.png")
        return posterPhotoOf(bitmap, listOf(Face(223f, 122f, 45f)), SCREEN)
    }

    /**
     * A [w] x [h] photo like the owner's contact photos: the astronaut drawn at each of [at] (left, top, size), on a
     * warm ground, with the faces where the detector would find them.
     */
    private fun people(
        w: Int,
        h: Int,
        vararg at: Triple<Float, Float, Float>,
    ): PosterPhoto {
        val img = BitmapFactory.decodeFile("src/test/resources/faces/astronaut.png")
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawRect(
            0f,
            0f,
            w.toFloat(),
            h.toFloat(),
            Paint().apply {
                shader =
                    LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF8A5A3C.toInt(), 0xFF2E3A4A.toInt(), Shader.TileMode.CLAMP)
            },
        )
        val faces =
            at.map { (x, y, size) ->
                c.drawBitmap(img, null, Rect(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt()), Paint(Paint.FILTER_BITMAP_FLAG))
                val k = size / 512f
                Face(x + 223f * k, y + 122f * k, 45f * k)
            }
        return posterPhotoOf(bitmap, faces, SCREEN)
    }

    /**
     * A drawn portrait [w] x [h] px, sharp at any size: a person whose eyes are [eyes] px apart at ([fx], [fy]), on a
     * sky, or on white with a white shirt when [white]. Drawn, not photographed, so the goldens show the app's own
     * crop and sharpness, not a soft test picture.
     */
    private fun portrait(
        w: Int,
        h: Int,
        fx: Float,
        fy: Float,
        eyes: Float,
        white: Boolean = false,
    ): PosterPhoto {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val sky =
            if (white) {
                Paint().apply { color = AColor.rgb(246, 246, 244) }
            } else {
                Paint().apply {
                    shader =
                        LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF7FB2E5.toInt(), 0xFFE9D8B4.toInt(), Shader.TileMode.CLAMP)
                }
            }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), sky)
        val e = eyes
        val shirt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (white) AColor.rgb(250, 250, 250) else AColor.rgb(46, 84, 120) }
        c.drawRoundRect(fx - e * 3.4f, fy + e * 2.6f, fx + e * 3.4f, h + e, e * 2.2f, e * 2.2f, shirt)
        val skin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.rgb(196, 140, 104) }
        c.drawRect(fx - e * 0.6f, fy + e * 1.4f, fx + e * 0.6f, fy + e * 2.9f, skin)
        c.drawOval(fx - e * 1.15f, fy - e * 1.45f, fx + e * 1.15f, fy + e * 2.0f, skin)
        val hair = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.rgb(48, 34, 28) }
        c.drawArc(fx - e * 1.3f, fy - e * 1.75f, fx + e * 1.3f, fy + e * 0.9f, 180f, 180f, true, hair)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.rgb(30, 24, 22) }
        c.drawCircle(fx - e / 2f, fy, e * 0.11f, ink)
        c.drawCircle(fx + e / 2f, fy, e * 0.11f, ink)
        ink.strokeWidth = e * 0.08f
        ink.style = Paint.Style.STROKE
        c.drawArc(fx - e * 0.45f, fy + e * 0.6f, fx + e * 0.45f, fy + e * 1.2f, 20f, 140f, false, ink)
        return posterPhotoOf(bitmap, listOf(Face(fx, fy, e)), SCREEN)
    }

    /** A tall portrait, as the contact editor keeps since 1.4.2: it fills the screen. */
    private fun tall() = portrait(1440, 2560, 720f, 700f, 120f)

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_incoming() = poster(tall(), ThemeMode.Night, "Ammu")

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_calling() = talking(tall(), ThemeMode.Night, name = "Ammu", facts = listOf(LAST_CALL))

    /** A white photo: the shade behind the words keeps them readable. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_white_incoming() = poster(portrait(1440, 2560, 720f, 720f, 120f, white = true), ThemeMode.Night, "Nusrat")

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_white_calling() =
        talking(portrait(1440, 2560, 720f, 720f, 120f, white = true), ThemeMode.Night, name = "Nusrat", facts = listOf(LAST_CALL))

    /** A 1440 x 1920 copy saved by 1.3.1 to 1.4.1 still fills the screen. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_older_copy() = talking(portrait(1440, 1920, 700f, 520f, 110f), ThemeMode.Night, name = "Karim", facts = listOf(BIRTHDAY))

    /** A close-up: while it rings the face sits under the name; in a call it rises so the card never covers the chin. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_close_up_incoming() = poster(portrait(1440, 2560, 720f, 1000f, 230f), ThemeMode.Night, "Nusrat")

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_close_up_calling() =
        talking(portrait(1440, 2560, 720f, 1000f, 230f), ThemeMode.Night, name = "Nusrat", facts = listOf(LAST_CALL))

    /** The face high in the photo: the photo moves down so the head stays under the name. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_face_high() = poster(portrait(1440, 2560, 720f, 260f, 110f), ThemeMode.Night, "Rafi")

    /** A wide photo: a picture about as wide as it is tall around the face, filling the width. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_full_wide() = talking(portrait(2560, 1440, 1280f, 560f, 120f), ThemeMode.Night, name = "Bhaiya", facts = listOf(LAST_CALL))

    /** A usual 720 px contact photo, square, one face: enlarged about 1.6 times to fill the width. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_fill_720_incoming() = poster(portrait(720, 720, 360f, 300f, 70f), ThemeMode.Night, "Ammu")

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_fill_720_calling() = talking(portrait(720, 720, 360f, 300f, 70f), ThemeMode.Night, name = "Ammu", facts = listOf(LAST_CALL))

    /** A 720 px close-up, the face filling most of it. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_fill_close_up_720_incoming() = poster(portrait(720, 720, 360f, 330f, 150f), ThemeMode.Night, "Nusrat")

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_fill_close_up_720_calling() =
        talking(portrait(720, 720, 360f, 330f, 150f), ThemeMode.Night, name = "Nusrat", facts = listOf(LAST_CALL))

    /** A 300 px photo, as old contacts have: it fills the screen, and shows soft. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_fill_300_incoming() = poster(people(300, 300, Triple(0f, 0f, 300f)), ThemeMode.Night, "Karim")

    /** Contacts with no photo: their colour, with the initial whole in the middle. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_no_photo_incoming() =
        ringing("Rafi", CallPalette.Violet, RingingWords("Incoming call", "You said you would call at six.", null, busy))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_no_photo_calling() = talkingNoPhoto("Rafi")

    /** Two people, faces off the middle, at 470 px, as the owner's mother's photo is. */
    private fun twoAt470() = people(470, 470, Triple(-20f, 40f, 300f), Triple(150f, 150f, 300f))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_group_calling() = talking(twoAt470(), ThemeMode.Night, name = "Ammu", facts = listOf(LAST_CALL))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_group_incoming() = poster(twoAt470(), ThemeMode.Night, "Ammu")

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_single() =
        talking(people(470, 470, Triple(-21f, -21f, 512f)), ThemeMode.Night, name = "Nusrat", facts = listOf(LAST_CALL))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_wide() = talking(people(1280, 720, Triple(640f, 80f, 640f)), ThemeMode.Night, name = "Bhaiya", facts = listOf(BIRTHDAY))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_tall() = poster(people(720, 1280, Triple(40f, 60f, 640f)), ThemeMode.Night, "Karim")

    /** A tiny photo still fills the screen; it is the one that shows soft. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_tiny() = talking(people(160, 160, Triple(0f, 0f, 160f)), ThemeMode.Night, name = "Rafi", facts = listOf(LAST_CALL))

    /** Two faces far apart in a wide photo: both stay in the picture. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_flower_far_apart() =
        talking(people(1600, 600, Triple(0f, 40f, 520f), Triple(1080f, 40f, 520f)), ThemeMode.Night, name = "Team")

    /** A long name shrinks to fit, then ends in "..."; a Bangla name falls back to the phone's bold font. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_long_name() = talking(twoAt470(), ThemeMode.Night, name = "Muhammad Abdullah Al Mamun Chowdhury", facts = listOf(LAST_CALL))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_bangla_name() = talking(twoAt470(), ThemeMode.Night, name = "আম্মু", facts = listOf(LAST_CALL))

    /** The photo in the flower, sharp to its edge. */
    @Test
    fun talking_photo_night() = talking(astronaut(), ThemeMode.Night)

    /** A small stored photo stays as large as it stays sharp. */
    @Test
    fun talking_small_photo_night() = talking(photoIn("nusrat"), ThemeMode.Night, name = "Nusrat")

    @Test
    fun talking_notes_night() = talking(astronaut(), ThemeMode.Night, notes = true)

    /** The keys open: the person steps aside for the small face at the top left. */
    @Test
    fun talking_keypad_night() = talking(astronaut(), ThemeMode.Night, keypad = true)

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_talking_photo_night() = talking(astronaut(), ThemeMode.Night)

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_talking_notes_night() = talking(astronaut(), ThemeMode.Night, notes = true)

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_incoming_photo_night() = poster(astronaut(), ThemeMode.Night, ASTRONAUT)

    /** The open island with a call on hold, so its info row shows, as in the owner's picture. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_island() =
        compose.snap(mode = ThemeMode.Night) {
            CallIsland(
                call("Eileen Collins", CallPalette.Ocean).copy(phase = Phase.Held),
                muted = true,
                speaker = true,
                onCollapse = {},
                onOpen = {},
                onMute = {},
                onSpeaker = {},
                onEnd = {},
                held = true,
                onHold = {},
            )
        }

    /** The card's round button pressed: the notes for this call, with a button back to the card. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_card_pressed_night() = talking(astronaut(), ThemeMode.Night, notes = true, facts = listOf(LAST_CALL), noting = true)

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_card_last_call_night() = talking(astronaut(), ThemeMode.Night, notes = true, facts = listOf(LAST_CALL))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_card_delivery_night() = talking(astronaut(), ThemeMode.Night, notes = true, facts = listOf(DELIVERY))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_card_wanted_night() = talking(astronaut(), ThemeMode.Night, notes = true, facts = listOf(WANTED))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_card_birthday_night() = talking(astronaut(), ThemeMode.Night, notes = true, facts = listOf(BIRTHDAY))

    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_card_note_night() = talking(astronaut(), ThemeMode.Night, notes = true, facts = listOf(LAST_NOTE))

    /** The island's black row with the card's first fact, as the owner's Birthday and View picture. */
    @Test
    @Config(qualifiers = SAIF_PHONE)
    fun saif_island_fact() =
        compose.snap(mode = ThemeMode.Night) {
            CallIsland(
                call("Eileen Collins", CallPalette.Ocean).copy(phase = Phase.Active),
                muted = false,
                speaker = true,
                onCollapse = {},
                onOpen = {},
                onMute = {},
                onSpeaker = {},
                onEnd = {},
                fact = BIRTHDAY,
            )
        }

    private fun talkingNoPhoto(name: String) =
        talking(null, ThemeMode.Night, name = name, facts = listOf(LAST_CALL), palette = CallPalette.Violet)

    private fun talking(
        photo: PosterPhoto?,
        mode: ThemeMode,
        name: String = ASTRONAUT,
        notes: Boolean = false,
        keypad: Boolean = false,
        facts: List<FactCard> = emptyList(),
        noting: Boolean = false,
        palette: CallPalette = CallPalette.Sky,
    ) = compose.snap(mode = mode) {
        OnCallScreen(
            title = name,
            call = call(name, palette).copy(phase = Phase.Active),
            timer = "01:24",
            chip = null,
            on = if (keypad) setOf(CallControl.Keypad) else emptySet(),
            off = emptySet(),
            held = null,
            keys = emptyList(),
            routes = PHONE_SPEAKER,
            route = AudioRoute.Earpiece,
            onControl = {},
            onRoute = {},
            onSwap = {},
            onMerge = {},
            onPressAgain = {},
            onLater = {},
            onEnd = {},
            onKey = if (keypad) ({ _ -> }) else null,
            photo = photo,
            facts = facts,
            noting = noting,
            notes =
                if (notes) {
                    {
                        NotesCard(
                            emptyList(),
                            "Ask about the launch date",
                            {},
                            {},
                            key = 1,
                            last = "Bring the flight plan" to "Your note from the call on Monday 21 December",
                        )
                    }
                } else {
                    null
                },
        )
    }

    /** A saved contact ringing with [photo]: the ringing screen as Saif sees it on a locked phone. */
    private fun poster(
        photo: PosterPhoto,
        mode: ThemeMode = ThemeMode.Night,
        name: String = "Nusrat Jahan",
    ) = compose.snap(mode = mode) {
        RingingScreen(
            name,
            call(name, CallPalette.Sky),
            photo,
            RingingWords("mobile", "You talked today, for 12 minutes.", null, busy),
            {},
            {},
            {},
            null,
            onRemind = {},
        )
    }

    private companion object {
        /** The owner's phone, 1182 x 2576 px, which decides whether a photo fills the screen. */
        val SCREEN = IntSize(1182, 2576)

        val LAST_CALL =
            FactCard(
                CallIcons.Answer,
                "Last call",
                "12 minutes",
                from = "Mon",
                to = "Today",
                fromDetail = listOf("21 Dec · 6:20 PM", "You called"),
                toDetail = listOf("23 Dec · 2:05 PM", "This call"),
                short = "Talked on Monday 21 December, 12 minutes",
            )
        val DELIVERY =
            FactCard(
                CallIcons.Delivery,
                "From a text · Delivery",
                "Rahim",
                from = "Text",
                to = "This call",
                fromDetail = listOf("1:48 PM", "Pathao"),
                toDetail = listOf("Check before you share"),
                short = "Probably your parcel rider, Rahim",
            )
        val WANTED =
            FactCard(
                CallIcons.Note,
                "You wanted to say",
                "Ask about the launch date and the crew dinner",
                fromDetail = listOf("And 2 more things"),
                short = "You wanted to say something",
            )
        val BIRTHDAY =
            FactCard(
                CallIcons.Birthday,
                "Birthday · from their contact card",
                "Saturday",
                fromDetail = listOf("Saturday 26 December", "Turns 70"),
                short = "Birthday Saturday",
            )
        val LAST_NOTE =
            FactCard(
                CallIcons.Note,
                "Your note · Mon 21 Dec",
                "Bring the flight plan and the old reports",
                short = "Your note from the call on Monday 21 December",
            )

        // Where the eyes sit in the test faces: middle of the eyes at 48% across and 49% down, 17% apart.
        const val FACE_X = 0.48f
        const val FACE_Y = 0.49f
        const val FACE_EYES = 0.17f

        // The real photo's own subject, so a real person is never shown under a made-up name.
        const val ASTRONAUT = "Eileen Collins"
        val PHONE_SPEAKER = listOf(RouteOption(AudioRoute.Earpiece), RouteOption(AudioRoute.Speaker))
    }
}
