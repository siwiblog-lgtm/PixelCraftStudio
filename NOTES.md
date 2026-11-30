# PixelCraft Studio — project notes

Native Android app (Kotlin 2.1.20, Jetpack Compose, AGP 8.9.1, compileSdk/targetSdk 35, minSdk 29).
Single module `:app`, single Activity (`MainActivity`) with a saved route enum.

## Modules (packages under com.pixelcraft.studio)
- `photo/`   Photo editor: PhotoEditState + EditHistory + PhotoRenderer (adjust, rotate, flip, crop, export).
- `design/`  Design studio: DesignDocument, command-based undo (DesignEditor), layers, drawing, project store, renderer.
- `core/`    ads, config, datastore, debug (crash reporter), theme, shared UI.
- `ui/`, `data/`, `domain/`, `model/`  Pixel-art editor (older module, from AI Studio).

## Rules (from the owner)
- App is 100% free for users; income only from AdMob. No paid APIs, servers or subscriptions.
- Never upload user images/videos without explicit consent.
- Manual editing tools work offline; internet only for ads and model downloads.
- Do not delete working features; ask before big changes; never claim a feature is done before it is tested.
- Never reduce export quality silently.
- Project file format changes need a migration plan (DesignProjectFile.version).

## Build and test
- CI: `.github/workflows/android-build.yml` builds the debug APK, uploads it, runs unit tests, then checks the release build.
- `gradlew` is a custom 2-line script that runs the `gradle` on PATH; CI pins Gradle 9.9.2.
- Unit tests: `app/src/test` (design logic, ad policy, photo logic).

## Known issues / decisions pending
- Opacity slider effect reported as weak (under investigation).
- `-Xskip-metadata-version-check` hides a Kotlin/AdMob metadata mismatch; real fix = upgrade Kotlin/KSP/Compose plugins.
- Release build rules are new and untested on a device.
- AdMob ids are Google test ids; UMP consent not implemented yet.
- Roadmap: see the master plan document (colour system, 16 languages, AI tools, video studio).
