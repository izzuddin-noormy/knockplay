<p align="center">
  <img src="docs/icon.png" width="112" alt="KnockPlay icon">
</p>

<h1 align="center">KnockPlay</h1>

<p align="center">
  Knock on your phone to control your music, even locked in your pocket —<br>
  knock once to wake it, then play, pause and skip YouTube, YouTube Music and Spotify on the Samsung Galaxy S22 Ultra.
</p>

<p align="center">
  <a href="#download"><b>Download</b></a> &nbsp;·&nbsp;
  <a href="#build-and-run"><b>Build it yourself</b></a> &nbsp;·&nbsp;
  <a href="#how-detection-works"><b>How it works</b></a>
</p>

<p align="center">
  <img src="docs/hero.png" width="820" alt="KnockPlay: home with the phone in a pocket, a position detail and walking">
</p>

## What it does

- **Knock gestures.** Single, double and triple knocks on the back of the phone, each mapped to Play/Pause, Next, Previous, Volume up/down, or nothing. Tap a gesture card to switch it on or off, and long-press it to change its action.
- **Wake knock.** One knock only wakes KnockPlay (one long buzz). Your next knock within 5 seconds does the real job. A stray jolt while you walk can at most wake it, never change your music. Each command keeps it awake a little longer, so you can skip twice in a row. You can require it always, only while moving, or turn it off.
- **Works locked and in a pocket.** A foreground service keeps listening with the screen off. Commands go to the app that's actually playing through Android's media session, the same route a Bluetooth headset button takes.
- **Ignores walking and running.** KnockPlay judges every jolt on strength, sharpness, width, direction and timing, and it raises the bar while you're moving. A footstep is a smooth thud and a knock is a sharp ring, so footsteps don't toggle your music.
- **Knows where the phone is.** On a table, in your hand, in a pocket while standing or sitting, or walking or running. It works this out from movement, step rate, tilt and the proximity sensor.
- **Learns your knock.** A 45-second guided session per position records your normal movement and then eight knocks. From that it learns a threshold, sharpness, width and knock direction for that position, and switches to it automatically.
- **3D apartment.** An isometric room with lamps, cutaway walls and drag-to-rotate. A glowing marker flies to the phone's spot: desk, kitchen island, jacket pocket, sofa, or the garden path when you're on the move. Each knock sends ripples out from it.
- **Confirmation buzz.** One, two or three short vibrations tell you which gesture was recognised, without looking.
- **Quick Settings tile.** Switch knock control on or off from the notification shade.

The app is plain Kotlin and Jetpack Compose. The 3D room is a small isometric renderer written in Kotlin, with no game engine and no network access.

## Download

1. On the phone, open the latest [Release](../../releases/latest) and download `KnockPlay-x.y.z.apk`.
2. Open the APK. If Android asks, allow **Install unknown apps** for your browser or My Files.
3. Open KnockPlay and tap the blue power button.
4. Tap **Setup** and fix anything marked there: notifications, battery set to Unrestricted, and media access.
5. Samsung only: go to Settings → Battery → Background usage limits → **Never sleeping apps** and add KnockPlay.

### If the install is blocked

| Message | Fix |
|---|---|
| Blocked by **Auto Blocker** | Settings → Security and privacy → Auto Blocker → off. Install, then turn it back on. |
| **Play Protect** warning | More details → Install anyway. It appears only because the app isn't from the Play Store. |
| **App not installed** | Uninstall the previous KnockPlay first (see *Signing* below). |

### Signing

Each CI build is signed with a one-off key unless the repo secrets `KNOCKPLAY_KEYSTORE_B64` and `KNOCKPLAY_STORE_PASSWORD` are set. Without them, uninstall the old version before installing a new one. With them, updates install in place.

## Requirements

| | |
|---|---|
| Phone | Android 12 or later. Tuned for the Samsung Galaxy S22 Ultra; other phones with an accelerometer work too. |
| Apps | Any app with a media session: YouTube, YouTube Music, Spotify and most players. |
| Build | JDK 17 and Gradle 8.11, or just push to GitHub and let Actions build it. |

## Build and run

```sh
git clone https://github.com/izzuddin-noormy/knockplay
cd knockplay
gradle :app:testReleaseUnitTest --tests '*KnockDetectorTest'   # detector tests
gradle :app:assembleRelease                                     # needs the signing env vars, see below
```

For a local release build, create `keystore/knockplay.jks` (alias `knockplay`) and export `KNOCKPLAY_STORE_PASSWORD`. Every push to `main` builds a signed APK in GitHub Actions and publishes it as a Release, along with screenshots of the real screens.

## Using it

| Do this | What happens |
|---|---|
| Knock once | Wakes KnockPlay: one long buzz, and the room marker turns amber |
| …then knock once | Play / Pause |
| …then knock twice | Next track (next video on YouTube) |
| …then knock three times | Previous track (goes back a track, rather than restarting the current one, if media access is allowed) |
| Wait | Falls asleep again after 5 s (adjustable in the sliders screen) |
| Tap a position tile | The room zooms in to that spot, with sensitivity, gestures and training |
| Tap a gesture card | Switches that gesture on or off |
| Long-press a gesture card | Changes its action |
| Drag the room sideways | Rotates the apartment |
| Sliders button | Live knock meter, time between knocks, and options |

<p align="center">
  <img src="docs/screens/home-table.png" width="260" alt="Home with the phone on a table">
  &nbsp;&nbsp;
  <img src="docs/screens/home-off.png" width="260" alt="Home with knock control off">
</p>

## Positions

<p align="center">
  <img src="docs/positions.png" width="820" alt="The six positions in the 3D room: table, hand, pocket, sitting, walking, running">
</p>

| Position | How it's detected | Marker in the room |
|---|---|---|
| On a table | Lying flat, almost no movement, uncovered | Desk |
| In your hand | Uncovered, small hand movements | Kitchen island |
| In pocket | Covered, upright, standing still | Jacket on the coat rack |
| Sitting | Covered, phone tilted along your thigh | Sofa |
| Walking | Steady body movement, about 1.6–2.1 steps a second | Garden path, with footprints |
| Running | Strong movement, about 2.5 or more steps a second | Garden path, faster |

## Train your knock

<p align="center">
  <img src="docs/screens/detail-sitting.png" width="280" alt="A position zoomed in, with sensitivity, gestures and training">
</p>

Open a position and tap the blue button. You won't need to look at the screen:

1. **5 s:** put the phone where it will be. A long buzz starts the recording.
2. **15 s:** do the activity normally (walk, sit…) **without knocking**.
3. **8 short buzzes:** knock once, firmly, right after each one.
4. **Two long buzzes:** done. The large number shows how many of your knocks it learned to catch.

KnockPlay picks the threshold, sharpness, width and direction limits that catch the most of your knocks with no false triggers from the movement it recorded. You can share the raw recording as a CSV from the detail screen if you want the detector tuned further.

## How detection works

Every sharp spike in the 200 Hz accelerometer signal is judged before it counts as a knock:

- **Strength:** above the threshold for the current position. While you're moving it's raised 1.8×, and it must be at least 1.4× the strongest recent footstep.
- **Sharpness:** the largest sample-to-sample change relative to the peak. Knocks ring (about 1.5–2.1) and footsteps are smooth (about 0.3–0.5).
- **Width:** a knock lasts only a few milliseconds.
- **Timing:** the first knock must follow a pause, and any non-knock jolt inside a gesture cancels it. Four or more knocks are treated as noise.
- **Direction:** with a trained profile, the jolt must hit the phone from the same side as your trained knocks.

Results on simulated pocket traces, from the unit tests and simulator in [`app/src/test`](app/src/test):

| Scenario (no knocks) | First version | Now (automatic) |
|---|---|---|
| Walking, 10 min | 202 false gestures | 0 |
| Running, 10 min | 75 false gestures | 0 |
| Standing / sitting | 0 | 0 |

These come from synthetic data. Real pockets differ, so training on your own phone is the best way to tune it.

## Privacy

KnockPlay has no internet permission. Sensor data never leaves the phone.

| Stored on the phone | Contents |
|---|---|
| App settings | Gestures, sensitivity, options, trained profiles (numbers only) |
| `cache/knock_training.csv` | The last training recording, shared only if you choose to |

| Permission | Why |
|---|---|
| Foreground service, wake lock | Keep listening while locked |
| High sampling rate sensors | 200 Hz accelerometer for sharp knocks |
| Notifications | Required by Android for the foreground service |
| Media access (optional) | Control the app that's playing; true "previous track" |
| Vibrate | The confirmation buzz |

## Development

```
app/src/main/java/com/izzuddin/knockplay/
  KnockDetector.kt   knock detection, position detection
  Profiles.kt        scenarios, trained profiles, learning
  KnockService.kt    foreground service, sensors, gestures
  Trainer.kt         guided training with haptic cues
  MediaControl.kt    media session / media key commands
  MainActivity.kt    screens (home, detail, tune)
  ui/Room.kt         isometric 3D room renderer (plain Kotlin)
  ui/RoomScene.kt    room + marker + ripples in Compose
  ui/Components.kt   tiles, cards, sliders
app/src/test/
  Sim.kt             synthetic accelerometer traces (table, pocket, walk, run, sit)
  KnockDetectorTest  behaviour tests
  ScreenshotTest     renders the real screens with Robolectric
```

| Command | What it checks |
|---|---|
| `gradle :app:testReleaseUnitTest --tests '*KnockDetectorTest'` | Knocks, false triggers while walking and running, training, position detection |
| `gradle :app:testDebugUnitTest --tests '*ScreenshotTest'` | Writes PNGs of the screens to `app/build/screens` |

## Limitations

- Detection thresholds come from simulated data until you train each position on your own phone.
- Knocking while running is hard to separate from impacts, so only firm knocks get through.
- Always-on listening keeps the accelerometer and proximity sensor running, which costs some battery.
- Heavy bass through the phone's own speaker can occasionally look like a knock. Earbuds are fine.
- YouTube "next" needs a playlist or autoplay queue.

## Acknowledgements and disclaimer

The UI is inspired by [House Control](https://github.com/0xProbabillity/house-control) by 0xProbabillity. KnockPlay isn't affiliated with Samsung, Google, YouTube or Spotify; their names are used only to describe compatibility.

## License

[MIT](LICENSE)
