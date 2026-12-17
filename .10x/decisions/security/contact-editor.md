# Security · finishing 1.0 (2026-12-17)

- WRITE_CONTACTS is asked at Save, not at start, and only used by `ContactWriter`.
- `ContactEditActivity` is exported for the standard contact intents. It reads only the documented `Insert` extras and
  a contacts URI; it never writes until the user taps Save, so another app cannot change a contact by itself.
- Read-only sync adapters' rows are never written; a new raw contact is joined instead.
- Photos are decoded with `ImageDecoder`, scaled to 720 px and re-encoded, so no original file or its metadata is
  stored.
- Secret codes go only to `sendDialerSpecialCode`, which Android limits to the default dialer.
- Still no INTERNET permission (`checkReleaseNoInternet`).
