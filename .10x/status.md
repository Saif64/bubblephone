# bubblePhone · status

**Updated:** 2026-12-17 · **Phase:** 4, finishing 1.0 on `feat/mockup-gaps`

| Phase | State |
|---|---|
| 0 Brainstorming | All 23 screens approved |
| 1 Strategy | Done: build, free, no internet |
| 2 Design | ADR-001 to ADR-005 (003 superseded) |
| 3 Planning | Slice order in the spec; slice 1 plan in `plans/` |
| 4 Implementation | All 23 screens, the banner and the call pill. Notes in `decisions/sde/bubblephone.md` |
| 5 Verification | Checked on an Android 17 emulator. **The owner's phone is next:** the table in slice 1, task 6 |
| 6 Delivery | Privacy policy is live. Release workflow is ready; **the owner will create the key and add the secrets on their personal PC: ask them, see `handoff.md`** |

## 2026-12-17: finishing 1.0 (owner: "finish all features", "save contact, edit contacts should be also there")
Branch `feat/mockup-gaps`, one PR to main.

| Task | State |
|---|---|
| Home card for a stranger, Calls missed badge | Done |
| Dial pad: place line, last calls, SIM hint, save link | Done |
| In-app contact editor, intent filters (ADR-007) | Done, screenshots and `FilledTest` pass |
| Ringing screen against the Incoming board | Done: photo case follows the board; no photo keeps the echoing name of screens 7, 18, 21 |
| Dialer secret codes (`*#*#...#*#*`) | Done, needs the default-dialer role on a phone |
| Keypad search and number keys, lighter on CPU | Done (see `decisions/sde/contact-editor.md`) |
| Audio route chooser, merge calls | Not built: not in the approved boards. Speaker already falls back to Bluetooth |
| Call island beside the system's own (ADR-008) | Decided, already built |

## 2026-12-17 evening: 1.0 design round (ADR-009)
Branch `feat/v1-design-round`, PR #4: green icon, no pink, tabs B, mix on-call, Home widgets, long-press sheet,
smooth motion and predictive back, settings for widgets and remembered keys. Ringing screen unchanged.
Next: merge on green CI, debug APK from CI; the owner pushes the `v1.0.0` tag and adds the signing secrets.

## v1.0.1 (17 Dec 2026)

Floating keypad button and hero flights into the person page (ADR-011). Own signing key recorded (ADR-010). PR #5.

## v1.1.0 (18 Dec 2026)

Glass redesign that follows light and dark: in-call, ringing, Home photo stack and widgets, Calls as people with a
week strip, profile at a glance, stranger screens on glass. A note saved with a call comes back on that person's next
call (LastNoteTest). No pink, coral, salmon or peach in any palette. PR #6. The owner merges and pushes `v1.1.0`.

## v1.2.0 (19 Dec 2026)

Ringing screen rebuilt as Fluid cloud (ADR-012): one glass capsule over the caller's sky, a photo across the top or
a large letter in their shape, and a tag and large mark for every stranger (new, seen before, delivery, possible
spam, hidden, company, locked). Possible spam comes from the phone's own call log only. Decline is a tap, answer
slides along the dock, and a second call offers decline, hold and answer, or end and answer. PR #7. The owner merges
and pushes `v1.2.0`.

## v1.3.0 (22 Dec 2026)

Pocket and Poster (ADR-013). Unlocked: calls drop in as a Pocket sheet over the open app, answering folds it into the
island, and pulling the island down opens a call sheet with End, Mute, Speaker, Hold and Full screen. Locked, or opened
full screen: the Poster, with the photo or the caller's colour filling the screen, the name large, Remind me, Decline and
Message above an iOS-style slide to answer, and glass round buttons while you talk. The owner merges and pushes `v1.3.0`.

## v1.4.1 (23 Dec 2026)

Calling and during a call, a contact's photo is again the main thing on the screen: the cut-out person stands large and
sharp between the name and the notes, or, before a cut-out exists, the sharp photo itself, large with its edges fading
into the blur (never stretched, at most 1.25x). The incoming screen uses the same large photo in place of the circle.
Calls you make now get their cut-out too, once per photo, a moment after the call screen settles. The person moves up
and shrinks smoothly when the notes grow, and gives way to the small face when the keys are open. The day veil is
lighter (0.3 to 0.42 white), so the photo's colours show. Positions and sizes follow the owner's iOS 27 pictures as shares of
the screen (ADR-016), the person runs up to 90% of the width, the iOS information card shows a delivery text, what you
wanted to say, a birthday, the last note or the last call, and every call surface has filled icons.

## v1.4.0 (23 Dec 2026)

Incoming call in iOS 27's layout, from the owner's pictures (ADR-015): name centred and large, the person sharp on a
blur of their photo, Message, Decline and Remind me in a row, a wide slide to answer with a big cream knob. Photos are
never stretched to fill the screen again: the photo is the blurred ground, and the face, found with Android's own face
detector, shows sharp at most 1.25x. The person also stands in front of the name, cut out on the phone by MediaPipe's
selfie model through LiteRT once after a call (ML Kit's version was dropped: it adds the internet permission). Screenshot
tests cover a small contact photo, a tall portrait, a wide photo with the person off-centre, a close-up, a group, a
landscape and a real photo with its cut-out. During a call, also as on iOS 27: the face and time over the name at the
top left, six round glass buttons (Sound, Hold, Mute, More, End, Keypad), with Add, Text and Later under More; the
island and its sheets are black with round keys. LiteRT's native library is packed for 64-bit Arm only, and CI now
builds the minified release. The owner merges and pushes `v1.4.0`.

## v1.3.1 (22 Dec 2026)

Sharp Poster photos (ADR-014): a photo set in bubblePhone keeps a large uncut copy for the full screen, and a photo
too small to fill the screen sharply sits sharp at the top over a blurred copy of itself. Screenshot `poster_full`
covers the full-size path; the face goldens cover the small-photo path. The owner merges and pushes `v1.3.1`.

## v1.5.0 (2026-12-26): every caller's photo fills the screen
- The owner asked for every incoming call to be full screen like iOS, with no small photo. iOS itself shows a contact's old small photo small unless a Contact Poster was made; bubblePhone fills the screen with any photo instead.
- `fillOf`/`FillPhoto`: the photo starts at the top behind the name and reaches down behind the buttons. It is enlarged up to 2.5 times (more only when needed to fill the width), cut at the sides around the faces, and two or more faces side by side hold the enlargement down so everyone stays in. One Catmull-Rom enlargement with light sharpening; where the photo runs out it carries on in its own edge colours (averaged edge rows, softened), never a dark blur. Light shades only behind the top words and the controls. In a call the face rises so the card never covers the chin.
- The flower is gone; contacts without a photo show their colour with a centred initial.
- Soft by nature: photos under about 400 px across (enlarged about 3x or more). A square 720 px photo covers about 70% of the height; a 470 px one about half, the rest in its own colours.
- Goldens use real Unsplash photos at contact sizes (credits in app/src/test/resources/faces/CREDITS.md).
