# AuraTV

Android TV / Google TV IPTV player (Kotlin, Compose for TV, Media3, Room, Retrofit, Coil).

## Build
- CI: `.github/workflows/android-tv-build.yml` runs `lintDebug assembleDebug` and an R8 `assembleRelease` check.
- Local: open in Android Studio (JDK 17), or run `gradle wrapper --gradle-version 8.7` once to create the wrapper, then `./gradlew assembleDebug`.
- Release signing: add a signingConfig fed by secrets (KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD). The CI release job is unsigned.

## Remote keys
OK = fullscreen, 0-9 = jump, CH+/CH- = zap, F/Red = favorite, S/Green = stats, Blue = fullscreen toggle,
Menu/Info = focus action pills, Left/Right in list = cycle bouquets.
