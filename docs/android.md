# Skylight on Android

[← Back to the README](../README.md) · [Windows](windows.md) · [macOS](macos.md) · [Linux](linux.md) · [User guide](guide.md)

- [What it needs](#what-it-needs)
- [Install](#install)
- [Use](#use)
- [Permissions](#permissions)
- [What works](#what-works)
- [What does not yet](#what-does-not-yet)
- [Where things are](#where-things-are)
- [Updates](#updates)
- [Build it yourself](#build-it-yourself)

The Android app runs the same Rust island as the desktop: the real views, settings, spring compositor, 3D device models and software renderer. A thin Android shell only hosts the overlay, forwards touches and keys, and feeds media, notices, apps, calendar, battery, Bluetooth, clipboard and shares into that engine.

## What it needs

Android 8 or later, on a phone or a tablet. A signed release APK can update an earlier signed install in place. A debug APK is only for trying a build. The programs are not signed for the Play Store.

## Install

1. Build the signed release APK, or take `skylight-android-release.apk` from a build of this branch.
2. Copy it to the phone and open it. Android may ask you to allow installs from that source.
3. Open Skylight, allow it to sit over other apps, and start the island.

Later signed releases use the same key, so they replace the installed app and keep its tasks and theme. A debug APK cannot update a signed install.

To remove it, stop the island and uninstall Skylight like any other app. Tasks and the chosen theme stay in the app's own folder until then.

## Use

| Do this | To |
|---|---|
| Tap the island | Open it, as on the desktop |
| Swipe sideways while it is open | Switch card |
| Press and hold | Open settings |
| Open Settings from the app | The same desktop settings window |
| Type in search, to-do, command or AI | The soft keyboard, once a field is focused |

The desktop canvas is scaled to the phone or tablet so the island and settings keep their proportions.

## Permissions

The island asks only when it needs to:

| Permission | When | If you say no |
|---|---|---|
| Display over other apps | Before the island can start | The island cannot show |
| A quiet notice that Skylight is on | When the island starts, on Android 13 and later | The island still runs; Android may hide the notice |
| Notification access | When music or notifications are first used | Those cards stay empty. Focus, to-do, battery and themes still work |
| Nearby devices / Bluetooth | When a Bluetooth device is read | Battery alerts still work |
| Calendar | When calendar access is already allowed, event days are marked | The month still shows, without event dots |
| Install updates | When you tap **Update** | The island keeps working. You can still install a newer APK by hand |

Nothing is asked at install beyond what Android itself requires to put the APK on the phone. Checking for an update uses the network, and only after you ask.

## What works

- The real desktop island, cards and settings, drawn by the Rust engine
- The same spring animations, themes and 3D device models as on a computer
- Tap, swipe, press-and-hold, scroll and typing
- Portrait, landscape, phone and tablet
- Music controls for the player Android names as now playing
- Notifications, once access is allowed
- Battery and charger alerts
- Bluetooth connect and disconnect, once allowed
- Focus timer, to-do, pet, reminders, extras and Theme Studio
- Calendar month, with event dots once calendar access is allowed
- Clipboard history of what you copy
- App launcher with real app icons
- Shelf for files and links shared to Skylight
- Settings saved with the same `config.rs` files as the desktop
- A check for a newer signed APK, only when you ask

## What does not yet

These stay limited by Android:

- Live glass blur of the apps behind the island. Glass themes use the same tint, without a live blur
- Per-app volume and mixed-output level meters
- Drag and drop from other windows onto the island. Share a file or link to Skylight instead
- Global desktop shortcuts
- Calls and voice chat, which need desktop audio APIs

## Where things are

| What | Where |
|---|---|
| The app | The APK you installed |
| Settings, to-do, themes | The app's own folder, through Skylight's `config.rs` |

## Updates

Open **Check for updates** in the app. Skylight then reads the latest GitHub Release of `xxSwar4jxx/skylight`, unless you set another `owner/name` in the app's `update_repo` setting. It compares that version with the one installed.

If a newer signed `.apk` is there, tap **Update**. The file is saved in the app cache, and Android's installer asks before it replaces Skylight. The island never downloads or installs an update on its own.

A release APK has to be signed with the same key as the installed app. Keep that keystore and its `keystore.properties` outside the repository.

## Build it yourself

You need [Rust](https://rustup.rs), the Android SDK with platform 34, build-tools 34, and an NDK, plus JDK 17 and Gradle 8.

```sh
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
export ANDROID_HOME="$HOME/android-sdk"
./scripts/android-natives.sh
cd android
./gradlew assembleRelease
```

The debug APK is `android/app/build/outputs/apk/debug/app-debug.apk`.

For a signed release, point the build at the keystore properties, or set the four signing variables:

```sh
export SKYLIGHT_KEYSTORE_PROPS="$HOME/skylight-signing/keystore.properties"
# or:
# export SKYLIGHT_KEYSTORE_PATH=...
# export SKYLIGHT_KEYSTORE_PASSWORD=...
# export SKYLIGHT_KEY_ALIAS=skylight
# export SKYLIGHT_KEY_PASSWORD=...
cd android
./gradlew assembleRelease
```

`android/keystore.properties` is read if it is there, and is ignored by git. The signed APK is `android/app/build/outputs/apk/release/app-release.apk`. Check it with `apksigner verify --print-certs`.

`cargo test --workspace --locked` still builds and tests the desktop crates. The Android library is the same `skylight` crate, built as `libskylight_android.so`.
