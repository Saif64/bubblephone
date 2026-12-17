# SDE: v1 design round (2026-12-17)

Branch `feat/v1-design-round`, PR #4. See ADR-009.

- Icon green; pink removed from call palettes and the night theme (ink and lime night).
- Tabs B; on-call "mix" screen: big photo with a ring, a contact without a photo keeps its letters.
- Home widget tiles: `home/Glance.kt` (birthdays, drift, week), `home/Widgets.kt`; `Contact.birthday`.
- Long-press sheet: `app/RowMenu.kt`; `squashClickable` gained `onLongClick`. Call it with `onClick =` named:
  a third positional argument binds `onLongClick`.
- Motion and predictive back in `app/Shell.kt` (`screenMotion`, `topOf`), call stages in `call/CallScreens.kt`.
- Settings: "Widgets on Home", "Remember keys I press in calls" and "Forget the keys I pressed".
- Tests: `home/GlanceTest.kt`, `call/KeyMemoryTest.kt`; goldens re-recorded.
- Not testable here: predictive back feel, Bluetooth names, merge, proximity. Needs the owner's phone.
