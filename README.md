# KnockPlay

Knock on your Samsung S22 Ultra to control YouTube and Spotify, including when the phone is locked or in your pocket.

| Gesture | Default action |
|---|---|
| 1 knock | Play / Pause |
| 2 knocks | Next track / next video |
| 3 knocks | Previous track |

You can change each gesture's action in the app. The options are Play/Pause, Next, Previous, Volume up, Volume down and Do nothing.

## Install
1. Open the latest **Release** on your phone and download `KnockPlay-*.apk`.
2. Open the APK and allow "Install unknown apps" for your browser when asked.
3. In the app, turn on **Knock control** and tap **Fix** on each item in the Setup list.
4. Samsung: Settings → Battery → Background usage limits → **Never sleeping apps** → add KnockPlay.

## How detection works
The accelerometer runs at 200 Hz in a foreground service and keeps running when the screen is off. A knock is counted only when:
- it's a short, sharp spike (no more than 45 ms) above an adaptive threshold
- the phone was still for at least 600 ms before the first knock (this filters out footsteps)
- nothing else spiked while the gesture was being collected.

More than 3 knocks in a row are ignored as noise. See `KnockDetector.kt` and its unit tests.

## Build
Every push to `main` runs the unit tests, builds a signed APK, and publishes it as a GitHub Release.
Signing: set the repo secrets `KNOCKPLAY_KEYSTORE_B64` (a base64-encoded .jks with alias `knockplay`) and `KNOCKPLAY_STORE_PASSWORD`. Every build then installs over the previous one. If they aren't set, CI signs each build with a one-off key, and you'll need to uninstall the old version before installing a new one.
