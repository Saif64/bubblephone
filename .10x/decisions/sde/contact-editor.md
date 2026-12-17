# SDE · finishing 1.0 (2026-12-17)

## Built
- `data/ContactWriter.kt`: loads writable raw contacts only, saves in one `applyBatch` (name, numbers, emails diffed by
  data row), writes the photo through `RawContacts.DisplayPhoto` after the batch, returns the lookup URI.
- `edit/`: `EditAsk` (parses EDIT, INSERT, INSERT_OR_EDIT), `ContactEditScreen` (stateless), `ContactEditRoute`
  (ViewModel, photo picker, asks WRITE_CONTACTS at Save), `ContactEditActivity` (exported, the intent filters).
- Every place that opened the system's contacts app for an edit or a new contact now opens ours.
- Ringing: a caller with a photo follows the Incoming board (250 dp shaped photo, copies turned 8 and 16 degrees, 92 dp
  centred name, "Mobile · ..." line). No photo keeps the echoing name. Slide bar 76 dp with a centred 60 dp knob, 44 dp
  chips, note card turned -1.5 degrees, hint line under the bar. TalkBack answers from the knob; a touch alone cannot.
- `ContactInfo.kind`: the kind of number that rang, from `PhoneLookup.TYPE` and `LABEL`.
- Keypad: `KeypadIndex` turns names into key strings once per contacts change, on IO. One pass over the call log builds
  the newest call per number. Rows stop at 60. `numberKey` builds one string; `PastCall.key` is computed once.
- `Dialer.secretCode`: `*#*#N#*#*` goes to `TelephonyManager.sendDialerSpecialCode` on the last key.

## Left with the system, and why
- Texting (`smsto:`): bubblePhone is not an SMS app.
- Ringtone picker, app settings pages, full-screen-intent and overlay permission pages, the phone-role request: Android
  owns them.
- Photo picker: Android's, so no storage permission is needed.
- `*#06#` (IMEI): Android 10+ gives the IMEI only to privileged apps.

## Debt
- Groups, birthdays and addresses are not editable in the editor (ADR-007).
- No audio route chooser or merge button: not in the approved boards.
