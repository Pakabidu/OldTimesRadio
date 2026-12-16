# Old Times Radio

**Internet radio for Android, built as a 1940s portable wireless set that has sat on a
sideboard for decades.**

Black alligator leatherette, a leather carrying handle on copper brackets, a speaker grille
with the valves glowing warm through the cloth, a lit amber meter whose needle swings with the
music, five black push-buttons on an etched chrome plate, and the station log typed up in the
open lid. Chrome worn through to brass, scratches, dust on the glass, a coffee ring on the lid.
It plays real internet radio streams, with the conveniences you'd expect from a modern player.

### [⬇ Download the latest APK](https://github.com/Pakabidu/OldTimesRadio/releases/download/latest/OldTimesRadio.apk)

Android 8.0 or newer. Install the APK (Android will ask you to allow installs from your
browser or file manager once). After that the set looks for new versions by itself and
offers to install them.

## Screenshots

<!-- Screenshots go here: docs/screenshots/*.png -->
_Coming soon._

## On the set

- **Station buttons.** Tap one to play, tap the lit one again to switch off. The first five
  stations in the log sit on the buttons, each under a little backlit name window.
- **The meter** swings with the station's loudness; two amber jewel dial lamps warm up and
  flicker as a station tunes in.
- **The magic eye**, a green tuning indicator on the grille, pulses with the music.
- **Now-playing window** shows the song and performer when the station sends them.
- **♥ Heart button** saves the song that's on to *Favourite Songs* in the lid; tap a saved
  song to find it on YouTube or Spotify.
- **Listening now**: a lit badge on the speaker shows how many people are playing
  Old Times Radio right now.

### Switches and knobs

| Control | What it does |
|---|---|
| **CLOSE** | Stops the station (and any speaker it's casting to) and closes the app. |
| **CAST** | Plays on a Chromecast, Google/Nest speaker or Cast TV, or a DLNA/UPnP renderer (many smart TVs, Sonos, AV receivers, Kodi) on your Wi-Fi. |
| **SCREEN ON** | Keeps the phone's screen awake while the set is open. |
| **MOOD LIGHT** | Dims the room so the dials, lamps, lists and buttons glow. |
| **SLEEP** | 15, 30, 60 or 90 minutes; the pointer winds back as time runs down, and the set fades out and switches itself off. |

### In the lid

- **Station log**: add any Shoutcast/Icecast stream (MP3 or AAC), give it a name and a
  button label; long-press to change, move or remove a station.
- **Favourite songs** saved with the heart.
- **Help**, explaining every part of the set.

### Out and about

- Keeps playing in the background with the screen off, with a notification and lock-screen
  controls.
- **Bluetooth car stereos and headphones** show the song, performer and station; the car's
  next/previous buttons change station, and Pause/Play bring the same station back.
- **Reconnects by itself** if the internet drops out, as soon as it's back.

### At Christmas

From 1 December to 31 January the set is dressed for the season the way a family would have
done in the forties: a fir garland with old painted bulbs, mercury-glass baubles, a velvet bow
and holly, and a string of lights down the sides. It comes down by itself on 1 February.

## Stations

A few stations come with the set (old-time radio, jazz and lounge). Streams come and go, so
if one stops working, long-press it and put in another address. Any Shoutcast or Icecast
stream works; directories such as [radio-browser.info](https://www.radio-browser.info) list
thousands.

## Privacy

- **No accounts, no ads, no tracking.**
- **Listening now** counter: while a station is actually playing, the set sends a random,
  anonymous number to the counter's database once a minute, and removes it when it stops.
  Nothing about you, where you are or what you listen to is sent. Turn it off in Help
  (*Count me in*).
- **Updates**: the set checks this page's latest release for a newer build.
- **Casting** talks only to speakers on your own Wi-Fi.

## Building

Kotlin, with every part of the set drawn in code (no layout XML). Media3 ExoPlayer plays the
streams. CI (`.github/workflows/build.yml`) runs the unit tests and builds the APK on every
push; builds from `main` are published as the
[`latest` release](https://github.com/Pakabidu/OldTimesRadio/releases/tag/latest), which the
in-app updater reads.

```
gradle :app:testDebugUnitTest :app:assembleDebug
```

## Credits

- Lettering: [Josefin Sans](https://github.com/ThomasJockin/JosefinSansFont-master) by
  Santiago Orozco (SIL Open Font License) and Special Elite by Astigmatic (Apache License 2.0).
  Both are bundled with their licences in `app/src/main/assets/fonts`.
- Styled after the classic portable sets of the 1940s, without any maker's names or logos.
