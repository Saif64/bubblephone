# Handoff

## Ask the owner first

Ask this at the start of the next session, before any other work. Delete this section once it is done.

> **"Are you on your personal PC? Shall we create bubblePhone's signing key now?"**

The owner chose on 2026-12-15 to do this on their personal PC. It doesn't block slice 1. It must be done before the first release.

- **If yes:** go through steps 1 to 4 of [RELEASING.md](../RELEASING.md) with them, one at a time. The owner types every password. Never ask for a password in chat, and never put one in a command or a file in this repo.
- **If not now:** carry on with the plan below, and ask again next session.
- **The PC needs** JDK 17 (for `keytool`) and the GitHub CLI, signed in as Saif64 (`gh auth status`). On Windows, run the commands in Git Bash. The key command has only been tried on a Mac.
- **It is done when** `gh secret list --repo Saif64/bubblephone` shows four names, the key and its password are backed up in two places, and the certificate's SHA-256 is written in [ADR-004](adrs/004-own-signing-key.md). The SHA-256 is public; the key and password are not.

## Next

**From:** building · **To:** the owner.

1. **Install the test APK and use it for calls**, with the checklist in [slice 1, task 6](plans/2026-12-15-slice-1-first-call.md). The one that matters: every call rings, locked and unlocked, on both SIMs. Nothing but an emulator has proven that yet.
2. Make the signing key: see the top of this file.
3. Release 1.0.0 with the steps in [RELEASING.md](../RELEASING.md). Uninstall the test app first: it is signed with another key.
