# ADR-011: Pictures fly into the person's page, and the keypad button floats alone

**Status:** Accepted
**Date:** 2026-12-17
**Feature:** v1.0.1
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
For 1.0.1 the owner asked that opening an item fly from where it sits into its page, like a Flutter `Hero` and as bubble already does, and that the keypad button be a plain floating button with no faded band around it.

## Decision
- The screens sit in a `SharedTransitionLayout`. `design/Hero.kt` follows bubble's: `heroBounds(key)` shares bounds between a row's picture and the person page's header, which grow and cross-fade on the screen's own 400 ms emphasized curve, or linearly with the finger in a back swipe, so predictive back scrubs the flight too.
- Only the row pressed flies: `heroPick(id)` notes it on finger-down and `heroFrom(key, id)` turns the flight on for that one picture, so a person shown twice on a screen (two calls) flies from the one tapped.
- Sources: Calls rows, Home's missed card and today's pills, People and Search rows. Target: the photo header, or the coloured header without a photo (the same colour as the letter circle).
- The bottom fade in `TabsFrame` is gone. The button keeps a small crisp shadow; the first-run swipe hint sits on its own small pill.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|-------------|------|------|---------|
| `sharedElement` on the photo alone | Exact same pixels fly | A letter circle has no matching picture on the page; a 40 dp photo stretched to the header looks soft | Bounds with a cross-fade work for both kinds of contact |
| Every copy of a person flies | Simpler | Two sources with one key on screen fight over the flight | The pressed row decides |

## Consequences
- A tap with TalkBack, which has no finger-down, opens the page with the usual slide and no flight.
- In previews and screenshot tests there is no shared scope, so the modifiers do nothing and the goldens only change for the keypad button.
