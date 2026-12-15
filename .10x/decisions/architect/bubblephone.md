# Principal architect · bubblephone

**ADRs:** 001, 002, 004, 005 (which replaces 003).

**Slice 1:** `CallService` → `CallHub` → `CallActivity`, plus `Keypad`. No Room, call log or screening yet.

**Failure modes:** role refused (explain, offer again); a permission refused (keypad still works, names don't show); the call ends while a screen opens (close it); full-screen notifications turned off (fall back to the heads-up notification and say so in the app).
