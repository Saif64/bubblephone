# ADR-010: bubblePhone has its own signing key

**Status:** Accepted
**Date:** 2026-12-17
**Feature:** release
**Author:** 10x-Team (DevOps)

## Context
ADR-006 planned to sign bubblePhone with bubble's key. The owner could not find bubble's keystore on 17 December 2026, so he made a new keystore for bubblePhone (alias `bubblephone`) and put it in the four `BUBBLE_*` secrets of this repository. v1.0.0 shipped signed with it.

## Decision
bubblePhone is signed with its own key. The secret names stay as in bubble's repository, so `release.yml` and the build need no other change. The release notes say it is bubblePhone's own key.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|-------------|------|------|---------|
| Wait for bubble's keystore | One key for both apps | Blocks every release; v1.0.0 already shipped with the new key | Changing key now would stop updates over v1.0.0 |

## Consequences
- Every later release must use this same keystore, or phones with v1.0.0 can't update in place.
- Losing it means a new install for everyone, so the owner keeps a copy off this computer.
