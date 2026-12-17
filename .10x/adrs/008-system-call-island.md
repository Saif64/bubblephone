# ADR-008: bubblePhone's island sits beside the phone's own, it can't replace it

**Status:** Accepted · **Date:** 2026-12-17 · **Feature:** call-island · **Author:** 10x-Team (Architect)

## Context
The owner asked to replace the phone's built-in island (Samsung's Now Bar, Xiaomi's and OnePlus's pills, Android 16's call chip) with bubblePhone's, if possible.

## Decision
- Those are drawn by SystemUI, which no app can change or hide. Hiding them needs a system or root app.
- bubblePhone keeps its own island as an overlay where the user allows "Display over other apps" (as built on 2026-12-16).
- It feeds the system's own one: the ongoing call is a `CallStyle` notification with `setRequestPromotedOngoing(true)`, so on Android 16 and later the status bar chip and Live Update show bubblePhone's call, with its name and timer.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| Hide the system chip | One island | Not possible without system privileges | Not possible |
| Drop our overlay island | No double island | Loses the design the owner approved | The owner wants ours |

## Consequences
- On a phone with its own island, both show during a call. The overlay can be turned off in Android's settings for bubblePhone.
