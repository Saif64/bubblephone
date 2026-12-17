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
| In-app contact editor, intent filters (ADR-007) | In progress |
| Ringing screen against the Incoming board | Next |
| Dialer secret codes (`*#*#...#*#*`) | Next |
| Audio route chooser, merge calls | Next |
| Call island beside the system's own (ADR-008) | Decided, already built |
