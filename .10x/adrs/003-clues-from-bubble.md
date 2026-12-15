# ADR-003: Bubble answers questions about texts; bubblePhone never reads them

**Status:** Accepted, to be confirmed against Google Play's policy before slice 5 · **Date:** 2026-12-15 · **Feature:** bubblephone · **Author:** 10x-Team (Architect + Security)

## Context
Two features need texts: naming a stranger from a delivery text, and warning when a code arrives during a stranger's call. Google Play lists no permission to read texts for a default phone app. It has an exception for caller ID and spam apps, but that needs a review and is described as temporary.

## Decision
- Bubble, which already holds the SMS role, gets a small provider guarded by a `signature` permission. Android grants it only to apps signed with the same certificate, without asking the user.
- bubblePhone can ask two things: "is this number in a recent delivery text?" (answer: sender, time, the text) and "did a code just arrive?" (answer: sender and time, never the digits).
- Without Bubble, both features are off and Settings says so.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| bubblePhone asks to read SMS | Works without Bubble | Not listed for phone apps on Google Play; a second app with every text | Too much access for two features |
| Read notifications | No SMS permission | Sees every app's notifications | Far too much access |
| Drop both features | Simplest | Loses the best reasons to use the two apps together | Kept, but last to need it |

## Consequences
- Positive: the texts stay in one app, and neither app goes online.
- Negative: both apps must be signed with the same certificate, and Bubble needs a release first.
- Risk: Google Play may still object to passing the match on. Installs from GitHub are not affected.
