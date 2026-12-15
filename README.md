# bubblePhone

A free, open-source phone app for Android, from the maker of [Bubble](https://github.com/Saif64/bubble) and [bubbleMail](https://github.com/Saif64/bubblemail). Calls are drawn as long as they lasted, every call rings in a new colour, and strangers stay quiet unless you expect them.

> **Status:** designed, not built yet. There's no download.

<table>
  <tr>
    <td><img src="design/screens/18-call-violet.png" width="200" alt="Rafi is calling on a violet screen, with his name echoing four times"></td>
    <td><img src="design/screens/19-call-pink.png" width="200" alt="Nusrat is calling on a pink screen, with a photo in a cookie shape"></td>
    <td><img src="design/screens/21-call-mint.png" width="200" alt="A contact with a Bangla name is calling on a mint screen"></td>
    <td><img src="design/screens/22-call-forest.png" width="200" alt="Bhaiya is calling on a green screen, with the local time in Toronto"></td>
  </tr>
</table>

## Every day

<table>
  <tr>
    <td><img src="design/screens/01-home.png" width="200" alt="Home: who is waiting for a call back"></td>
    <td><img src="design/screens/02-home-night.png" width="200" alt="Home at night with nobody waiting, and today's calls as pills"></td>
    <td><img src="design/screens/03-calls.png" width="200" alt="Calls: theirs on the left, yours on the right, longer pills for longer calls"></td>
    <td><img src="design/screens/13-people-photos.png" width="200" alt="People with photos"></td>
  </tr>
  <tr>
    <td><b>Home</b><br>Who is waiting on you</td>
    <td><b>Night</b><br>Nobody is, so it says so</td>
    <td><b>Calls</b><br>A longer pill is a longer talk</td>
    <td><b>People</b><br>Photos where you have them</td>
  </tr>
  <tr>
    <td><img src="design/screens/05-person.png" width="200" alt="One person: what to say next time, and this month's calls"></td>
    <td><img src="design/screens/06-keypad.png" width="200" alt="Keypad matching names as you type, with a call button for each SIM"></td>
    <td><img src="design/screens/14-contact-look.png" width="200" alt="How one person rings: photo or name, colour, ringtone and buzz"></td>
    <td><img src="design/screens/17-minutes.png" width="200" alt="Minutes left in a prepaid pack"></td>
  </tr>
  <tr>
    <td><b>A person</b><br>What to say next time</td>
    <td><b>Keypad</b><br>Spell a name, pick a SIM</td>
    <td><b>How they ring</b><br>Colour, tone and buzz</td>
    <td><b>Minutes</b><br>What's left in your pack</td>
  </tr>
</table>

## On a call

<table>
  <tr>
    <td><img src="design/screens/20-on-call-pink.png" width="200" alt="On a call: the timer, a growing pill, notes and controls"></td>
    <td><img src="design/screens/09-stranger.png" width="200" alt="A stranger is calling, and a text suggests it is a parcel rider"></td>
    <td><img src="design/screens/10-code-alert.png" width="200" alt="A warning not to read out a code that arrived during a stranger's call"></td>
    <td><img src="design/screens/11-after-call.png" width="200" alt="After a stranger's call: save for a week, save, or block"></td>
  </tr>
  <tr>
    <td><b>Talking</b><br>Notes stay with the call</td>
    <td><b>A stranger</b><br>No colour, maybe a clue</td>
    <td><b>A code arrives</b><br>Don't read it out</td>
    <td><b>Afterwards</b><br>Keep it for a week, or block</td>
  </tr>
</table>

All 23 screens are in [`design/screens`](design/screens), or on one page: download [`design/screens.html`](design/screens.html) and open it in a browser. Names, numbers and faces are made up.

## The plan

- [Design spec](.10x/specs/2026-12-15-bubblephone-design.md): what it does and how it will be built
- [First plan](.10x/plans/2026-12-15-slice-1-first-call.md): make and take a real call
- [Status](.10x/status.md)

It will need Android 13 or newer, and it will never ask for internet access.

## License

[GPL-3.0](LICENSE). Icons: [Lucide](https://lucide.dev) ([ISC](design/icons/LICENSE-lucide)). The pictures use [Inter](https://rsms.me/inter/), [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) and [Noto Sans Bengali](https://fonts.google.com/noto/specimen/Noto+Sans+Bengali), all OFL-1.1.
