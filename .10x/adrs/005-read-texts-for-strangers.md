# ADR-005: bubblePhone reads texts itself, only for a stranger's call

**Status:** Accepted (owner, 2026-12-15) · **Date:** 2026-12-15 · **Feature:** bubblephone · **Author:** 10x-Team (Architect + Security)

Replaces [ADR-003](003-clues-from-bubble.md), and the part of [ADR-004](004-own-signing-key.md) about Bubble trusting this app. bubblePhone keeps its own signing key.

## Context
Two features need texts: naming a stranger from a delivery text, and warning when a code arrives during a stranger's call. ADR-003 had Bubble answer those questions through a private link. The owner wants no sync between the apps if the screens work without it at no real battery or CPU cost.

Two facts make that possible:
- Android's phone role grants the SMS permissions to the app that holds it ([`roles.xml`](https://android.googlesource.com/platform/packages/modules/Permission/+/refs/heads/main/PermissionController/res/xml/roles.xml), `android.app.role.DIALER`).
- Android 17 hides codes from most apps for [three hours](https://developer.android.com/about/versions/17/behavior-changes-17), but trusts the phone role. `SmsManager.SMS_OTP_READING_ROLES` in the Android 37 source lists `ROLE_DIALER`.

## Decision
- bubblePhone declares `READ_SMS` from slice 5 and reads Android's message store directly. It stores no text and never writes to the store.
- **Clue:** one look at the last 3 days of received texts when a stranger rings.
- **Code alert:** watch the store only while a stranger is on the line. Stop when the call ends.
- Bubble's text rules (`smart/`, plain Kotlin) are copied in, as other Bubble code is (ADR-001).
- The app still has no internet permission, and the build fails if it appears.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| Ask Bubble through a private link (ADR-003) | Texts stay in one app | Needs Bubble installed and a release of it, trust between two signing keys, and a phone that lets one app wake the other | More parts for the same two screens |
| Read notifications | No SMS permission | Sees every app's notifications | Far too much access |
| Drop both features | Simplest | Loses the best reasons to use this phone app | The cost of keeping them is small |

## Consequences
- Positive: works without Bubble, or with any other SMS app. Nothing runs between calls.
- Negative: a second app can read every text, so "offline" and "never log" matter more here.
- Negative: it can't know which chats are hidden in Bubble. It therefore shows a text only as a delivery clue, never a person's newest texts.
- Risk: Google Play doesn't list reading texts for phone apps ([policy](https://support.google.com/googleplay/android-developer/answer/10208820)). A Play version needs Google's approval or goes without both features. GitHub installs are not affected.
- The privacy policy says bubblePhone "has no permission to read your texts". It must change before a version with `READ_SMS` is released.
