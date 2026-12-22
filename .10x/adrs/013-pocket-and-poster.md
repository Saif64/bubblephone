# ADR-013: Calls come in as a Pocket sheet when unlocked, and as a Poster on a locked phone

**Status:** Accepted
**Date:** 2026-12-22
**Feature:** call screens rethink (board "bubblePhone call screens, four new ideas")
**Author:** 10x-Team (Architect + Senior Engineer)

## Context
The owner asked for a whole new idea for the ringing and in-call screens, not a restyle of Fluid cloud. Four ideas were
drawn (Pocket, Thumb hub, Thread, Big tiles); he picked Pocket for an unlocked phone. For the full screen, three options
were drawn in the spirit of iOS 27's glass; he picked Poster, turned down a fully translucent refinement, and asked for
an iOS-style slide to answer with Decline above it.

## Decision
- **Pocket (unlocked, over other apps):** a ringing call drops in from the camera as a sheet with the photo or letter,
  the name, the SIM, Decline and Answer. Answering keeps you in the app you were in; the sheet folds into the island.
  Swipe the sheet up to tuck the ringing call into the island; pull it down or tap it for the full screen.
- **Island:** tap it to open the full screen; pull it down (or hold it) for the Pocket call sheet: who, how long, End,
  Mute, Speaker, Hold and Full screen. Swipe the sheet up to tuck it away again. The sheet follows the app's light,
  dark or automatic theme.
- **Poster (locked phone, and the call opened full screen):** a saved contact's photo fills the screen behind a still
  gradient, and the name stands large over two lines. Without a photo the caller's colour fills it, with the letter large
  in their shape. A stranger keeps the glass sky with a tag of their kind and the number large.
- Ringing Poster: the note or delivery clue on a glass card, then Remind me, Decline and Message in a row, then the
  slide to answer (80% of the track). Remind me declines and sets a reminder for an hour from now. Message shows the
  text replies. A second call keeps Decline, Hold and answer, and End and answer.
- In-call Poster: SIM and time pills, the name, the call on hold, keys pressed last time and the notes, then glass round
  buttons (Mute, Speaker or Sound, Keypad, Hold, Add, Later, Text) and a red End.
- Battery: nothing is blurred and nothing loops. Glass is a tint with a hairline edge over still pictures and
  gradients. The in-call photo is decoded once at 420 dp.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|-------------|------|------|---------|
| Thumb hub, Thread, Big tiles | Each a new idea | Owner preferred Pocket | Not picked |
| Pocket grown, Tinted calm full screens | Closer to the sheet | Owner preferred Poster | Not picked |
| Fully translucent Poster with a one-time blurred photo | Softer | Owner said the first Poster was better | Turned down |

## Consequences
- Ringing, in-call, banner and island goldens change.
- New strings: `ring_remind_me`, `ring_message`, `pocket_pull_down`, `pocket_tuck`, `pocket_full_screen`.
- Version 1.3.0 (10300).
