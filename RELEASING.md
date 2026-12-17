# Releasing bubblePhone

A `vMAJOR.MINOR.PATCH` tag builds an APK in GitHub Actions ([`release.yml`](.github/workflows/release.yml)) and publishes it as a GitHub Release, the same way as [Bubble](https://github.com/Saif64/bubble/blob/main/RELEASING.md). bubblePhone is signed with **its own key** ([ADR-010](.10x/adrs/010-own-signing-key.md)), kept in secrets named as in bubble's repository. Only the owner holds it, and it never goes in the repo.

Without the signing secrets a tag still publishes, but the APK is unsigned (`bubblephone-vX.Y.Z-unsigned.apk`) and **Android won't install it**. Set the secrets, then run **Actions → Release → Run workflow** and pick the tag (not a branch): the run replaces the unsigned APK with a signed one.

## One-time setup (owner only)

GitHub secrets belong to one repository, so bubble's four secrets must be added here too, with the same values and the same names. Run these yourself, on the computer that holds `~/bubble-keys/bubble-release.jks`. The password commands ask for the value, so nothing lands in your shell history.

```bash
base64 -i ~/bubble-keys/bubble-release.jks | gh secret set BUBBLE_KEYSTORE_BASE64 --repo Saif64/bubblephone
```

```bash
gh secret set BUBBLE_KEYSTORE_PASSWORD --repo Saif64/bubblephone
```

```bash
gh secret set BUBBLE_KEY_ALIAS --repo Saif64/bubblephone --body bubble
```

```bash
gh secret set BUBBLE_KEY_PASSWORD --repo Saif64/bubblephone
```

Check with `gh secret list --repo Saif64/bubblephone`. It shows names only.

**One key, two apps:** if the key leaks or is lost, both apps are affected. Keep the two offline backups that bubble's setup asked for.

**Optional, to test a signed build on your computer:** create `keystore.properties` in the repo root. It is gitignored. Without it, release builds are unsigned and debug builds are unaffected.

```properties
storeFile=/Users/you/bubble-keys/bubble-release.jks
storePassword=your-password
keyAlias=bubble
keyPassword=your-password
```

Never commit `*.jks`, `*.keystore` or `keystore.properties`.

## Version scheme

| Where | Example | Rule |
|---|---|---|
| Git tag | `v1.0.0` | `v` + `versionName`, no suffixes |
| `versionName` | `1.0.0` | [SemVer](https://semver.org) |
| `versionCode` | `10000` | `MAJOR*10000 + MINOR*100 + PATCH`, so `MINOR` and `PATCH` stay at most 99 |

The workflow fails if the three disagree.

**Branches:** `main` always holds the latest version. An older version we keep gets its own branch, as in Bubble (`v2.1` there holds 2.1.x).

## Releasing a version

1. **Check `main`:** CI is green, and the call checklist passed on a real phone.
2. **Check the [privacy policy](https://saif64.github.io/bubblephone/privacy.html)** still matches what the app does. Update its date if you change it.
3. **Bump the version** in `app/build.gradle.kts`, commit it as `chore(release): 1.0.0` and push. Wait for CI.
4. **Tag that commit and push the tag:** `git tag v1.0.0 && git push origin v1.0.0`.
5. **Watch the run** in the Actions tab. It builds with the signing secrets, checks the version, the signature and that the app has no internet permission, then publishes. The job that publishes holds no secrets.
6. **Check the Release.** The certificate SHA-256 in its notes must match bubble's: `keytool -list -v -keystore ~/bubble-keys/bubble-release.jks -alias bubble | grep SHA256`. Download the APK, run `shasum -a 256 -c bubblephone-v1.0.0.apk.sha256`, install it, and make a call.

A debug build and a release build have different keys, so Android won't install one over the other. Uninstall the debug build first.

**If a run fails before publishing:** fix it, delete the tag with `git push origin :refs/tags/v1.0.0 && git tag -d v1.0.0`, and tag again. **If a bad release went out:** don't move the tag. Publish a fix as the next version.
