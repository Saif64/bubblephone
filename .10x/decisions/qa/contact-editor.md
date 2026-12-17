# QA · finishing 1.0 (2026-12-17)

## Automated, in CI
- Screenshot goldens: `ContactEditScreenshotTest` (edit, new, night), every ringing screen, keypad.
- Unit: `FilledTest` (editor merge rules), `WithKindTest`, `LettersTest` (keypad search, now through `KeypadIndex`).

## Needs a real phone
- Editor against a Google account, a Samsung account and a phone-only contact; a contact joined from a read-only
  account (WhatsApp) gets a new raw contact joined to it.
- Another app's "Add to contacts" and "Edit" open bubblePhone's editor and return the result.
- Ringing with a photo, with no photo, and a stranger; slide both ways; TalkBack answer.
- `*#*#4636#*#*` opens the testing menu once bubblePhone is the default phone app.
- Call island over the camera cutout and the Live Update chip on Android 16.
