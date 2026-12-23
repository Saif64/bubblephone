# ADR-016: iOS 27 call layout by share of the screen, the information card, and filled call icons

**Status:** Accepted
**Date:** 2026-12-23
**Feature:** ios27-call-card
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
1.4.0 shrank the caller's photo to a small circle while calling and placed the buttons by fixed dp from the bottom, so
on the owner's phone they sat lower than in his iOS 27 pictures. He asked for iOS 27's positions and sizes exactly, the
person large, the iOS information card, and filled icons. He approved a preview of the screen on 23 Dec.

## Decision
- Place the call screens by shares of the screen measured from his pictures (`Spot`): in-call keys 19.8% of the width
  at 20/50/80% across, rows at 71.9% and 86.5% of the height, labels 6.3% below; incoming keys at 71.5%, the track at
  86.6%. Only a tall navigation bar or a status bar moves them.
- The person is the main thing: cut-out or photo up to 90% of the width, at most 1.6 screen pixels per photo pixel,
  fading behind the card.
- The information card (10.2-89.9% W, 42.3-62.2% H) shows what the phone already has, most useful first: delivery
  text, wanted to say, birthday within a week, last call's note, last call. Pure `callFacts` picks them; nothing with
  the owner's words or a text's sender shows on a locked phone. Its round button opens the notes; the island's black
  row shows the first fact.
- Filled icons for call surfaces only, from Google's Material Icons (Apache 2.0), as vector drawables (`CallIcons`).

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|-------------|------|------|---------|
| Keep dp from the bottom inset | Simple | Positions differ from iOS on every phone size | The owner asked for iOS's places |
| `material-icons-extended` | Every icon | Adds a large library | Sixteen drawables are enough |
| Keep the person at 1.25x | Sharpest | Half the width on a 720 px contact photo | The owner approved the larger look |

## Consequences
### Positive
- Positions match his pictures within 1% at his phone's size; the card brings back what matters during a call.
### Negative
- A 720 px contact photo is drawn up to 1.6x, a little softer than 1.25x.
### Risks
- Very large fonts or a short screen: the cards scroll and the person gives way to the small face below 150 dp of room.
