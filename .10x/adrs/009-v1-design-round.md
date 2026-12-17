# ADR-009: The 1.0 design round: motion, predictive back, widgets and the long-press sheet

**Status:** Accepted
**Date:** 2026-12-17
**Feature:** v1-design-round
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
The owner approved a second design round for 1.0: tabs B, a green icon, no pink anywhere (night included), the
"mix" on-call screen (big photo with a ring), Home cards as at-a-glance widget tiles, a long-press sheet on calls
and people, and settings extras. The ringing screen stays as it was. Late in the round they asked for smooth,
"Claude Duet like" motion and predictive back.

## Decision
- **Screen stack on one seekable transition.** `Shell` keeps its own back stack (a list of routes). The shown
  screen is `topOf(stack)`, driven by a `SeekableTransitionState` and `rememberTransition(...).AnimatedContent`.
  `PredictiveBackHandler` (only when the stack has more than one screen) seeks the transition with the gesture's
  progress, commits with `back()` and on cancel animates back to the shown screen. The manifest sets
  `enableOnBackInvokedCallback`.
- **One motion language.** Emphasized easing `CubicBezier(0.2, 0, 0, 1)`, 400 ms moves, 160 ms fades. A deeper
  screen comes in from a fifth of the width while the old one drifts back a twelfth; going back, the leaving
  screen follows the swipe edge, scales to 0.9, rounds its corners to 32 dp and fades last. The keypad rises from
  the bottom. Call stages cross-fade with a slight scale (420 ms). List rows use `animateItem`.
- **Widgets are pure functions.** `home/Glance.kt` computes birthdays, people drifting away and the week in calls
  from data already loaded (`PhoneState`, contact birthdays). `home/Widgets.kt` only draws. A setting hides them.
- **Long-press is one bottom sheet** (`app/RowMenu.kt`) used by Calls and People rows. Block goes through the
  existing `BlockDialog`; delete only exists for a call (`CallHistory.delete`).
- **Remembered keys can be turned off.** `Settings.keepKeys` gates `KeyMemory.keep` in `CallHub`; turning it off
  or tapping Forget clears the store.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|-------------|------|------|---------|
| Navigation Compose with its predictive back | Ready-made back stack and animations | Replaces the app's small route list, new dependency, bigger change at release time | Too much churn for 1.0; the seekable transition gives the same gesture |
| Plain `AnimatedContent` + `BackHandler` | Simplest | Back jumps at the end, no preview while swiping | Owner asked for predictive back |
| Widgets as App Widgets on the launcher | Real home-screen widgets | Needs RemoteViews/Glance, a receiver and update scheduling | The ask was tiles on the app's Home; launcher widgets can come later |
| Long-press as a dropdown menu | Less code | Small targets, no room for call buttons per SIM or remind chips | The approved board is a sheet |

## Consequences
### Positive
- One place owns screen motion; new screens get it for free.
- Widgets cost no extra queries beyond contact birthdays, read with the contacts.
### Negative
- The custom stack has to keep its own saveable state (`SaveableStateProvider` per route).
### Risks
- Predictive back feel can only be judged on a real phone (Android 14+ with gesture navigation).
- Robolectric goldens cover still frames only, not the motion.

## Dependencies
- Compose `SeekableTransitionState` and `PredictiveBackHandler` (activity-compose).
