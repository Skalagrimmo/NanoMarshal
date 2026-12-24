# NanoMarshal

Offline top-down science-fiction action RPG / cover shooter for Android. The existing prototype contains procedural voxel terrain, destructible terrain, squad/AI state and behavior trees, environmental hazards, fog of war, equipment and missions, local inventory/mission progress, and a Compose Canvas renderer with voxel/VBO bridge code.

The first recovery milestone established a reproducible Android build. The mobile performance and HUD pass keeps the existing world art, missions and database schema.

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
5. Record the on-screen UPS and CPU mean/peak timings during present gameplay, including a fight, preferably with the grid off/on. UPS tracks simulation updates, not measured GPU FPS. The display frame clock now drives the update loop without an additional 16 ms sleep.
6. Test both screen orientations, holding both sticks, stationary aim-and-fire, release/cancel, and Android Back to pause. The HUD places secondary tactical toggles and diagnostics in TACTICS; ammo tap swaps weapons.

## Mobile performance pass

- Skip SVDAG rebuilds while tile identity and all four structural key fields are unchanged, including after direct terrain edits; remove redundant LOD pass.
- The optional tactical grid starts disabled. Its display-only Voronoi solver runs at most every 100 ms of simulation time when enabled and uses at most six distinct explosion tile sites in addition to units. Fog and all game physics remain active.
- Keep the existing firing cooldown while an aim stick is held; refresh touch callbacks, normalize to actual available stick bounds, release on cancellation.
- Narrow and landscape HUD regression tests plus structural DAG cache regression tests. No measured physical-device performance claim until user testing.

## Retry and memory stabilization

- Clear projectile queues, transient lights, fog/exploration and pings, behavior tree timers, hazards, tactical overlay, cooldowns, and audio state on retry. The 2D ProjectileManager already handles gameplay; remove creation of unused WeaponSystem 3D projectiles from that route.
- Stop the mission loop and release the render tree on defeat/retry. Pause/background cancels the adaptive audio worker, and leaving the mission releases engine resources. Preserve existing audio samples/generation; bound concurrent playback and always release tracks.
- Retain existing visual effects, but cap cosmetic particles at 384 and transient lights at 64 when bursts exceed those limits. World text uses independent layout constraints to avoid out-of-screen coordinates breaking text measurement.
- TACTICS and defeat screens show Java heap used/max, native heap allocated, particle/light/bullet counts. `NanoMarshalPerf` logs periodic telemetry and before/after retry; these heap estimates are not total process RSS/PSS.

Device check: die and use Retry at least three times, including during intensive combat. If it still exits, capture `adb logcat -d -s AndroidRuntime NanoMarshalPerf` or a crash buffer (`adb logcat -b crash -d`). No physical-device crash cause or memory reduction is claimed without logs and device retest.
