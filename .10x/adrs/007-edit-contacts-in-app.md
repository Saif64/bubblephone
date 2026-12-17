# ADR-007: bubblePhone creates and edits contacts itself

**Status:** Accepted (owner asked, 2026-12-16 and 2026-12-17) · **Date:** 2026-12-17 · **Feature:** contact-editor · **Author:** 10x-Team (Architect + Staff Engineer + Security)

## Context
Edit, change photo, new contact, keep a week number and save after a call all sent `ACTION_EDIT` or `ACTION_INSERT` to the stock contacts app. The owner reported it as a bug: bubblePhone should replace the stock dialer, so nothing should leave it. Other apps also send those intents; on a phone without Google Contacts they should land here.

## Decision
- **Writer:** `data/ContactWriter.kt` writes through `ContactsContract` in one `applyBatch`. Android's contacts store stays the truth (ADR-002); Room keeps nothing new.
- **Which raw contact:** a contact is several raw contacts, one per account. Only raw contacts whose account can be written are loaded and changed; a read-only one (a messenger's) is left alone. Writable: no contacts sync adapter for the type (a phone-only account), or an adapter that supports uploading.
- **New contacts** go to the writable account most of the phone's contacts are in (usually Google, so they sync), else the phone itself. The editor says where.
- **A contact with no writable raw contact** gets a new one in that account, kept together with the old by an `AggregationExceptions` row.
- **Name** is one field: the old structured-name row is deleted and one with `DISPLAY_NAME` inserted, so Android splits it the same way it does for the stock editor.
- **Photo** comes from Android's photo picker (no storage permission), cropped square, at most 720 px, JPEG, written to the raw contact's display photo.
- **Screen:** one editor (`edit/`), opened in the app's own stack and by `ContactEditActivity` for other apps and the call screen. `WRITE_CONTACTS` is asked at the first save, not at start.
- **Intents handled:** `EDIT` (contact, person, raw contact items), `INSERT` (contact, person, raw contact dirs), `INSERT_OR_EDIT` (contact, person items), with `ContactsContract.Intents.Insert` extras.

## Alternatives considered
| Alternative | Pros | Cons | Why not |
|---|---|---|---|
| Keep handing off to the stock app | No code | The bug the owner reported; Samsung and Pixel apps look nothing like bubblePhone | Rejected by the owner |
| Edit every raw contact, read-only ones too | Changes show everywhere | The provider rejects or the sync adapter reverts writes to read-only accounts | Data loss or silent reverts |
| Edit structured name parts (given, family) | Exact control | A 4-field form for a phone app; the provider splits names well | More UI for little gain |

## Consequences
- Positive: no screen leaves bubblePhone for contacts. Other apps' "add to contacts" can open bubblePhone.
- Negative: groups (labels in Google Contacts), birthdays, addresses and notes are not editable here; they stay as they are and still show in Google Contacts.
- Risk: an `INSERT_OR_EDIT` from another app always opens a new contact unless the number is already saved, then that contact. "Add to an existing contact" is not offered.
- Security: the activity is exported, as the stock editor is. Another app can prefill a form; nothing is written until the user presses Save.
