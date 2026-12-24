# NanoMarshal

Offline top-down science-fiction action RPG / cover shooter for Android. The existing prototype contains procedural voxel terrain, destructible terrain, squad/AI state and behavior trees, environmental hazards, fog of war, equipment and missions, local inventory/mission progress, and a Compose Canvas renderer with voxel/VBO bridge code.

This recovery milestone establishes a reproducible Android build without changing game mechanics, visuals or the database schema.

## Build

- JDK 21
- Android SDK compile SDK 36.1
- Gradle Wrapper 9.3.1
- Android 7.0 or later (minSdk 24); device performance must be tested separately.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Use `gradlew.bat` on Windows. No Firebase project or external API key is needed. Room and KSP generate the local persistence layer; Roborazzi retains the screenshot test. The APK is generated under `app/build/outputs/apk/debug/`.

GitHub Actions builds a debug APK, runs the JVM suite and uploads APK plus diagnostic artifacts. The source tree initially contains 28 test methods, covering examples, voxel tiles/damage, AI, environmental hazards, fog of war, procedural terrain and the greeting screenshot test.

An existing AI Studio `debug.keystore` at the repository root is respected; otherwise the default Android debug signing configuration is used. Different debug signatures may prevent an in-place update. Back up existing progress before uninstalling. The release signing configuration is unchanged.

## Device smoke test

1. Install and launch the debug APK. Confirm the main menu, mission selection, workbench and lore screens.
2. Enter the first mission; check movement, aim, HUD, pause/resume, terrain destruction, fog of war and cover.
3. Check inventory/progress after returning to the menu and relaunching.
4. Record the device, Android version, renderer behavior, visual glitches, frame timings and sustained performance during ordinary gameplay.
5. The current mission loop is a coroutine-driven Compose loop with a 16 ms delay. Do not assume a measured 60 FPS from that delay alone. Measure before changing the engine.

Baseline first; performance changes are a separate milestone.
