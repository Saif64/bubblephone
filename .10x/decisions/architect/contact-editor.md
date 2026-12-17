# Architect · contact editor

See [ADR-007](../../adrs/007-edit-contacts-in-app.md).

**Parts**
- `data/ContactWriter.kt`: load a draft from writable raw contacts, save a draft in one batch, write the photo, pick the default account. No Compose.
- `edit/EditAsk.kt`: what to open (a contact id, or a name, numbers and emails to fill in). Read from other apps' intents and written as a route string for the app's stack.
- `edit/ContactEditScreen.kt`: the form, stateless, screenshot-tested.
- `edit/ContactEditRoute.kt`: loads, asks `WRITE_CONTACTS`, saves on IO, picks a photo.
- `edit/ContactEditActivity.kt`: the same route for other apps and the call screen; returns the contact's lookup URI.

**Failure modes**
- Save fails (account removed, provider error): the form stays, with "Couldn't save" in red; nothing half-written, as it is one batch. The photo is written after the batch; if that fails the contact is saved without it and the editor says so.
- Permission refused: the form stays, with the reason.
- Contact deleted while open: load returns null, the editor opens as a new contact with the old values.
