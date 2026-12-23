# ADR-015: The incoming call in iOS 27's layout, and photos that are never stretched

**Status:** Accepted (owner picked "Like iOS 27", 2026-12-23) · **Date:** 2026-12-23 · **Feature:** call screens · **Replaces:** the photo part of [ADR-014](014-sharp-poster-photos.md)

## Context
- The owner sent iOS 27 pictures: the name centred and large, the person sharp on a soft blur of their own photo, small Message and Remind Me buttons, and a wide slide to answer with a big knob. He asked for that layout, keeping Decline above the slider.
- 1.3.0 showed the photo pixelated; 1.3.1 made it sharp but "too much dragged out". Both filled a tall screen with the photo. A phone screen is about 20:9, so filling it crops a square photo to under half its width and blows the face up, whatever the resolution.
- iOS 27 puts the person in front of the name. ML Kit's subject segmentation would do it, but a probe build on PR 11 showed the library merges `android.permission.INTERNET`, which bubblePhone's build forbids (ADR-005).
- MediaPipe's selfie segmentation model (Apache 2.0, 249 KB, from the `mediapipe` 0.10.18 package) run through LiteRT (`com.google.ai.edge.litert:litert`, Apache 2.0) works fully on the phone. The same build check passes with it. On the scikit-image astronaut photo (NASA, public domain) its edge, tightened with a smoothstep from 0.55 to 0.9, follows the hair without a halo.

## Decision
- The photo becomes the ground only as a blur: a 96 px copy, box-blurred once off the main thread, stretched over the screen. Reds, oranges and magentas in it turn a soft amber, so a red photo never gives a pink ground (the owner's rule: no pink).
- The person shows sharp in the middle: Android's own `android.media.FaceDetector` (part of the platform, nothing downloaded) finds faces once per photo. One face: a circle around head and shoulders. Two or more: a soft square that keeps everyone. None: the middle of a square photo, the upper part of a tall one, the middle of a wide one.
- One photo pixel never covers more than 1.25 screen pixels, so the portrait never turns soft; a small photo just shows smaller.
- The layout follows the owner's pictures: centred kind of call and name, Message, Decline and Remind me in a row, then the wide glass track with a 72 dp cream knob and a green phone. During a call the layout stays as in 1.3.1; only the ground changes from the stretched photo to the same soft blur.
- The person in front of the name: LiteRT runs the selfie model once per photo, after a call stops ringing, never during one, and the result is saved as a PNG in the app's own storage. The next call reads the file. Before cutting, the mask keeps only the largest person, loses thin slivers (an opening of two cells) and pulls its edge in one cell, so no specks or fringe of the old background show. A photo with two or more faces, no clear person (under 6% or over 90% of it) or a ragged edge gets no cut-out and keeps the sharp circle. The cut-out also never shows a photo pixel bigger than 1.25 screen pixels, and its shoulders fade behind the buttons.
- No change to the no-internet gate, and no permission removed from any library's manifest.

## Alternatives considered
| Alternative | Why not |
|---|---|
| ML Kit subject segmentation for the cut-out | Adds the internet permission; the build forbids it |
| MediaPipe Tasks Vision | Larger native libraries than LiteRT for the same model |
| Remove the merged permission with `tools:node="remove"` | Would pass the gate but puts Google's logging library in an app that reads texts; the owner's call, not taken here |
| Keep filling the screen with the photo | The cause of the stretched look |

## Consequences
- Positive: sharp at any photo size, nothing cropped to a sliver, no permission.
- Negative: LiteRT's native libraries make the app bigger (measured on the PR).
- Negative: the first call from someone shows the circle; the cut-out shows from their next call.
- Negative: Android's face detector is old and misses faces in profile or very small ones; the screen then falls back to the no-face framing.
