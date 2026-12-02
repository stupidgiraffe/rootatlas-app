# RootAtlas App

A standalone Android app for discovering and managing Android root modules,
based on the Apache-2.0-licensed Modex source.

This **is not** the [RootAtlas module-index repository](https://github.com/stupidgiraffe/rootatlas).
It is developed and released independently.

The app is in development. Its core priorities are reliable searchable Favorites,
useful browsing categories, broad module discovery, and accurate module descriptions.

## Development

The Android Gradle project lives at the repository root.
Run `./gradlew testDebugUnitTest assembleDebug` with JDK 21 and the Android SDK.
CI produces a debug APK; no release APK is verified yet.

## Origin and attribution

The Android source was imported from the `android/` subtree of commit
`d0ab2110312075b42ecfba59a732ef2bf7a20ffb` in the existing RootAtlas index repository.
The original Modex README is preserved as [UPSTREAM_MODEX_README.md](UPSTREAM_MODEX_README.md).
Modex is Apache-2.0 licensed; see [LICENSE](LICENSE) and [NOTICE-ROOTATLAS.md](NOTICE-ROOTATLAS.md).
