# FitAI release preparation

## APK metadata

- Package: `com.fitai.app`
- Version: `1.0` (`versionCode` 1)
- Minimum Android: 7.0 (API 24)
- Target Android: API 36

Generated APK files are ignored by Git. Build and verify a fresh signed APK
from the exact source revision being released instead of using an older local
artifact.

## Signing-key backup

The signing material is stored under `release/private/` and ignored by Git:

- `fitai-release.jks`
- `keystore-password.txt`
- Key alias: `fitai-release`

Back up both files to at least two secure offline locations. Every FitAI update
must be signed with this same key. Do not upload or share the password file.

## Firebase requirement before distribution

Register this release certificate in the Firebase Android app for
`com.fitai.app`:

- SHA-1: `66:CA:D8:3C:E2:81:0D:D5:9E:0E:CC:3E:A7:6B:DE:BF:67:BA:EF:68`
- SHA-256: `E5:B0:2B:B8:08:B0:19:97:E4:19:B7:C3:EE:D5:2E:91:7F:9F:63:36:60:E1:CE:43:E2:A0:04:7D:48:BE:AD:FA`

Without this registration, email/password authentication and demo mode work,
but Google sign-in from the signed APK does not.

## Listing asset

Use `assets/fitai-apkpure-icon-512.png` as the APKPure listing icon. It is the
required 512 x 512 PNG. The higher-resolution source remains alongside it.
