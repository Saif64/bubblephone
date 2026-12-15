# ADR-002: Fill the phone role, keep Android's stores as the truth, and let Android ring first

**Status:** Accepted · **Date:** 2026-12-15 · **Feature:** bubblephone · **Author:** 10x-Team (Architect + SRE)

## Context
The worst failure is a call that doesn't ring or can't be answered. Android keeps the call log, contacts and blocked numbers, and lets the default phone app replace the call screens and, if it asks, the ringing.

## Decision
- Hold `ROLE_DIALER` with an `InCallService`. `CallHub` is the only class that touches Telecom's `Call`.
- Read and write the system call log, contacts and blocked numbers directly. Room holds only notes, next-time lists, reminders, week numbers, looks and packs.
- Leave out `IN_CALL_SERVICE_RINGING` until slice 4, so Android plays the ringtone while the rest is proven. Slice 4 falls back to the system ringtone on any error.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| Copy calls and contacts into Room | Faster, richer queries | Two truths that drift; private data stored twice | Nothing needs it yet |
| Do our own ringing from the start | Per-person ringing sooner | A first-week bug means missed calls | Too risky first |
| Only draw screens over the built-in dialer | No role needed | Not possible in a supported way | Not possible |

## Consequences
- Positive: switching back to the built-in dialer at any time loses nothing.
- Negative: per-person ringtones, buzz and soft start wait for slice 4.
- Risk: phone makers differ. Slice 1 ends with a checklist on the owner's phone.
