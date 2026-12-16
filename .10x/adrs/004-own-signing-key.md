# ADR-004: bubblePhone has its own signing key, and Bubble trusts it by certificate

**Status:** Superseded: the key by [ADR-006](006-sign-with-bubbles-key.md), the part about Bubble's provider by [ADR-005](005-read-texts-for-strangers.md) · **Date:** 2026-12-15 · **Feature:** bubblephone · **Author:** 10x-Team (DevOps + Security)

Replaces the signing part of [ADR-003](003-clues-from-bubble.md). The rest of ADR-003 stands.

## Context
ADR-003 needed both apps signed with the same certificate so Bubble's provider could stay closed to every other app. That would have tied bubblePhone to Bubble's key, and to whatever key Bubble uses on Google Play.

Android can also grant a permission to apps whose certificate is on a list: the `knownSigner` protection flag with `android:knownCerts`, from API 31. Both apps need Android 13 (API 33) or newer.

## Decision
- bubblePhone is signed with its own key, as bubbleMail is. The key lives with the owner and in this repo's Actions secrets.
- Bubble's provider uses `protectionLevel="signature|knownSigner"` and lists bubblePhone's certificate SHA-256 in `knownCerts`.
- Releases are GitHub Releases built from a tag. Setup and steps are in `RELEASING.md`.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| Sign with Bubble's key | Works with a plain `signature` permission | One leaked or lost key takes both apps; ties their Google Play keys together | More risk for nothing |
| Let Google create the key on Google Play | Google keeps it safe | GitHub and Play installs couldn't update each other | Decide again if it goes on Google Play |

## Consequences
- Positive: each app's key stands alone. Bubble's Google Play key can be chosen freely.
- Negative: Bubble must ship the certificate's digest before the link works, and again if bubblePhone gets a second certificate, such as one from Google Play.
- Risk: debug builds have another certificate. Add the debug digest to Bubble's debug build only, never to its release.
