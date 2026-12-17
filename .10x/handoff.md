# Handoff

## Ask the owner first

Ask this at the start of the next session, before any other work. Delete this section once it is done.

> **"Have you added bubble's signing key to bubblePhone's secrets yet?"**

bubblePhone now signs with bubble's key ([ADR-006](adrs/006-sign-with-bubbles-key.md)), so there is no new key to make. GitHub secrets belong to one repository, so bubble's four secrets have to be added to this one too.

- **If yes:** re-run the Release workflow on the `v1.0.0` tag. It replaces the unsigned APK with a signed one.
- **If not now:** carry on, and ask again next session.
- **The PC needs** the GitHub CLI, signed in as Saif64 (`gh auth status`), and bubble's keystore. The owner types every password. Never ask for a password in chat, and never put one in a command or a file in this repo.
- **It is done when** `gh secret list --repo Saif64/bubblephone` shows `BUBBLE_KEYSTORE_BASE64`, `BUBBLE_KEYSTORE_PASSWORD`, `BUBBLE_KEY_ALIAS` and `BUBBLE_KEY_PASSWORD`, and the v1.0.0 release notes show bubble's certificate SHA-256.

## Next

**From:** building · **To:** the owner.

1. **Install the release APK and use it for calls.** The one that matters: every call rings, locked and unlocked, on both SIMs. Nothing but an emulator has proven that yet. Uninstall the test app first: it is signed with another key.
2. **Check the call island and the call notification on the phone.** Robolectric draws the island but cannot show it over the camera cutout, and the Live Update chip needs Android 16 on a real device.
3. Add the signing secrets: see the top of this file.
4. **Push the v1.0.0 tag** once the finishing PR is on main: `git fetch origin && git tag v1.0.0 origin/main && git push origin v1.0.0`. The cloud session cannot push tags.
5. **Try the new parts on the phone:** the contact editor (new, edit, from another app's "Add to contacts"), the ringing screen with and without a photo, and `*#*#4636#*#*` on the keypad. The list is in `decisions/qa/contact-editor.md`.
