# MeadowFork

*One meadow, two futures.*

**If we remove the wolves, will there be more sheep ten weeks later, and what happens to the grass?**

MeadowFork is a classroom ecosystem simulator for Android and iOS, built with Kotlin Multiplatform and Compose
Multiplatform. It opens on a living low-poly 3D meadow where sheep graze and wolves hunt. A student predicts what will
happen, copies the meadow at day 28, removes the wolves in the copy only, and watches both futures unfold on one
shared timeline. Every animal, tile and number on screen comes from one deterministic Kotlin engine, so both phones
show the same result for the same experiment.

## Try it in 60 seconds

1. The app opens on the 3D meadow and plays days 20 to 28. Drag to orbit, pinch to zoom and tap any animal to see its
   species, energy and what it did that day. Pick what you think will happen to the **Sheep** and the **Ready grass**.
2. Tap **Remove wolves in a copy**, then **Run 10 weeks**. Switch between **With wolves** and **Wolves removed** at any
   time: the day and the camera stay the same, and the cards at the top show both meadows side by side.
3. Watch the wolf-free meadow fill with sheep and turn brown, then tap **Results**. The summary shows 44 versus 131
   sheep alive, 59.5% versus 23% ready grass and 39 versus 250 sheep that starved.
4. Tap **Sheep that starved: show accounting** to see how each branch adds up, then
   **Ready grass: show day 49, first below 25%** to jump the meadow to the day the wolf-free copy ran short of grass.
5. Tap **Repeat across 20 seeds** to check whether the pattern holds in 20 other meadows.

Then ask: how can the wolf-free meadow end with more sheep alive and also record more sheep that starved?

## Android quick start

Requirements: Android Studio with Android SDK 37, and an emulator or an Android phone. Gradle downloads JDK 21 on
first use. Verified on an emulator with the `android-37.1` Google APIs Play Store (16 KB pages) arm64 image at
720 × 1280.

From Android Studio, open the project folder, pick the `androidApp` run configuration and press Run.

From a terminal, Gradle needs to know where the SDK is. Android Studio writes `local.properties` for you; otherwise
set `ANDROID_HOME`, for example:

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
```

Build the optimised release APK (signed with the local debug key, so it installs directly) and install it on one
device. Use `adb devices` to find the serial if more than one device is connected:

```bash
./gradlew :androidApp:assembleRelease
```

```bash
adb install -r androidApp/build/outputs/apk/release/androidApp-release.apk
```

```bash
adb shell am start -n com.avinash.meadowfork/.MainActivity
```

`./gradlew :androidApp:installDebug` also works, but it installs on every connected device, and the 3D scene runs
noticeably slower in debuggable builds.

## iOS quick start

Requirements: a Mac with Xcode 27.2 and an iOS Simulator runtime of iOS 18.2 or later. Verified on an iPhone 17e
simulator running iOS 26.5.

From Xcode, open `iosApp/iosApp.xcodeproj`, choose the `iosApp` scheme and an iPhone simulator, and press Run. Xcode
builds the shared Kotlin framework through Gradle. Choose the Release configuration for the smoothest 3D.

From a terminal:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Release -destination 'platform=iOS Simulator,name=iPhone 17e' -derivedDataPath build/ios build
```

```bash
xcrun simctl boot "iPhone 17e"
```

```bash
xcrun simctl install "iPhone 17e" build/ios/Build/Products/Release-iphonesimulator/MeadowFork.app
```

```bash
xcrun simctl launch "iPhone 17e" com.avinash.meadowfork.MeadowFork
```

## Tests

The same 23 shared tests run on the Android host runner and on the iPhone Simulator:

```bash
./gradlew :shared:testAndroidHostTest
```

```bash
./gradlew :shared:iosSimulatorArm64Test
```

They cover:

- the published keyed random draws, and that drawing other events first changes nothing;
- the movement, grazing, regrowth, predation, starvation and birth rules on small hand-built meadows, including the
  per-animal activity the 3D scene animates;
- the reference checkpoints below, the day-49 grass crossing, and that each day's recorded activity matches its
  counters in both branches;
- that a copy with no intervention stays identical to its baseline every day, and that forking again from a stored
  snapshot leaves the baseline unchanged;
- the 20-seed batch, and that its summary does not depend on evaluation order;
- that the 3D scene places every animal exactly on its simulated tile on whole days, ends each transition on the next
  day's tiles, fades out the animals that died, and that the camera keeps the meadow centred within its limits.

Android lint runs with `./gradlew :androidApp:lintDebug`.

## Expected results

Seed 42, fork at the end of day 28, compare through day 98. Baseline / wolves removed:

| Day | Sheep | Wolves | Ready grass tiles |
| --- | --- | --- | --- |
| 28, just after the fork | 61 / 61 | 33 / 0 | 188 / 188 |
| 42 | 60 / 112 | 35 / 0 | 187 / 133 |
| 49, first day below 25% ready grass without wolves | 48 / 125 | 39 / 0 | 189 / 91 |
| 56 | 53 / 141 | 38 / 0 | 199 / 94 |
| 98 | 44 / 131 | 25 / 0 | 238 / 92 |

Over days 29–98 the sheep add up as start + born − eaten − starved = alive:
61 + 169 − 147 − 39 = 44 with wolves, and 61 + 320 − 0 − 250 = 131 without.

Across seeds 1001–1020, removing the wolves gave more sheep and fewer ready grass tiles in all 20 pairs, with a
median difference of +81.5 sheep and −122.5 ready grass tiles.

## Architecture

Everything except two app entry points and three tiny platform adapters lives in the `shared` module. Counting
non-blank lines of Kotlin and Swift app source, excluding tests and build files, about 96% is shared.

| Package in `shared/src/commonMain` | What it does |
| --- | --- |
| `simulation` | The deterministic meadow engine: rules, species, keyed SplitMix64 draws, one-day `advance`, and per-animal activity (who grazed, who was eaten by which wolf, who starved, who was born). |
| `experiment` | Forking a stored snapshot into two branches, branch totals, the grass evidence day and the 20-seed batch. |
| `scene` | The 3D meadow: orbit camera, low-poly mesh building, the procedural sheep and wolf models, the diorama scenery, the motion that turns two simulated days into smooth animation, and the renderer. |
| `ui` | The lesson: state holder, prediction and experiment panel, branch cards, animal inspector, timeline, results sheet, charts and rules. |

Platform code: `MainActivity` on Android, the SwiftUI wrapper that hosts the Compose view on iOS, a reduced-motion
check per platform, and one function per platform that hands a finished triangle batch to the native Skia canvas.

### How the 3D works

The scene is drawn by a small shared Kotlin pipeline on top of Skia, the GPU-backed renderer Compose already uses on
both platforms. Each frame, Kotlin projects the low-poly triangles through the orbit camera, lights each face with a
warm sun, a sky fill and distance fog, culls back faces, sorts by depth and submits one vertex batch per layer
(ground, shadows, objects). Skia rasterises the triangles on the GPU. Scenery is lit once at start-up and the meadow
tiles are rebuilt only when the grass changes. Measured CPU cost per frame for about 12,000 triangles was 1.5–2.7 ms
in an iOS Release build on the simulator and 3–8 ms in an Android release build on an emulator.

This was chosen after checking the alternatives. SceneView's Compose Multiplatform module is a single-model viewer
(alpha on iOS, no per-frame callback there, and its iOS backend is the deprecated SceneViewSwift package), so it cannot
drive 100+ independently animated animals. A native Filament plus RealityKit pair would need two renderers, a Swift
bridge and converted USDZ assets. The shared pipeline keeps one code path, identical visuals on both platforms and
no asset pipeline.

The simulation stays authoritative. The scene only reads stored snapshots: at whole days every animal stands on its
simulated tile, and between days it walks, grazes, hunts, falls or grows according to that day's recorded activity.
Frame rate and camera never touch the simulation, so replays and both branches stay exactly reproducible.

## The model

MeadowFork uses a fictional 20 × 20 meadow with grass, sheep and wolves. One step is one day. The app's **Rules**
dialog lists every rule, and they are summarised here:

- Animals stay or move one tile each day and use 1 energy. A move off the edge becomes a stay.
- On a shared tile each wolf catches at most one sheep (+20 energy). Caught sheep are removed before grazing.
- Each ready grass tile feeds one sheep per day (+7 energy) and then regrows for 16 days.
- Energy is capped at 40, and an animal at 0 energy starves.
- Sheep with 12+ energy have a 9% daily chance of a lamb; wolves with 18+ energy have a 4% chance. Parent and young
  split the parent's energy.
- Competition on a tile is settled in a fixed order by animal ID.

Each random choice is keyed by seed, day, purpose and animal ID, so the same animal makes the same choice in both
copies. That is what lets a copy with no change stay identical, and it keeps the comparison fair. The keyed draw
uses the SplitMix64 mixing function (Steele, Lea and Flood, *Fast Splittable Pseudorandom Number Generators*,
OOPSLA 2014).

This is a small teaching model. It leaves out seasons, ageing, disease and many real behaviours, so its results
describe this model and not a real meadow.

## Credits

- All 3D content is original: the sheep, wolves, trees, rocks, bushes, pond, fence and clouds are built in code from
  simple low-poly shapes in `scene/AnimalModels.kt` and `scene/Scenery.kt`. No third-party models, textures or
  sounds are used.
- The wolf–sheep–grass idea follows the long tradition of predator–prey teaching models such as NetLogo's
  Wolf Sheep Predation.
- Built with Kotlin Multiplatform, Compose Multiplatform, Material 3 and AndroidX libraries, all under the Apache
  License 2.0. Rendering uses Skia through Compose (BSD 3-Clause).

## License

MeadowFork is released under the [Apache License 2.0](LICENSE).
