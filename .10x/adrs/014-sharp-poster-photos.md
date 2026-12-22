# ADR-014: The Poster keeps photos sharp

**Status:** Accepted
**Date:** 2026-12-22
**Feature:** call screens (1.3.1)
**Author:** 10x-Team (Architect + Senior Engineer)

## Context
After 1.3.0 the owner found the Poster's photo pixelated, even with a fresh, good picture. Android keeps a contact's
full-size photo at most 720 px square (the contacts store shrinks anything larger, and bubblePhone's editor cut photos
to 720 px squares too). Filling a 1080 x 2400 screen stretched it more than three times.

## Decision
- When a photo is set in bubblePhone, the picked picture is also kept in the app's own storage, uncut, up to 1920 px
  on its long side (`Posters`, `ContactWriter.posterFrom`). The file is named after the contact and the photo file
  Android made, so a photo changed in another app never shows the old copy. Removing the photo drops the copy.
- The call screens use that copy first (`ContactInfo.posterUri`), then the contact's own photo.
- A photo that would be stretched more than 1.6 times fills the width at the top, sharp, and fades into a blurred copy
  of itself that fills the rest. The blur is drawn once on a still picture. Photos are drawn with high filter quality.
- Nothing extra is decoded: the copy is about a screen's size, and small photos are decoded as before.

## Consequences
- Photos set in other apps stay at Android's size, so they get the sharp-top layout rather than a full-screen stretch.
- Copies of deleted contacts stay until the app's data is cleared; each is a few hundred KB.
- Version 1.3.1 (10301).
