# bubblePhone

A free, open-source phone app for Android, from the maker of [Bubble](https://github.com/Saif64/bubble) and [bubbleMail](https://github.com/Saif64/bubblemail). Calls are drawn as long as they lasted, every call rings in a new colour, and strangers stay quiet unless you expect them.

> **Status:** built, and being tested on real phones before the first release. There's no download yet.

<table>
  <tr>
    <td><img src="design/screens/18-call-violet.png" width="200" alt="Rafi is calling on a violet screen, with his name echoing behind it"></td>
    <td><img src="design/screens/19-call-sky.png" width="200" alt="Nusrat is calling on a sky blue screen, with her photo in a cookie shape"></td>
    <td><img src="design/screens/21-call-mint.png" width="200" alt="A contact with a Bangla name is calling on a mint screen"></td>
    <td><img src="design/screens/22-call-forest.png" width="200" alt="Bhaiya is calling on a green screen, with the local time in Toronto"></td>
  </tr>
</table>

## Every day

<table>
  <tr>
    <td><img src="design/screens/01-home.png" width="200" alt="Home: who is waiting for a call back"></td>
    <td><img src="design/screens/02-home-night.png" width="200" alt="Home at night in ink and lime, with nobody waiting and today's calls as pills"></td>
    <td><img src="design/screens/23-home-widgets.png" width="200" alt="Home widgets: a birthday today, minutes left in a pack, and your week in calls"></td>
    <td><img src="design/screens/03-calls.png" width="200" alt="Calls: theirs on the left, yours on the right, longer pills for longer calls"></td>
  </tr>
  <tr>
    <td><b>Home</b><br>Who is waiting on you</td>
    <td><b>Night</b><br>Nobody is, so it says so</td>
    <td><b>Widgets</b><br>Birthdays, minutes, your week</td>
    <td><b>Calls</b><br>A longer pill is a longer talk</td>
  </tr>
  <tr>
    <td><img src="design/screens/04-people.png" width="200" alt="People as colour tiles, with a number saved for a week"></td>
    <td><img src="design/screens/05-person.png" width="200" alt="One person: what to say next time, and this month's calls"></td>
    <td><img src="design/screens/06-keypad.png" width="200" alt="Keypad matching names as you type, with a call button for each SIM"></td>
  </tr>
  <tr>
    <td><b>People</b><br>Numbers saved for a week</td>
    <td><b>A person</b><br>What to say next time</td>
    <td><b>Keypad</b><br>Spell a name, pick a SIM</td>
  </tr>
</table>

Swipe between Home, Calls and People, and swipe back from any screen to see where it goes before you let go. Hold a call or a person for a quick sheet: call on either SIM, remind me later, text, copy, block.

## Someone you know

<table>
  <tr>
    <td><img src="design/screens/07-ringing-name.png" width="200" alt="Ammu is calling on a coral screen, with the name echoing and a note to self"></td>
    <td><img src="design/screens/12-ringing-photo.png" width="200" alt="Ammu is calling on an amber screen, with her photo in a flower shape"></td>
    <td><img src="design/screens/13-on-call-photo.png" width="200" alt="On a call with Nusrat: her photo large in a ring that fills with the minutes"></td>
    <td><img src="design/screens/08-on-call.png" width="200" alt="On a call with Ammu: timer, notes and controls"></td>
  </tr>
  <tr>
    <td><b>By name</b><br>The name echoes as it rings</td>
    <td><b>By photo</b><br>And what you wanted to say</td>
    <td><b>Talking</b><br>The ring fills as you talk</td>
    <td><b>Notes</b><br>Kept with the call</td>
  </tr>
</table>

## On a call

<table>
  <tr>
    <td><img src="design/screens/20-on-call-sky.png" width="200" alt="On a call with Nusrat in the same sky blue as the ringing screen"></td>
    <td><img src="design/screens/09-stranger.png" width="200" alt="A stranger is calling, and a text suggests it is a parcel rider"></td>
    <td><img src="design/screens/10-code-alert.png" width="200" alt="A warning not to read out a code that arrived during a stranger's call"></td>
    <td><img src="design/screens/11-after-call.png" width="200" alt="After a stranger's call: save for a week, save, or block"></td>
  </tr>
  <tr>
    <td><b>Same colour</b><br>One colour for the whole call</td>
    <td><b>A stranger</b><br>No colour, maybe a clue</td>
    <td><b>A code arrives</b><br>Don't read it out</td>
    <td><b>Afterwards</b><br>Keep it for a week, or block</td>
  </tr>
</table>

## Settings

<table>
  <tr>
    <td><img src="design/screens/14-contact-look.png" width="200" alt="How one person rings: photo or name, colour, ringtone and buzz"></td>
    <td><img src="design/screens/15-settings.png" width="200" alt="Settings on one screen: ringing, calls, widgets, photos and privacy"></td>
    <td><img src="design/screens/16-strangers.png" width="200" alt="Strangers: quiet unless expected, and who counts as expected"></td>
    <td><img src="design/screens/17-minutes.png" width="200" alt="Minutes left in a prepaid pack, and who they went to"></td>
  </tr>
  <tr>
    <td><b>How they ring</b><br>Colour, tone and buzz</td>
    <td><b>Settings</b><br>Everything on one screen</td>
    <td><b>Strangers</b><br>Quiet, unless you expect them</td>
    <td><b>Minutes</b><br>What's left in your pack</td>
  </tr>
</table>

These are all 23 screens, drawn by the app itself in its screenshot tests. The pictures are in [`design/screens`](design/screens). Names, numbers and faces are made up.

## The plan

- [Design spec](.10x/specs/2026-12-15-bubblephone-design.md): what it does and how it will be built
- [First plan](.10x/plans/2026-12-15-slice-1-first-call.md): make and take a real call
- [Status](.10x/status.md) and [how releases work](RELEASING.md)

It will need Android 13 or newer, and it will never ask for internet access.

## Privacy

Your calls, contacts and notes stay on your phone. Read the [privacy policy](https://saif64.github.io/bubblephone/privacy.html), served by GitHub Pages from [`docs/`](docs).

## License

[GPL-3.0](LICENSE). Icons: [Lucide](https://lucide.dev) ([ISC](design/icons/LICENSE-lucide)). The pictures use [Inter](https://rsms.me/inter/), [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) and [Noto Sans Bengali](https://fonts.google.com/noto/specimen/Noto+Sans+Bengali), all OFL-1.1 ([the one in `docs/`](docs/LICENSE-bricolage.txt)). The app ships the first two, with [their licences](app/src/main/assets/licenses).
