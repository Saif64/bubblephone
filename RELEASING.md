# Releasing bubblePhone

A `vMAJOR.MINOR.PATCH` tag builds a signed APK in GitHub Actions ([`release.yml`](.github/workflows/release.yml)) and publishes it as a GitHub Release, the same way as [Bubble](https://github.com/Saif64/bubble/blob/main/RELEASING.md). bubblePhone has its own signing key ([ADR-004](.10x/adrs/004-own-signing-key.md)). Only the owner holds it, and it never goes in the repo.

> **There is nothing to release yet.** You can do the one-time setup now. The app project exists; a release also needs the four secrets below.

## One-time setup (owner only)

Run these yourself, outside the repo. No one else needs to see the key or the password.

1. **Create the key.** It asks for a password; choose a strong one. The key uses the same password.

   ```bash
   mkdir -p ~/bubble-keys && keytool -genkeypair -v -keystore ~/bubble-keys/bubblephone-release.jks -storetype PKCS12 -alias bubblephone -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=bubblePhone"
   ```

2. **Back it up now.** Copy `bubblephone-release.jks` and its password to two offline places. **If the key is lost, nobody can update bubblePhone in place:** they must uninstall it, which deletes their notes.

3. **Add the four repository secrets.** The password commands ask for the value, so nothing lands in your shell history. Use the same password for both.

   ```bash
   base64 -i ~/bubble-keys/bubblephone-release.jks | gh secret set BUBBLEPHONE_KEYSTORE_BASE64 --repo Saif64/bubblephone
   ```

   ```bash
   gh secret set BUBBLEPHONE_KEYSTORE_PASSWORD --repo Saif64/bubblephone
   ```

   ```bash
   gh secret set BUBBLEPHONE_KEY_PASSWORD --repo Saif64/bubblephone
   ```

   ```bash
   gh secret set BUBBLEPHONE_KEY_ALIAS --repo Saif64/bubblephone --body bubblephone
   ```

   Check with `gh secret list --repo Saif64/bubblephone`. It shows names only.

4. **Note the certificate's SHA-256.** It is public. Write it in [ADR-004](.10x/adrs/004-own-signing-key.md), so a release can be checked against it.

   ```bash
   keytool -list -v -keystore ~/bubble-keys/bubblephone-release.jks -alias bubblephone | grep SHA256
   ```

5. **Optional, to test a signed build on your computer:** create `keystore.properties` in the repo root. It is gitignored. Without it, release builds are unsigned and debug builds are unaffected.

   ```properties
   storeFile=/Users/you/bubble-keys/bubblephone-release.jks
   storePassword=your-password
   keyAlias=bubblephone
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
6. **Check the Release.** The certificate SHA-256 in its notes must match step 4 of the setup. Download the APK, run `shasum -a 256 -c bubblephone-v1.0.0.apk.sha256`, install it, and make a call.

A debug build and a release build have different keys, so Android won't install one over the other. Uninstall the debug build first.

**If a run fails before publishing:** fix it, delete the tag with `git push origin :refs/tags/v1.0.0 && git tag -d v1.0.0`, and tag again. **If a bad release went out:** don't move the tag. Publish a fix as the next version.
