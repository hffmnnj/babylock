# BabyLock

A tiny Android screen lock for the minutes when your child has your phone. No accounts, no ads, no analytics, no network permission, and no third-party libraries.

The release APK is about 30 KB and asks for exactly one permission: `VIBRATE`, used only to acknowledge a wrong PIN.

## Why this exists

The "baby lock" apps on the Play Store ask for permissions and ship SDKs that are hard to audit. This app is the opposite: one activity, three Java classes, Android framework APIs only, and a published source tree you can build yourself.

## Features

- A 4 to 8 digit PIN chosen by the parent, stored only as a salted PBKDF2 hash in app-private storage.
- Full-screen kiosk lock using Android's own screen pinning (lock task mode). Home, recents, and the back button do not get you out of it.
- The lock screen appears above the system keyguard after the screen is turned off and on, and screenshots of it are blocked.
- Rate limiting: five wrong PINs trigger a 30-second cooldown.
- Inert touch mode (on by default): while locked, the screen ignores every tap. The parent presses Volume Up five times within three seconds to reveal the PIN pad, then enters the PIN. The pad hides again after 20 seconds of inactivity.
- Optional device-owner mode for a stronger lock, with a button to remove ownership again.
- No `INTERNET` permission. No backups of the PIN. Nothing is copied off the device.

## Download and install

Get `BabyLock-v1.0.1.apk` from the [latest release](../../releases/latest).

Verify it before installing:

```sh
sha256sum BabyLock-v1.0.1.apk
# 31aff627e71422e7ff8f1daa2dde616738569b173811bacc999561864106f7ca

apksigner verify --print-certs BabyLock-v1.0.0.apk
# Signer certificate SHA-256 digest:
# 020cf0af40403b7c3cb7415adfa40714d9a77dd411148750bb7c88073e9b57d6
```

Then open the APK on the phone. Android will ask you to allow installation from unknown sources for the app you opened it with (browser, file manager, or `adb install`).

## Set it up once

### Option A: screen pinning (no computer)

1. Open Android **Settings → Security** (or **Security & privacy → More security**).
2. Turn on **Screen pinning**.
3. Recommended: also turn on **Ask for PIN before unpinning**, so a long press on the navigation buttons cannot release the lock without your device PIN.
4. Open BabyLock and choose a 4 to 8 digit PIN.
5. Tap **Lock phone**. On first use Android may show an "App is pinned" explanation; tap **Got it**.
6. Hand the phone over.

The parent screen shows which mode is active. If it says screen pinning is off, go back to step 2.

### Option B: device owner (strongest, needs ADB)

Device ownership lets Android block home, recents, and the status bar without any confirmation dialog. It can only be granted on a device with no active device admins and no work profile, so use a spare phone or a freshly factory-reset one.

1. Install the APK and enable USB debugging.
2. With the phone connected and authorized, run:

   ```sh
   adb shell dpm set-device-owner com.hffmnnj.babylock/.DeviceAdmin
   ```

3. Open BabyLock, set your PIN, and confirm the status reads "Device owner active."
4. Tap **Lock phone**.

To undo it, unlock the app and tap **Remove device ownership** on the parent screen. A factory reset also clears it.

## Using it

- **Lock phone** switches to the kiosk screen and hands control to Android's lock task mode.
- With **Ignore taps while locked** enabled (the default), the screen shows only a static message. Press Volume Up five times within three seconds to reveal the PIN pad, then enter the PIN. The pad hides again after 20 seconds without a tap.
- With that toggle off, the PIN pad is visible immediately and taps work as before.
- The correct PIN exits kiosk mode and returns to the parent screen.
- **Change PIN** is available only after unlocking.

## What it does not do

This is a convenience lock, not a security boundary for your data. It cannot stop a power-off or reboot, the emergency dialer, or a determined adult with ADB or root access. Do not hand a phone full of sensitive signed-in accounts to a child on the assumption that any app-level lock makes that safe.

See [SECURITY.md](SECURITY.md) for the threat model and verification steps.

## Build from source

Requirements: JDK 17 or newer, Android SDK platform 35 and build tools 35.x.

```sh
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

For a signed release, copy `local.properties.example` to `local.properties`, point it at your own keystore, and run:

```sh
./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

Signing values can also be supplied as `BABYLOCK_STORE_FILE`, `BABYLOCK_STORE_PASSWORD`, `BABYLOCK_KEY_ALIAS`, and `BABYLOCK_KEY_PASSWORD` environment variables. `local.properties`, keystores, and build outputs are gitignored.

There are no AndroidX, Kotlin, or third-party runtime dependencies.

## Layout

- `MainActivity.java` — the three screens, the kiosk lifecycle, and the inert-touch reveal sequence.
- `PinStore.java` — PIN hashing and failed-attempt cooldown.
- `DeviceAdmin.java` — receiver for optional device ownership.
- `res/` — colors, sizes, strings, and drawables. Design decisions are in [DESIGN.md](DESIGN.md).

## License

MIT. See [LICENSE](LICENSE).
