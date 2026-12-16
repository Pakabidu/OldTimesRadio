# Old Times Radio — notes for Claude

Old Times Radio is an Android internet radio player (Kotlin, views built in code, no
layout XML), drawn as a 1940s portable wireless set. It is a standalone project: don't
mention or link any other app of the user's in code, docs, Help or commit messages.

## Design direction (always)

The whole app must feel like **warm, old radio equipment in used condition**: not just
"vintage", but a set that has sat on a sideboard for decades:

- **Warm light.** Dials, meters, jewel lamps, name windows and the valve glow behind the
  grille glow amber/orange like valve-era lamps behind old glass. Lit things should look
  lit; prefer warm wattage over cold white. The only green is the magic eye; the only
  red is the lit heart. Lights warm
  up and dim with the set (`BroadcastSetView`'s lamp glow, `onLight`). Anything lit
  implements `MoodGlow` so it glows under the mood light.
- **Used, not new.** Use the `Wear` helpers (scratches, scuffs, grime, dust, chips,
  rubbed lettering, rust, coffee rings) and `WornDrawable` on new panels and buttons.
  Chrome wears through to brass, plating to bare metal, paint chips at edges.
- **Period materials.** Black alligator leatherette, bakelite, etched/mottled chrome
  (`Hardware.plate`), slotted screws, brass/copper hardware, cream engraved lettering,
  gold dial scales, faceted jewel lamps (`Hardware.jewel`), backlit glass (`Screen`).
- **Lettering.** Two free fonts in `assets/fonts` with their licences: `Radio.LABEL` is
  Josefin Sans Bold (OFL, 1920s–30s geometric deco) for everything engraved or lit on the set; `Radio.BODY`
  is Special Elite (Apache 2.0, worn typewriter) for the lid's lists and Help. Loaded by
  `Radio.loadFonts` before the views are built. The Christmas card keeps a system script; the version line is mono.
- **Readable for older eyes.** Custom-drawn text uses the `t` text unit (1.3–1.5× and
  follows the system font scale); TextViews 13sp and up. Long labels shrink with
  `fitText` rather than overflow.
- **Restraint.** Add detail where a real set would have it; don't clutter.
- One cabinet only: the 1940s portable (styled after the classic portable sets, without
  any maker's names or logos).

## How it fits together

- `StreamService`: Media3 ExoPlayer foreground service. It holds the playing state, the
  ICY "now playing" title, the loudness meter and the sleep timer (fade, then off). It
  runs a Media3 `MediaSession` whose metadata (built by `Tags`: song / artist / station)
  is what Bluetooth AVRCP car stereos show; tags go on the media item (which beats the
  stream's own), and next/previous step through the log. The
  UI listens via `StreamService.listen`. Dropouts (network errors, the stream ending
  or stalling) reconnect with back-off per `Reconnect` (pure, tested) and immediately when the
  network returns; a car's Stop/Pause only pauses (session kept), Play resumes or retunes. It finds the playing station by URL, so the log
  can be reordered.
- `BroadcastSetView`: the meter and the five preset buttons (the first five stations in
  the log). `GrilleView`: speaker, valve glow and magic eye (a full green disc
  pulsing with the music level). `TonePlateView`: CLOSE
  (stops everything and kills the app), CAST, SCREEN ON (FLAG_KEEP_SCREEN_ON, remembered),
  MOOD LIGHT and SLEEP. (SOUND/mute was
  removed; the mute plumbing is dormant and `Store.sound` is forced on.) `NowPlayingView`: the lit title window.
- `Caster`: casting to Google Cast (Default Media Receiver; `CastSetup` is the options
  provider) and DLNA renderers (`Upnp`: SSDP search, device description, AVTransport /
  RenderingControl SOAP; pure java.net, tested against a fake renderer in `UpnpTest`).
  DLNA renderers are never handed the station's own URL: `Relay` (pure java.net, tested in
  `RelayTest`) serves it from the phone as plain http on the LAN (no ICY, https unwrapped,
  normalised Content-Type, DLNA streaming headers), labelled with the renderer's own
  protocolInfo from ConnectionManager GetProtocolInfo (`Upnp.pickProtocol`), DIDL class
  musicTrack, Play retried. `RelayService` (foreground, wake + Wi-Fi locks) keeps it alive.
  `MainActivity`'s `playState()`/`play()`/`stopPlaying()` send everything to the cast
  speaker when one is connected, otherwise to `StreamService`. Device picking uses our own
  dialog via `MediaRouter`, not `MediaRouteButton` (that needs an AppCompat theme).
- Favourites: the heart on `NowPlayingView` saves `FavouriteSong`s (`Favourites`: pure
  rules and the YouTube/Spotify search links). No playlist export (the user removed it).
- Christmas (1 Dec–31 Jan, `Season`, tested), kept modest but over the whole stack:
  `ChristmasView` dresses the case's top edge (light fir garland, pine cones, painted C9
  bulbs, a little lametta, three mercury-glass baubles clear of the magic eye, a velvet bow
  with holly) and, with `lid = true`, the lid (small bough, lights, a greeting card);
  `SideLightsView` runs a slim string of small bulbs down both sides of the case and of the
  lid; `HollyCornersView` puts holly on the bottom corners of both. Still parts are cached in
  a bitmap; bulbs and tinsel animate at ~14 fps. The coloured lights are the one seasonal
  exception to the warm-light colour rules. Decorations don't take touches.
- Listener counter: `Presence` (pure, tested) + `Listeners` talk to the owner's Firebase
  Realtime Database over REST (no SDK): while a station actually plays, `StreamService` PUTs
  `presence/<anonymous id>` with a server timestamp every minute and DELETEs it on stop/pause;
  `MainActivity` reads the count each minute while open into `GrilleView.listeners` (the lit
  LISTENING NOW badge at the foot of the grille). Help has a Count me in switch. The DB rules
  only allow reading /presence and writing your own 20-char id with t == now. To undo the
  feature: the branch `before-listener-counter` is the set just before it.
- `LitPanel`: the ruled lists in the lid (station log, favourites); backlit amber with
  glowing lettering when the mood light is on.
- `Store`: preferences, including the station log as JSON.
- `Updater`: reads the `latest` GitHub release of `Pakabidu/OldTimesRadio`.

## Working on it

- No Android SDK in the cloud container: the app can't be built locally. CI
  (`.github/workflows/build.yml`) runs unit tests and builds the APK on every push;
  watch it. Only builds from `main` are published as releases (with `version.txt`),
  which the in-app updater reads (it checks on every start, and at most hourly on return).
- Pure-Kotlin modules (`Stations`, `Sleep`, `Tags`, `Upnp`, `Favourites`, `Reconnect`, `Season`, `Presence`, `Relay`) have JVM tests in `app/src/test`. Run them
  locally with a plain Kotlin/JVM Gradle project. Keep new rules pure so they're testable.
  Tests compile against android.jar on CI: no JDK-only APIs (e.g. `com.sun.net.httpserver`).
- Preview custom-drawn UI with a browser canvas mock (same geometry) before pushing.
- Watch for name clashes in the single `uk.dx.oldtimesradio` package (e.g. `Station`).
- Default stream URLs can't be checked from the cloud container (the network blocks
  them); say so rather than claiming they play.
- Versioning: `versionName` stays "1.0" until the user says otherwise; only the build
  number (`versionCode` = CI run number) changes.
