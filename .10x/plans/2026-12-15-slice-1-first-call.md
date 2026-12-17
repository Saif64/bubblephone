# Slice 1: First call

> **For agentic workers:** work through the tasks in order and tick the boxes (`- [ ]`) as you go. Read the [spec](../specs/2026-12-15-bubblephone-design.md) and [ADR-002](../adrs/002-phone-role-and-system-stores.md) first.

**Goal:** make and take real calls in bubblePhone on both SIMs, with the phone locked and unlocked, in a new colour each time.

**Not in this slice:** Home, Calls, People, notes, our own ringtone, strangers, anything from Bubble. Until slice 2 there are no missed call notifications either, so switch back to the built-in phone app at the end of the weekend (task 6).

**If time runs out:** stop after any task. Tasks 1 to 3 already give you an app that takes calls.

## Ask first
- [ ] **Signing key:** ask the owner whether they are on their personal PC and want to create it now. The steps and what "done" means are in the [handoff](../handoff.md). Tasks 1 to 6 don't need it.

## Have ready
- The Android 13+ phone with both SIMs, USB debugging on, and a second phone to call from.
- Bubble cloned next to this repo at tag `v2.1.0`. Files below marked **(Bubble)** are copied from it, then renamed to `io.github.saif64.bubblephone`.
- JDK 17. Running Gradle on a newer Java made seven of Bubble's time-format tests fail, so don't copy a `gradle/gradle-daemon-jvm.properties`.

## Rules for the whole slice
- minSdk 33, application ID `io.github.saif64.bubblephone`, Bubble's versions from `gradle/libs.versions.toml`, except Gradle 9.9.4 and Roborazzi 1.82.0, the latest on 2026-12-15.
- No `INTERNET`. Copy Bubble's Gradle check that fails the build if it appears.
- Never log names or numbers. Copy in `strings.xml`. No `@Suppress`, no lint baseline.
- Build straight through. Tests are for the plain rules, after the code.
- Small commits, one concern each. PRs of 10 files or fewer. Task 1 goes over because a Gradle project can't start smaller: say so in the PR.

## Review focus
- The app can't get the phone role, or loses it: it explains and offers again.
- Contacts permission refused: calls work, and the number shows in place of the name.
- A hidden number: shows "Private number", never an empty screen.
- The caller hangs up as the screen opens: the screen closes.
- A very long name, a Bangla name, a name with an emoji: no clipping, and the buttons stay on screen.
- 130% text on a small phone: name, number and both buttons still fit.

---

### Task 1: A project that builds
**Files:** Gradle files, `app/build.gradle.kts`, `AndroidManifest.xml`, `res/`, `.github/workflows/ci.yml`, `MainActivity.kt`, and from **(Bubble)** `design/`: `BubbleTheme.kt`, `Palette.kt`, `Motion.kt`, `BubbleIcons.kt`, `Avatar.kt`, `PrimaryButton.kt`, the fonts with their licences, and `testing/Snap.kt`.

- [x] Copy the Gradle wrapper, version catalog and CI. Drop what this slice doesn't use: Room, KSP, DataStore.
- [x] Trim the copied theme to what compiles here. It reads Bubble's `AppSettings`; replace that with day, night and auto. Sizes are the mockup's own: 1 px at its 390 px width is 1 dp.
- [x] Add the plum night colours from `design/screens/02-home-night.png`: ground `#3d112d`, card `#5a2145`, line `#75395d`, soft text `#e6c4d6`, headline `#ffc2a8`.
- [x] Copy Bubble's `signingConfigs` block in `app/build.gradle.kts` with `BUBBLEPHONE_` in place of `BUBBLE_`, and its `checkReleaseNoInternet` task. `release.yml` expects both.
- [x] Copy Bubble's `data_extraction_rules.xml` and set `allowBackup="false"`. The privacy policy promises it.
- [x] `./gradlew :app:assembleDebug :app:lintDebug :app:checkReleaseNoInternet` passes. Lint's one warning is the missing app icon, which isn't drawn yet.
- [ ] The app opens on the phone. So far it has opened on an Android 17 emulator.

### Task 2: Become the phone app
**Files:** `AndroidManifest.xml`, `phone/PhoneRole.kt` (like Bubble's `sms/SmsRole.kt`), `welcome/WelcomeScreen.kt`, `call/CallService.kt` (empty for now).

- [ ] Manifest, as [Android's guide](https://developer.android.com/develop/connectivity/telecom/dialer-app) requires:

```xml
<activity android:name=".MainActivity" android:exported="true" android:launchMode="singleTask">
    <intent-filter>
        <action android:name="android.intent.action.DIAL" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
    <intent-filter>
        <action android:name="android.intent.action.DIAL" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:scheme="tel" />
    </intent-filter>
    <!-- plus MAIN / LAUNCHER -->
</activity>

<service
    android:name=".call.CallService"
    android:exported="true"
    android:permission="android.permission.BIND_INCALL_SERVICE">
    <meta-data android:name="android.telecom.IN_CALL_SERVICE_UI" android:value="true" />
    <!-- IN_CALL_SERVICE_RINGING is left out on purpose: Android rings until slice 4 (ADR-002). -->
    <intent-filter>
        <action android:name="android.telecom.InCallService" />
    </intent-filter>
</service>
```

- [ ] Permissions: `READ_CONTACTS`, `CALL_PHONE`, `READ_PHONE_STATE`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`.
- [ ] The welcome screen isn't drawn. Use one button, "Make bubblePhone your phone app", in the style of Bubble's welcome. Ask for the role first, then the permissions.
- [ ] On the phone: the role is granted, and bubblePhone is listed under Default apps, Phone app.
- [ ] **Don't take the app on a walk yet.** The phone can't show a call until task 3 is done.

### Task 3: Take a call
**Files:** `PhoneApp.kt` (with `AppGraph`, the first things to wire), `call/CallHub.kt`, `call/CallService.kt`, `call/CallNotifier.kt`, `call/CallActivity.kt`, `call/CallScreens.kt` (plain at first), **(Bubble)** `data/ContactLookup.kt`.

**Produces:**

```kotlin
enum class Phase { Ringing, Dialing, Active, Held, Ended }

data class LiveCall(
    val number: String?,          // null: private number
    val name: String?,
    val photoUri: String?,
    val subscriptionLabel: String?,
    val phase: Phase,
    val activeSince: Long?,       // SystemClock.elapsedRealtime() when it became active
    val palette: CallPalette,
)

class CallHub {
    val call: StateFlow<LiveCall?>
    fun answer()
    fun decline(text: String? = null)
    fun end()
    fun mute(on: Boolean)
    fun speaker(on: Boolean)
    fun hold(on: Boolean)
    fun tone(digit: Char)
}
```

- [ ] `CallService` hands `onCallAdded` and `onCallRemoved` to `CallHub`. It never returns a null binding.
- [ ] Look the name up off the main thread. Show the number at once and swap in the name.
- [ ] Incoming call notification: `CallStyle.forIncomingCall` with Answer and Decline, plus a full-screen intent to `CallActivity`. Ongoing: `CallStyle.forOngoingCall` with Hang up.
- [ ] `CallActivity` shows over the lock screen and turns the screen on. It closes when the call ends.
- [ ] If `canUseFullScreenIntent()` is false (Android 14 and up), the app offers the system page that turns it on.
- [ ] The timer counts from `activeSince`. Android says not to drive it from `getConnectTimeMillis()`.
- [ ] Speaker: call endpoints on API 34 and up, `setAudioRoute` on 33.
- [ ] The screen turns off at the ear, with a proximity wake lock held only while the call is active and not on speaker.
- [ ] A second incoming call isn't drawn yet. For now show it with Decline, and Hold and answer, so it is never hidden.
- [ ] On the phone: **it rings.** This confirms ADR-002. If it doesn't, stop here and change the ADR before going on.

### Task 4: Make it beautiful
**Files:** `call/CallPalette.kt`, `call/CallShapes.kt`, `call/RingingScreen.kt`, `call/OnCallScreen.kt`, tests `CallPaletteTest.kt`, `CallScreenshotTest.kt`.

**Produces:** `enum class CallPalette` with the seven palettes in the spec's table, and `fun nextPalette(last: CallPalette?, random: Random): CallPalette`.

- [ ] `nextPalette` never returns `last`. Remember the last one in preferences. Choose it once, in `CallHub`, when the call is added.
- [ ] **No photo** ([18](../../design/screens/18-call-violet.png), [21](../../design/screens/21-call-mint.png)): the name sized to fill the width, three echoes behind it. Cap the size so a short name stays below 158 px at the mockup's 390 px width.
- [ ] **With a photo** ([19](../../design/screens/19-call-sky.png), [22](../../design/screens/22-call-forest.png), [23](../../design/screens/12-ringing-photo.png)): `MaterialShapes` cookie, clover or flower, with two turned copies behind. Keep every use of the experimental API in `CallShapes.kt`.
- [ ] Copy `ContactLookup` reads thumbnails only. Add the full-size `PHOTO_URI` for this screen, and keep a small round picture when there is only a thumbnail.
- [ ] **Not in contacts** ([09](../../design/screens/09-stranger.png)): grey, the number large, and no clue card yet.
- [ ] Slide to answer or decline. Answer and Decline also work as taps and with TalkBack.
- [ ] Reply buttons: `decline(text)`, with the two texts from the mockup.
- [ ] **On a call** ([20](../../design/screens/20-on-call-sky.png)): same palette, timer, six controls, End call. Leave out the notes card, and the pill with its dashed outline; they need slices 2 and 3.
- [ ] Echoes arrive one by one on the expressive spring, and stand still with "Remove animations" on.
- [ ] Tests: 200 shuffles never repeat the one before and reach all seven; text contrast is at least 4.5:1 in each. Screenshots: name, photo, Bangla, stranger, on a call, 130% text.

### Task 5: Make a call
**Files:** `keypad/KeypadScreen.kt`, `keypad/KeypadViewModel.kt`, `keypad/Letters.kt`, `phone/Sims.kt` **(Bubble, adapted to phone accounts)**, test `LettersTest.kt`.

- [ ] The keypad as [drawn](../../design/screens/06-keypad.png). It is the app's only tab for now, so leave out the close button.
- [ ] Matches as you type: names by letter, numbers by any part. `7234` finds Rafi and Safi.
- [ ] One call button per SIM, labelled with the SIM's name. One SIM: one button.
- [ ] Place calls with `TelecomManager.placeCall` and the chosen phone account.
- [ ] `tel:` links from other apps open with the number filled in, and never call by themselves.
- [ ] Long press `0` types `+`. Keys play a tone, and during a call they send it.
- [ ] Tests: letter matching, including names with spaces and Bangla names (matched by number only).

### Task 6: Check it on the phone
Write the results in `.10x/decisions/qa/bubblephone.md`.

| Check | Unlocked | Locked |
|---|---|---|
| Incoming, SIM 1: rings, shows, answers, both sides hear | | |
| Incoming, SIM 2: the same | | |
| Decline, and decline with a text that arrives | | |
| The caller hangs up before you answer | | |
| The other side ends the call | | |

- [ ] Outgoing on each SIM: connects, the timer starts when the other side answers, End works.
- [ ] Mute, speaker, hold and keypad tones (try a bank's phone menu).
- [ ] Screen off at the ear, and back on.
- [ ] A Bluetooth headset and a wired one.
- [ ] A second call during a call.
- [ ] A balance code such as `*121#`, or your operator's own.
- [ ] Ten calls in a row: ten colours, none the same as the one before.
- [ ] The phone idle for an hour with the app swiped away: the next call still rings and shows.
- [ ] Switch back to the built-in phone app in Settings, Default apps. Calls work there, and the history is complete.

**Don't test emergency numbers.** Android always sends those through the built-in dialer.

### Wrap up
- [ ] Update `.10x/status.md` and `.10x/handoff.md`. Write `.10x/decisions/sde/bubblephone.md`: what was built and what differs from this plan.
- [ ] Decide whether the calls are dependable enough to go on. If they are, plan slice 2.
