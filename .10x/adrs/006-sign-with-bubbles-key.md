# ADR-006: bubblePhone is signed with bubble's key

**Status:** Accepted · **Date:** 2026-12-16 · **Feature:** bubblephone · **Author:** 10x-Team (DevOps + Security)

Replaces the signing part of [ADR-004](004-own-signing-key.md). The rest of ADR-004 stands.

## Context
The owner wants the two apps signed with one key, because they belong together. ADR-004 had turned this down because one leaked or lost key would then hit both apps.

## Decision
- bubblePhone is signed with the same key as bubble.
- The release workflow reads bubble's secret names (`BUBBLE_KEYSTORE_BASE64`, `BUBBLE_KEYSTORE_PASSWORD`, `BUBBLE_KEY_ALIAS`, `BUBBLE_KEY_PASSWORD`). GitHub secrets belong to one repository, so the owner adds the same four values to this repository too.
- Without the secrets a tag still publishes a release, with an unsigned APK named `-unsigned` and a note that says Android won't install it. Running the Release workflow again on the tag replaces it with the signed APK.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| Keep bubblePhone's own key (ADR-004) | A leak or loss hits one app | Two keys to keep | The owner prefers one key for related apps |
| Sign the first release with a temporary key | The APK installs at once | A later signed APK can't update over it; people would have to uninstall | Worse than waiting for the secrets |

## Consequences
- Positive: one key to keep; a plain `signature` permission works between the two apps if it is ever needed.
- Negative: a leaked or lost key now affects both apps. Keep the keystore backed up offline.
- Risk: an unsigned release can't be installed. Set the secrets before tagging, or re-run the workflow right after.
