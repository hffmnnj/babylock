# Security notes

## Permission and dependency surface

The manifest declares one permission, `android.permission.VIBRATE`. There is no `INTERNET` permission, no `READ_EXTERNAL_STORAGE`, no contacts, and no location. The app has no third-party dependencies and no AndroidX; it compiles against the Android framework only.

Verify the shipped APK yourself:

```sh
aapt dump permissions BabyLock-v1.0.0.apk
apksigner verify --print-certs BabyLock-v1.0.0.apk
unzip -l BabyLock-v1.0.0.apk
```

## PIN storage

The PIN is never stored as text. `PinStore` generates a random 16-byte salt and stores a 256-bit PBKDF2-HMAC-SHA1 hash (120,000 iterations) plus the salt and the PIN length in `SharedPreferences` with `MODE_PRIVATE`. Comparison uses `MessageDigest.isEqual`. App backups are disabled with `android:allowBackup="false"`.

Five consecutive wrong PINs start a 30-second cooldown; the counter resets after the cooldown or on a successful unlock.

Because a 4-digit PIN has only 10,000 possibilities, the hash is not the main defense. The rate limiter and Android's screen pinning are.

## Kiosk behavior

- `startLockTask()` pins the app's task. Home and recents are unavailable in lock task mode.
- `onBackPressed()` is ignored while locked.
- `FLAG_SECURE` prevents screenshots and recent-app thumbnails of the lock screen.
- On Android 8.0 and newer, `setShowWhenLocked(true)` and `setTurnScreenOn(true)` keep the lock screen above the keyguard after the display cycles, and the keyguard is dismissed when possible.
- Device-owner mode removes the first-use confirmation dialog and lets Android disable the status bar. It is granted only by an explicit ADB command and can be revoked from the parent screen.
- With inert touch mode enabled, `dispatchTouchEvent` consumes every touch while locked and the PIN pad is hidden. Volume Up is counted five times within three seconds to reveal the pad; volume events are consumed so they do not change media volume or give the child feedback. The pad hides again after 20 seconds without input. The PIN is still required to unlock, so guessing the reveal sequence alone is not enough.

## Out of scope

- Physical power-off, reboot, SIM removal, and the emergency dialer are system behaviors the app cannot block.
- ADB, root, or another device admin can bypass any app-level lock.
- The app does not encrypt device data and is not a replacement for a screen lock you trust.

## Reporting a problem

Open an issue in this repository with reproduction steps and the Android version. Because this is a personal-use tool, there is no formal disclosure program.
