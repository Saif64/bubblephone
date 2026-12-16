# Software engineer · bubblephone

**Built on 2026-12-15:** everything in the spec's 1.0, in one day, at the owner's request. The slice plan was followed for task 1 and then folded together.

## Differs from the plan
- **Ringing is ours already** (ADR-002), because quiet strangers, per-person ringtones and "even on silent" need it.
- **No call screening service.** The app rings itself, so `RingPlan` decides who is quiet. Nothing depends on another app not holding that role.
- **Shapes are drawn here**, not taken from `MaterialShapes`: the pictures' curves are different.
- **Fonts:** names need the adjustable Bricolage the pictures load, with its size axis. The fixed cut Bubble ships is lighter.
- **Banner and pill** were asked for while building. They need "Display over other apps"; without it Android's own show.
- **Settings** opens from the search page. No picture shows a way in.
- **The app icon** was never drawn. It is the answer button with its echoes.

## Changed on 2026-12-16, after the owner's first look
- **The pill became an island.** It is black and sits over the camera hole, which it reads from the display cutout, so the hole looks like part of it. It no longer drags. The status bar lies above every app's overlay and takes touches over it, so the island reaches 12 dp below the status bar, where a tap lands. Android's own green call chip in the status bar is the system's and stays.
- **Photos at full size everywhere**, decoded at the size they are drawn (`rememberPhoto(uri, size)`). The 96 px thumbnail was blurry at 38 dp.
- **Favourite tiles** show the photo in a pill-shaped window, as in picture 13, cropped from the upper part so faces aren't cut.
- **Calls and a person's page** show which way each call went: an outgoing, incoming, missed, declined or blocked icon beside the words.

## Not drawn, kept plain
A second call (Hold and answer, then Switch to), choosing a SIM for another app's call, search results, welcome and permissions.

## Not built
- Merging two calls into a conference, and a list to choose an audio device. Speaker off goes to Bluetooth, then a headset, then the earpiece.
- `*#06#` and other codes a dialer answers itself. Codes for the operator, such as `*121#`, are placed as calls.

## Where to look when something is wrong
| Trouble | File |
|---|---|
| Doesn't ring, or rings when it shouldn't | `ring/RingPlan.kt` (who), `ring/Ringer.kt` (how) |
| Rings but doesn't show | `call/CallService.kt`, `show` |
| Wrong name, photo or colour | `call/CallHub.kt`, `lookUp` |
| A clue or code is missed | `text/TextRules.kt` |
