# MeadowFork

*Build a living world. Change one thing. Compare the two futures.*

MeadowFork is a wildlife ecosystem sandbox for Android and iOS, built with Kotlin Multiplatform and Compose
Multiplatform. You choose a habitat, release its animals and watch a low-poly 3D world run: herds walk to water,
grazers crop the grass down, lions stalk zebra at dusk, waterholes shrink in the dry season. Every animal is an
individual with its own energy, water, age and intent, simulated by one deterministic Kotlin engine that is shared by
both platforms.

At any moment you can ask **What if?** MeadowFork copies the exact world, applies one change to the copy only
(remove a species, add animals, start a drought, cut the water or the vegetation) and runs both worlds side by side,
then explains what differed and why.

It is a teaching model. It shows how ecological mechanisms interact; it is not validated against field data and it
does not predict real wildlife populations. [MODEL.md](MODEL.md) documents every assumption.

## Try it in two minutes

1. On the home screen tap **Create ecosystem**. Pick the **African savanna**, keep the suggested lions, elephants,
   zebras and gazelles (tap any species to read what the model assumes about it and where each number comes from),
   and tap **Create world**.
2. Watch. Drag to orbit, pinch to zoom, and tap any animal to follow it: you see its life stage, energy, water, what
   it is doing right now and what is troubling it.
3. Tap **What if**, choose **Remove all lions**, then **+30 days** twice. Switch between **Original** and **Changed**.
4. Open **Insights**: population curves for both worlds, grass and water, births and deaths by cause, who ate whom,
   and a plain-language comparison.
5. Open the **⋯** menu to save the world. It reappears under **My worlds**, even after restarting the app.

Other things to try: **Climate → Drought**, **Animals → +5** of a species that does not belong (it is marked
*Not native* and the inspector tells you why it struggles), the **Northern forest** preset, and
**Guided → One meadow, two futures**, the original wolf–sheep–grass lesson with its fixed reference results.

## What is in the app

| Area | What you get |
| --- | --- |
| Home | Create ecosystem, presets, guided experiments, saved worlds and an in-app explanation of the model, over a live savanna. |
| Builder | Three steps: environment (African savanna or temperate forest and grassland), wildlife with counts, then vegetation, water, starting season, seed and name. |
| Species | Lion, African elephant, plains zebra, Thomson's gazelle, grey wolf, red deer, European rabbit, red fox, and domestic sheep as an experimental species. Nine distinct low-poly models. |
| World | Play, pause, four speeds, run ahead 10/30/60 days, add or remove animals while it runs, drought and water and fertility controls. |
| Inspector | Species, sex and life stage, energy, water, current behaviour, current problems, and the species knowledge panel. |
| What if | Two worlds from one stored state, switchable at any time, with a comparison table and explanations. |
| Insights | Population trends, grass, browse and water, births, deaths by cause, predation matrix, event feed, extinctions. |
| Saves | Versioned, stored on the device, restored by deterministic replay. |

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

The same 47 shared tests run on the Android host runner and on the iPhone Simulator:

```bash
./gradlew :shared:testAndroidHostTest
```

```bash
./gradlew :shared:iosSimulatorArm64Test
```

The 24 tests for the ecosystem engine cover:

- every species definition passing validation, and broken definitions being caught;
- predator–prey eligibility by body size and diet (lions take zebra and young elephants but not adult elephants;
  foxes take rabbits but not deer), and hunts being harder against defended or oversized prey;
- species differing in food and water needs, with elephants using far more of both than gazelles;
- drought drying the water and stunting the grass, water scarcity causing deaths from thirst, vegetation regrowing
  with rain and stopping in a temperate winter, and the same founders faring differently in different environments;
- accounting: start + born − died equals the animals alive, for every species, over several seeds in both
  environments; energy, water, biomass, water volume and positions staying within physical bounds; and animal
  IDs staying unique and ordered;
- determinism: the same seed replays the same history, and one fixed checkpoint hash is asserted on both the JVM
  and iOS, which is the cross-platform consistency check;
- what-if isolation: a copy with no change stays identical, an intervention changes only the copy, and branching
  from an earlier stored state matches a full replay;
- adding and removing species changing the real simulated state;
- save and load round trips, and rejection of broken or future-format saves.

The other 23 tests are the original lesson's: its keyed random draws, rules, reference checkpoints, fork isolation,
the 20-seed batch, and the 3D placement of every animal on its simulated tile.

Android lint runs with `./gradlew :androidApp:lintDebug` and reports no errors.

## Architecture

Everything except two app entry points and three small platform adapters lives in the `shared` module. Counting
non-blank lines of Kotlin and Swift app source, excluding tests and build files, about 98% is shared
(roughly 8,300 of 8,450 lines).

| Package in `shared/src/commonMain` | What it does |
| --- | --- |
| `ecology` | The generalized ecosystem engine. Species are data (`Traits`), environments are data, and one set of rules runs them all: climate, vegetation, water, needs-based behaviour, hunting, breeding, mortality, metrics, what-if forks, replay and the save format. No Compose imports. |
| `simulation`, `experiment` | The original wolf–sheep–grass engine and its fork experiment, kept unchanged with their reference results. |
| `scene` | The 3D pipeline: orbit camera, low-poly mesh building, nine procedural animal models, biome scenery, and a generic `SceneContent` interface that both the sandbox and the original lesson draw through. |
| `ui` | Screens and state holders: home, builder, sandbox, sheets, insights, species knowledge, model explanation, and the original lesson. |

Platform code is 154 lines in total: `MainActivity` on Android, the SwiftUI wrapper on iOS, a reduced-motion check,
a save store (a file on Android, `NSUserDefaults` on iOS) and one function per platform that hands a finished
triangle batch to the native Skia canvas.

### Why the engine is deterministic

All simulation state is integer: positions in thousandths of a cell, energy and water in thousandths of a day of
reserve, biomass in grams, water in millilitres. Every random choice is a keyed draw
(`roll(seed, hour, purpose, animal, salt)`) built on the SplitMix64 mixing function, so a choice depends only on
what it is for, never on evaluation order. The only floating-point call is `sqrt`, which is exactly rounded on every
platform. That is why a what-if copy with no change stays identical to the original, why a save can be stored as
*settings + list of changes + number of hours* and replayed, and why Android and iOS produce the same world.

Rendering never drives the simulation. The scene reads the world, interpolates each animal between its previous and
current position for smooth motion, and that is all. Frame rate, camera and screen size cannot change an outcome.

### How the 3D works

The scene is drawn by a small shared Kotlin pipeline on top of Skia, the GPU-backed renderer Compose already uses on
both platforms. Each frame, Kotlin projects the low-poly triangles through the orbit camera, lights each face with a
sun, a sky fill and distance fog, culls back faces, sorts by depth and submits one vertex batch per layer (ground,
shadows, objects). Scenery is lit once per world, and the ground is rebuilt only when vegetation changes enough to
be visible, so you can see grass being grazed down, drought yellowing the land and snow in a temperate winter.

This was chosen after checking the alternatives. SceneView's Compose Multiplatform module is a single-model viewer
(alpha on iOS, no per-frame callback there, and its iOS backend is the deprecated SceneViewSwift package), so it
cannot drive hundreds of independently animated animals. A native Filament plus RealityKit pair would need two
renderers, a Swift bridge and converted assets. The shared pipeline keeps one code path, identical visuals on both
platforms and no asset pipeline.

Measured: an Android release build on a headless emulator held 60 frames per second in the savanna world with 0.56%
janky frames. The world is capped at 400 animals. Debug builds are noticeably slower; use Release to judge
smoothness.

## The ecosystem model in brief

- **Time.** One step is one hour. A model year is 40 days with four 10-day seasons; pregnancy, growing up and
  lifespan are compressed by the same factor so that several generations fit in a lesson. Daily food and water
  needs are not compressed.
- **Space.** A 24 × 24 grid of grassland, woodland, bare ground and water. Each cell carries grass and browse.
- **Climate.** Seasonal temperature and rain per environment. Rain wets the soil; plants grow logistically only
  while the soil is moist and, in the temperate world, warm enough. Waterholes fill from rain and streams and lose
  water to evaporation and drinking. A drought cuts rain and inflow.
- **Animals.** Each hour an animal flees a hunting predator, otherwise handles whichever of thirst or hunger would
  kill it sooner, otherwise rests, follows its mother or herd, or explores. Activity, heat and cold change how fast
  energy and water drain.
- **Predation.** A predator can hunt only prey whose current body mass is within its range, so calves can be prey
  when adults are not. A hunt is a stalk, a charge and a strike whose chance depends on the predator, pack help,
  prey age and condition, and herd defence. Kills leave carcasses that are shared and scavenged.
- **Births and deaths.** Breeding needs an adult, well-fed female, a male nearby, the right season and room.
  Deaths are logged as predation, starvation, thirst, heat or cold stress, or old age.

Species differ only through their trait values. There are no per-species rules in the engine. Full details,
parameter tables, sources and the list of what is left out are in [MODEL.md](MODEL.md).

## The original lesson

**Guided → One meadow, two futures** is the first version of MeadowFork, kept intact: a 20 × 20 meadow of grass,
sheep and wolves with one step per day. You predict, fork at day 28, remove the wolves in the copy and compare at
day 98. Its rules are listed in the lesson's **Rules** dialog.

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

## Known limits

- Small closed worlds are unstable. With predators present, many seeds end in a predator boom and crash within
  100 to 250 days. That is the expected behaviour of a closed predator–prey system this size, and it is a useful
  thing to discuss, but it means long runs often lose species.
- Two environments and nine species. Adding more means adding data, a model and tests, not new rules.
- A what-if compares one pair of runs from one seed. The original lesson has a 20-seed repeat; the sandbox does not
  yet.
- No sound, no tablet-specific layout, no localisation.
- Saves replay from day 0, so loading a world that is several hundred days old takes a moment.

## Credits

- All 3D content is original and built in code from simple low-poly shapes in `scene/AnimalModels.kt`,
  `scene/Scenery.kt` and `scene/WorldScenery.kt`. No third-party models, textures, fonts, icons or sounds are used;
  the interface glyphs are drawn in `ui/Glyphs.kt`.
- Species values come from the sources listed in [MODEL.md](MODEL.md) and shown in the app on each species card.
- The wolf–sheep–grass lesson follows the tradition of predator–prey teaching models such as NetLogo's
  Wolf Sheep Predation. The keyed draws use the SplitMix64 mixing function (Steele, Lea and Flood, *Fast Splittable
  Pseudorandom Number Generators*, OOPSLA 2014).
- Built with Kotlin Multiplatform, Compose Multiplatform, Material 3 and AndroidX libraries, all under the Apache
  License 2.0. Rendering uses Skia through Compose (BSD 3-Clause).

## License

MeadowFork is released under the [Apache License 2.0](LICENSE).
