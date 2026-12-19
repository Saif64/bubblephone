# ADR-012: The ringing screen is one glass capsule, and every caller gets a kind

**Status:** Accepted
**Date:** 2026-12-19
**Feature:** ringing screen rethink
**Author:** 10x-Team (Architect + Senior Engineer)

## Context
The owner said the ringing screen looked bad for unknown callers and every other case. Six looks were drawn for ten caller cases in light and dark (board "bubblePhone ringing screen, six ways"); he picked option 6, "Fluid cloud", and asked that saved contacts with and without a photo look strong in it.

## Decision
- Everything about the caller sits in one frosted capsule: the header, the SIM, a tag, the name or number, one line, the note and the delivery clue. The rest is the aurora sky, in the caller's colour or grey for a stranger.
- A saved contact with a photo gets the photo across the top two thirds, fading into the sky, with the capsule under the face. Without a photo their first letter stands large in their shape and colour, settling in on the expressive spring.
- `CallerKind` sorts every call: Known, Locked, New, Seen, Delivery, Spam, Private, Short. `kindOf()` in CallScreens works it out from what the app already knows (contact, number, past calls, clue, lock). A stranger's capsule shows its kind as a tag and icon, so no caller lands on an empty screen.
- Decline is one tap on a red pill. Answer is a knob slid at least 80% along the dock, so a pocket never answers; TalkBack answers with a tap. The knob hops right once on arrival to show the way.
- A second call shows who is on the line and offers Decline, Hold and answer, and End and answer.
- Possible spam (owner's yes, 2026-12-19) comes from this phone's call log only: `spamTries()` in `ring/SpamSignal.kt` flags a stranger who rang at least 3 times in the last day, every call missed, with no talk or call from you ever. A delivery text naming the number wins over it. It only tags the screen; it doesn't block or silence anything.
- Nothing loops: the letter's spring and the knob's hop run once, so the screen rests and costs no frames while it rings.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|-------------|------|------|---------|
| Keep the swipe-up cookie button | Known gesture | Looked the same for every kind of caller | The owner picked the dock |
| A spam tag from a list | Catches known spammers | Needs a network list; the app has no internet permission | Not built; the owner chose the local signal below |
| Network name from the prefix | More to show for a new number | Bangladesh has number porting, so the prefix can be wrong | Left out |

## Consequences
- The ringing goldens change; the README's ringing pictures are re-taken from them.
- `call_swipe_up` is gone; new strings start with `ring_`.
