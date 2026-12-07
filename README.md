# Global Radio

An Android (13+) internet radio app for phones and tablets, inspired by multi-band smart radios.

- 50,000+ stations worldwide via the free [Radio Browser](https://www.radio-browser.info) directory
- Search by name, country or genre
- Background playback with notification / lock-screen / Bluetooth controls (Media3)
- Now-playing song titles (ICY metadata)
- Favourites, recent stations, your own custom stream URLs
- Bass / treble tone controls, sleep timer
- Stream recording to `Music/GlobalRadio`
- Adaptive UI: bottom bar (phone), rail (tablet), side player pane (large screens)

## Build

CI builds a debug APK on every push (Actions → *Build APK* → artifact `GlobalRadio-debug-apk`).

Locally: install JDK 17 and the Android SDK (platform 35), then `./gradlew assembleDebug`.
The APK is at `app/build/outputs/apk/debug/app-debug.apk`; sideload it on the device.

## Roadmap

- Podcasts (Podcast Index / iTunes Search API)
- Alarm clock & scheduled playback
- Numeric keypad presets, Android Auto, Cast
