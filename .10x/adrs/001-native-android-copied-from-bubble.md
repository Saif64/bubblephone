# ADR-001: Native Android app, separate from Bubble, with Bubble's design code copied in

**Status:** Accepted · **Date:** 2026-12-15 · **Feature:** bubblephone · **Author:** 10x-Team (Architect + Staff Engineer)

## Context
A phone app must fill Android's default phone role and stay reliable. It should look and feel related to Bubble and bubbleMail.

## Decision
- A separate app and repo, `io.github.saif64.bubblephone`: Kotlin, Compose, one `:app` module, hand-wired `AppGraph`, minSdk 33, the same toolchain versions as Bubble v2.1.0, except Gradle and Roborazzi, which started on newer ones.
- Design files are copied from Bubble when a screen needs them, not shared through a library. bubbleMail does the same.
- Material's Expressive shapes come from `MaterialShapes` in material3 1.5.0, the version Bubble already uses. They are experimental and need an opt-in.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| A feature inside Bubble | One app | Two default roles in one app; one crash stops texts and calls | Too much at stake together |
| Shared design library | No drift | Publishing and versioning for three apps | Look again if the same fix is made three times |
| Flutter | One codebase for iOS | iOS is out of scope, and the phone role is native code anyway | No gain |

## Consequences
- Positive: fast start, known tools, each app changes freely.
- Negative: a fix in copied code is made in up to three places.
- Risk: an update changes the experimental shapes. They are used in one file, so one file changes.
