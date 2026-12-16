# bubblePhone: design

**Status:** the owner approved the look on 2026-12-15, including the call colours in screens 18 to 23. Being built: see [status](../status.md).
**Screens:** [`design/screens`](../../design/screens), 23 pictures. They are the reference for layout, colour and copy.

Anything marked **(my call)** was not decided by the owner. Correct any of them.

## Why

Most phone apps show every call as the same grey row and every caller as the same screen. bubblePhone draws a call as long as it lasted, gives each ring a colour of its own, and answers one question on Home: who is waiting on me?

It sits beside [Bubble](https://github.com/Saif64/bubble) (texts are bubbles) and [bubbleMail](https://github.com/Saif64/bubblemail) (mail is paper). Here, a call is a pill.

**Success:** the owner uses it as their only phone app for two weeks, on both SIMs, without missing a call because of it. **(my call)**

**Failure, even if it looks great:** a call that doesn't ring, can't be answered or can't be ended; a stranger shown as someone trusted; a private note on a locked screen.

## What the owner decided

| Question | Decision |
|---|---|
| Name | bubblePhone, `io.github.saif64.bubblephone` |
| Look | The first 17 screens, approved |
| Call colours | Different or random for each call, in the spirit of Material 3 Expressive |
| Where | A public repo, pictures and plan on `main` |

## Scope of 1.0

**In:** everything in "Screens" and "Behaviour".

**Out:** call recording and online caller ID (it would need internet); video calls; calls inside WhatsApp and similar apps; voicemail; iOS and tablet layouts; moving notes between phones; AI of any kind.

## Screens

**Top of Home, Calls and People:** search, then the SIM icon. Swiping the icon goes Both, Personal, Work and filters every tab, like bubbleMail's account icon.
**Bottom:** Home, Calls, People, and a round Keypad button.

| # | Screen | What it does |
|---|---|---|
| 1, 2 | **Home**, day and night | A sentence about who is waiting, then missed calls as a stack, strangers your texts explain, and people you often call at this hour. With nobody waiting it says so and draws the day |
| 3 | **Calls** | They called on the left, you called on the right. Filters: All, Missed, Strangers, Notes |
| 4, 13 | **People** | Favourites as large tiles, numbers saved for a week, then everyone |
| 5 | **A person** | Call, text, "Next time you talk", this month's calls, notes from calls |
| 6 | **Keypad** | Number or spelled name, matches as you type, a call button for each SIM |
| 7, 12, 18, 19, 21 to 23 | **Incoming call** | Someone you know |
| 9 | **Incoming call, stranger** | Number, and what your texts say about it |
| 8, 20 | **On a call** | Timer, growing pill, notes, six controls, End call |
| 10 | **Code alert** | A code arrived while a stranger is on the line |
| 11 | **After a stranger's call** | Save for a week, save, block, remind me |
| 14 | **How someone rings** | Photo or name, colour, ringtone, buzz, ring on silent, SIM, where they live |
| 15 to 17 | **Settings, Strangers, Minutes** | |

**Not drawn yet:** a second call coming in, two calls at once and conference, choosing an audio device when Bluetooth is connected, search results, welcome and permissions, the SIM sheet, editing a contact, the app icon. Each is drawn before it is built.

## Behaviour

### Colour
- **Someone you know rings in a new colour every time.** The colour is picked at random from the palettes below and is never the one used last. It stays for the whole call: ringing, talking and the notification.
- **One colour that stays** can be chosen for a person instead of Shuffle.
- **Three colours are never shuffled, because they mean something:** grey is a stranger, butter yellow is the code alert, lime is something found in your texts.
- Lists always use the person's own colour, worked out from the name. The set is the one in the pictures, so a person can have another colour in Bubble.

| Palette | Ground | Echoes, far to near | Text | Bar | Knob | Reply buttons, white at |
|---|---|---|---|---|---|---|
| Coral | `#ff6242` | `#f65a3b` `#e24a2c` `#b93519` | `#111113` | `#111113` | `#d4f54a` | 34% |
| Violet | `#4c1fd1` | `#5d33e3` `#8259ff` `#ff8fd0` | `#ffe8f6` | `#17044f` | `#ff8fd0` | 20% |
| Pink | `#ff9cc8` | `#ff86ba` `#f0579c` `#c2146a` | `#4a0029` | `#4a0029` | `#ffd0a8` | 42% |
| Mint | `#86ecc8` | `#6bdcb4` `#2bbd90` `#0b7a5c` | `#00291d` | `#00291d` | `#cdb8ff` | 50% |
| Forest | `#006b4f` | `#0b7f61` `#23a37f` `#ffb38a` | `#eafff3` | `#00261b` | `#ffb38a` | 13% |
| Berry | `#8c0f4f` | `#a81f63` `#dc4684` `#ffb59e` | `#ffe9e0` | `#33001b` | `#ffb59e` | 20% |
| Sky | `#a5ccff` | `#8fbdff` `#5b97ff` `#2d4bff` | `#06154f` | `#06154f` | `#ff9a7a` | 45% |

Text on the ground and on the reply buttons measures at least 4.5:1 in all seven. Sky is not drawn yet; its echoes are a starting point.

### Shape and motion
- **With a photo:** it sits in a cookie, clover or flower, picked at random for each call, over two turned copies of the same shape. This goes for coral too, where pictures 7 and 12 still show a pill.
- **Over other apps**, if allowed: a banner in the caller's colour while the phone is in use, and, when you leave a call, one black island around the camera hole with the name on one side and the time on the other, as on iPhone (changed 2026-12-16: a coloured pill under the camera read as a second island). On a phone whose hole is in a corner, or with none, the island sits at the top middle. Android's own banner shows otherwise.
- **Without one:** the name is the picture. It is sized to fill the width and echoes three times as the phone rings. Bangla names get taller lines.
- A control that is switched on changes shape as well as colour, so colour is never the only sign.
- Springs come from `MotionScheme.expressive()`, as in Bubble. With "Remove animations" on, the echoes stand still.

### Photos
- Photos come from the phone's contacts, at full size. One set here is saved to the contact, so Bubble shows it too.
- A contact with only a thumbnail keeps a small round picture beside the name. It is never stretched.
- "Photos when someone rings" turns them off everywhere. A person can be set to Name on their own page.

### Ringing
- Slide right to answer, left to decline. Answer and Decline are also real buttons for TalkBack and for people who can't slide.
- A reply button declines the call and sends that text. The four replies can be edited.
- Under the name, one line at most: what you wanted to say, else a promise to call back, else their local time, else when you last talked.
- **On a locked screen** "You wanted to say" shows only that there is a note, not the words. **(my call)** "Hide names when locked" hides who it is too.
- Settings: start soft then get louder, turn the phone over to hush, two calls in 3 minutes ring loud, say the name in earphones. Each person can have a ringtone, a buzz rhythm and Ring even on silent.

### On a call
- The pill grows with the call, on the same scale as Calls. The dashed outline is the last call with that person.
- Notes are saved as you type and belong to that call.
- The screen turns off at the ear.

### Calls
- A pill is 112 dp plus 4.2 dp for each minute, up to the width of the screen. The real length is always written on it.
- Missed and unanswered calls are dashed outlines. Repeats in a row become one: "Missed twice".

### Strangers
- **Ring as usual**, **Quiet, unless I expect them** (the default, **my call**) or **Always quiet**. Quiet means no sound; the call still shows and can be answered.
- **Expected:** the number is in a recent delivery text, you called it this week, you saved it for a week, or it is trying again within 3 minutes.
- A clue from a text says "Probably", shows the text, and says that anyone can send one. It never turns a stranger's screen into a known person's colour.
- The clue names a person only when the text does so clearly ("Rider Karim"). Otherwise it says "Probably a delivery". **(my call)**
- **If the clue isn't ready within 2 seconds, the stranger rings as usual.** The call screen never waits for it. **(my call)**
- **Blocking a number also makes Android delete its new texts**, codes included, with no way back. The button says so before the first block. **(my call)**
- **Save for a week** keeps a number in this app only, not in the phone's contacts, and forgets it after 7 days.

### Code alert
- Shown when a code arrives by text while a number that is not in your contacts is on the line. It works with any SMS app.
- The code is covered until you tap **Show**. On a locked phone, Show asks you to unlock first. The code is never stored. **(my call)**
- If texts can't be read, there is no alert and no clue, and Settings says so.

### Next time you talk
A short list per person. It appears when they ring and while you talk. Ticking an item removes it when the call ends.

### Minutes
You enter the size and end date of a prepaid pack for a SIM. The app adds up the calls you made on that SIM, rounded up to the minute. It says that the operator's count can differ.

### Keypad
Digits match names by their letters (7234 is Rafi and Safi) and numbers by any part. `*` and `#` codes, such as balance checks, go to the phone as usual.

### Accessibility
Text contrast of at least 4.5:1, targets of at least 48 dp, every gesture also a button, and no meaning carried by colour alone. At large text sizes the echoes go first, so the name, number and buttons always fit.

## How it is built

Native Android, Kotlin and Compose, minimum Android 13, with Bubble's tools, versions and structure ([ADR-001](../adrs/001-native-android-copied-from-bubble.md)).

```
Android Telecom ─ CallService (InCallService) ─ CallHub ─ CallActivity: ringing, talking
                │                              └ CallOverlay: banner, pill
                └ Ringer: rings, or stays quiet for a stranger nobody expects
CallLog, Contacts, blocked numbers ─ repositories ─ ViewModels ─ Home, Calls, People, Person, Keypad
Room: notes, next-time lists, reminders, week numbers, looks, packs
Android's message store ─ TextClues: only while a stranger rings or is on the line
```

- **The phone's own call log, contacts and blocked numbers are the truth** ([ADR-002](../adrs/002-phone-role-and-system-stores.md)). Room holds only what Android has no place for. Uninstalling bubblePhone loses notes, never calls or contacts.
- **`CallHub`** holds the live calls and is the only class that touches Telecom's `Call`. The screens read its state.
- **bubblePhone and Bubble don't sync** ([ADR-005](../adrs/005-read-texts-for-strangers.md)). `TextClues` looks once in the last 3 days of texts when a stranger rings, and watches for a code only during that call. Nothing runs between calls. Numbers are compared by their last ten digits, Bangla digits included, as in Bubble.
- **Permissions:** contacts, call log, phone, notifications, full-screen notifications, vibrate, wake lock, and reading texts from slice 5. Android grants that last one with the phone role. Never internet; the build fails if it appears, as in Bubble.
- **Privacy:** the [policy](https://saif64.github.io/bubblephone/privacy.html) is a promise. A change that breaks it changes the policy first. Settings links to it, and the app's data is left out of phone backups.

## What Android guarantees, and what it doesn't

| Fact, from the docs | What it means here |
|---|---|
| Emergency calls always use the phone's built-in dialer | bubblePhone can't break them |
| Returning no service to Telecom falls back to the built-in dialer | A safety net for some failures, not for a frozen screen |
| An app takes over ringing only if it declares `IN_CALL_SERVICE_RINGING` | The phone rings until slice 4. Our own ringing comes when the rest is proven |
| A screening app must answer within 5 seconds | Decide from what is already in memory |
| Another app can hold the call screening role | Strangers may then not be ours to quiet. Settings must show it |
| `getConnectTimeMillis()` should not drive a call timer | Count from our own clock when the call becomes active |
| `setAudioRoute` is deprecated from API 34 | Use call endpoints there, the old call on Android 13 |
| Only the system, the default SMS app, the default phone app and carrier apps can use the blocked list | A number blocked here can't text you either: Android deletes its new texts before any SMS app gets them |
| The phone role includes the SMS permissions, and Android 17 doesn't delay codes for it | Clues and the code alert need no help from Bubble |
| Material shapes are experimental in material3 1.5.0 | They need an opt-in and may change with an update |

## Approaches considered

| Approach | For | Against | Result |
|---|---|---|---|
| **A separate native app** | Full use of the phone role; Bubble's tools and design carry over | Some copied code | **Picked** |
| Calls inside Bubble | One app | Two default roles in one app; a crash takes texts and calls down together | Not picked |
| Build on an existing open-source dialer | Years of device fixes | Its structure and look fight this design | Not picked. Worth reading when a phone misbehaves |

## Build order

Each slice works on its own and ships as small PRs of 10 files or fewer. The plan for a slice is written when it starts.

| # | Slice | Done when |
|---|---|---|
| 1 | **First call** ([plan](../plans/2026-12-15-slice-1-first-call.md)) | Real calls made and answered on both SIMs, locked and unlocked, in shuffled colours |
| 2 | **Every day** | Home, Calls, People, Person, search, photos, missed call notifications. Daily use starts here |
| 3 | **Memory** | Next time you talk, call notes, reminders, after-call, save for a week, block |
| 4 | **Our own ringing** | Ringtone, buzz, soft start, turn over to hush, ring on silent, the name in earphones |
| 5 | **Strangers** | Quiet unless expected, clues and the code alert. First step: update the privacy policy |
| 6 | **Minutes and the rest** | Minutes, remaining settings, two weeks of daily use, 1.0 |

## Testing
- **Plain rules get unit tests:** the colour shuffle, pill widths, which line shows under a name, who counts as expected, keypad matching, minute totals.
- **Screens:** screenshot tests by day, by night, in Bangla and at 130% text, as in Bubble.
- **Calls:** a checklist on a real phone for every release. An emulator can't prove that a phone rings in a pocket.

## Risks

| Risk | What we do |
|---|---|
| A bug silences the phone | Android rings until slice 4, and slice 4 falls back to the system ringtone on any error |
| Phone makers kill or restrict background apps | Test on the owner's phone in slice 1, before anything else is built |
| Google Play refuses a phone app that reads texts | It works for installs from GitHub. A Play version asks for approval or leaves out clues and the code alert |
| A fake delivery text makes a scammer look expected | "Probably", the text itself, a warning, and no colour |
| Random colours make callers harder to recognise | The name is the largest thing on the screen, and one colour can be kept per person |

## To confirm while building
- The system rings when `IN_CALL_SERVICE_RINGING` is left out, on the owner's phone (slice 1).
- `*` and `#` codes placed through Telecom behave as in the built-in dialer (slice 1).
- The default phone app's screening service is used when no other app holds the screening role (slice 5).
- Ring even on silent works within Do Not Disturb's rules (slice 4).
- The owner's phone grants reading texts with the phone role, and shows a code at once (slice 5).
- A code that arrives during a call raises the alert, on each SIM. While one SIM is on a call, the other may not receive texts (slice 5).

## Sources (read 2026-12-15)
[Default phone app](https://developer.android.com/develop/connectivity/telecom/dialer-app) · [InCallService](https://developer.android.com/reference/android/telecom/InCallService) · [Call](https://developer.android.com/reference/android/telecom/Call) · [Call.Details](https://developer.android.com/reference/android/telecom/Call.Details) · [CallScreeningService](https://developer.android.com/reference/android/telecom/CallScreeningService) · [Screening responses](https://developer.android.com/reference/android/telecom/CallScreeningService.CallResponse.Builder) · [Blocked numbers](https://developer.android.com/reference/android/provider/BlockedNumberContract) · [TelecomManager](https://developer.android.com/reference/android/telecom/TelecomManager) · [Call log](https://developer.android.com/reference/android/provider/CallLog.Calls) · [CallStyle](https://developer.android.com/develop/ui/views/notifications/call-style) · [Full-screen limits](https://source.android.com/docs/core/permissions/fsi-limits) · [Contact photos](https://developer.android.com/reference/android/provider/ContactsContract.Contacts.Photo) · [MaterialShapes](https://developer.android.com/reference/kotlin/androidx/compose/material3/MaterialShapes) · [Phone role permissions](https://android.googlesource.com/platform/packages/modules/Permission/+/refs/heads/main/PermissionController/res/xml/roles.xml) · [Codes on Android 17](https://developer.android.com/about/versions/17/behavior-changes-17) · [Play SMS and call log policy](https://support.google.com/googleplay/android-developer/answer/10208820)
