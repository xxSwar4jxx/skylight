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

This is a first Android port. The island sits at the top of a phone or tablet, over other apps, and uses the same themes as the desktop app.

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
| Tap the island | Open it. Tap outside, or swipe down, to close |
| Swipe sideways while it is open | Switch card |
| Press and hold | Quick settings |
| Tap the gear beside the open island | The same quick settings |
| Turn the screen off | The island rests, and does not draw |

The island stays clear of the camera cutout. In landscape it still sits at the top, and a card is never wider than the screen. A tablet uses a wider card.

## Permissions

The island asks only when it needs to:

| Permission | When | If you say no |
|---|---|---|
| Display over other apps | Before the island can start | The island cannot show |
| A quiet notice that Skylight is on | When the island starts, on Android 13 and later | The island still runs; Android may hide the notice |
| Notification access | When you use music or notifications | Those two cards stay empty. Focus, to-do, battery and themes still work |
| Nearby devices / Bluetooth | When you turn Bluetooth alerts on | Battery alerts still work |
| Calendar | When you open the calendar card | The month still shows, without event dots |
| Install updates | When you tap **Update** | The island keeps working. You can still install a newer APK by hand |

Nothing is asked at install beyond what Android itself requires to put the APK on the phone. Checking for an update uses the network, and only after you ask.

## What works

- The island over other apps, under the camera
- Tap, swipe and press-and-hold
- Portrait, landscape, phone and tablet
- The sixteen desktop themes, including Ribbon, Angel, Christmas and the three picture kits
- Music controls for the player Android names as now playing
- Notifications, once access is allowed
- Battery and charger alerts
- Bluetooth connect and disconnect, once allowed
- Focus timer and to-do
- Calendar month, with event dots and the next event once calendar access is allowed
- Clipboard history of what you copy while the island can see it
- App launcher with pinning
- Shelf for files and links shared to Skylight
- A pixel pet on the bar
- Settings for themes, colours, extras, album-cover tint, island or notch, language and pet
- Rest while the screen is off
- A check for a newer signed APK, only when you ask

The drawing is the island itself, not Android's usual buttons: the same pill height, card width, corner radius, Inter type and card spacing as on a computer.

## What does not yet

These stay on the desktop for now:

- AI tools, usage and replies, and pairing with a PC
- Calls and voice chat
- Volume for each app
- Synced lyrics
- The `sky` command, builds and tests
- Desktop plugins
- Live glass blur of the apps behind the island. Glass themes use the same tint, without a live blur
- Drag and drop from other windows onto the island. On Android, share a file or link to Skylight instead
- Reading the clipboard while another app is in front, which Android limits

macOS already leaves notifications out. Android can show them, but only after notification access.

## Updates

Open **Check for updates** in the app, or from quick settings. Skylight then reads the latest GitHub Release of `xxSwar4jxx/skylight`, unless you set another `owner/name` in the app's `update_repo` setting. It compares that version with the one installed.

If a newer signed `.apk` is there, tap **Update**. The file is saved in the app cache, and Android's installer asks before it replaces Skylight. The island never downloads or installs an update on its own.

A release APK has to be signed with the same key as the installed app. Keep that keystore and its `keystore.properties` outside the repository.

## Where things are

| What | Where |
|---|---|
| The app | The APK you installed |
| To-do | The app's own folder, `todo.txt` |
| Theme | The app's own settings |

## Build it yourself

You need [Rust](https://rustup.rs), the Android SDK with platform 34, build-tools 34, and an NDK, plus JDK 17 and Gradle 8.

```sh
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android i686-linux-android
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

`cargo test --workspace --locked` still builds and tests the desktop crates, and the shared Android logic in `crates/skylight-core`.
