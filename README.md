<div align="center">

# MeadowFork

**Build a living world. Change one thing. Compare the two futures.**

A wildlife ecosystem sandbox for Android and iOS, written once in Kotlin.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/docs/multiplatform.html)
[![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.12.2-4285F4?logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/compose-multiplatform/)
![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![iOS](https://img.shields.io/badge/iOS-18.2%2B-000000?logo=apple&logoColor=white)
![Shared code](https://img.shields.io/badge/shared_code-98.5%25-2E7D4F)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue)](LICENSE)

<img src="screenshots/savanna.gif" width="260" alt="A low-poly savanna with zebras and gazelles gathering at a waterhole" />
&nbsp;
<img src="screenshots/inspector.jpg" width="260" alt="Following a plains zebra while it drinks, with its field-guide card showing energy and water" />
&nbsp;
<img src="screenshots/what-if.jpg" width="260" alt="The changed world after all lions were removed, with Original and Changed tabs" />

</div>

Pick a habitat, release its animals and watch a low-poly 3D world run. Herds walk to water, grazers crop the grass,
lions stalk zebra and waterholes shrink in the dry season. Every animal is an individual with its own energy, water,
age and intent, driven by one deterministic Kotlin engine that runs identically on both platforms.

At any moment, ask **What if?** MeadowFork copies the exact world, applies one change to the copy only (remove a
species, add animals, start a drought, cut the water or the vegetation) and runs both worlds side by side, so you can
see what that one change did. It is a teaching model: it shows how ecological mechanisms interact, and it does not
predict real wildlife populations.

**Contents:** [Screenshots](#screenshots) · [Features](#features) · [Run it](#run-it) ·
[Try it in two minutes](#try-it-in-two-minutes) · [How Kotlin Multiplatform is used](#how-kotlin-multiplatform-is-used)
· [The model](#the-model-in-brief) · [Tests](#tests) · [Known limits](#known-limits) · [Credits](#credits)


## Screenshots

| **Home** | **Insights** | **Forest on Android** | **Lesson on Android** |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/home.jpg" height="400" alt="Home screen over a live savanna" /> | <img src="screenshots/insights.jpg" height="400" alt="Insights comparing the original and changed worlds" /> | <img src="screenshots/android-forest.jpg" height="400" alt="Wolves, deer, rabbits and foxes in the temperate forest on Android" /> | <img src="screenshots/android-lesson.jpg" height="400" alt="The guided wolf and sheep lesson on Android" /> |

The same Compose UI and the same renderer draw every screen on both platforms. The three images at the top, Home and
Insights are from an iPhone 17e simulator; the forest and the lesson are from an Android emulator.


## Features

- **Two habitats, nine species.** African savanna (lion, African elephant, plains zebra, Thomson's gazelle) and
  temperate forest and grassland (grey wolf, red deer, European rabbit, red fox), plus domestic sheep. Any species
  can go in either habitat; animals outside their native range are marked and the inspector explains why they
  struggle.
- **A living 3D world.** Smooth terrain that shows grazing, drought and snow; acacias, conifers and broadleaf trees
  that turn in autumn; waterholes that shrink as the model's water volume drops. Nine procedural animal models walk,
  gallop, stalk, graze, drink, rest in species-specific poses and fall when they die.
- **Watch and follow.** Orbit, zoom and pan; switch between Overview, Explore and Follow cameras; tap an animal to
  follow it and read its field-guide card: life stage, energy, water, what it is doing and what is troubling it.
- **Event notes.** Hunts, births, deaths from thirst or hunger and drying waterholes, built only from what the
  engine recorded. Tap one to fly the camera there.
- **What if?** Fork the world at any moment, apply one change to the copy and switch between Original and Changed.
  Insights shows every species, grass and water in both worlds, and **Repeat with 10 seeds** checks whether a
  difference holds up or was one run's luck.
- **Insights.** Population trends, species health, grass and water, births and deaths by cause, and who ate whom.
- **Saved worlds.** Saves store the settings and your changes, not the whole world, and replay them exactly when
  opened.
- **Guided lesson.** *One meadow, two futures*: predict what happens to sheep and grass without wolves, fork at day
  28 and check your prediction against a fixed, repeatable experiment.
- **Accessible.** Screen-reader actions to inspect animals and move the camera, large-text layouts and reduced
  motion.

## Run it

You need Android Studio with Android SDK 37 for Android, and a Mac with Xcode 27.2 for iOS. Gradle downloads JDK 21
on first use. Clone the repository first:

```bash
git clone https://github.com/Avinash-Codes/MeadowFork.git && cd MeadowFork
```

### Android

In Android Studio, open the project folder, choose the `androidApp` run configuration and press **Run**.

From a terminal, Gradle needs the SDK location. Android Studio writes `local.properties` for you; otherwise set
`ANDROID_HOME`:

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
```

Build the release APK and install it. It is signed with the local debug key so it installs directly, and the 3D scene
runs much faster in release than in debug builds:

```bash
./gradlew :androidApp:assembleRelease
```

```bash
adb install -r androidApp/build/outputs/apk/release/androidApp-release.apk
```

```bash
adb shell am start -n com.avinash.meadowfork/.MainActivity
```

### iOS

In Xcode, open `iosApp/iosApp.xcodeproj`, choose the `iosApp` scheme and an iPhone simulator, and press **Run**.
Xcode builds the shared Kotlin framework through Gradle. Use the Release configuration for the smoothest 3D.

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

Any iPhone simulator running iOS 18.2 or later works; replace `iPhone 17e` with its name.

## Try it in two minutes

1. On the home screen tap **Create an ecosystem**, pick the **African savanna**, keep the suggested animals and tap
   **Create world**. Tap any species while choosing to read what the model assumes about it and where the numbers
   come from.
2. Watch. Drag to orbit, pinch to zoom, drag with two fingers to pan. Tap an animal to follow it, tap the wildlife
   counter to find any species, and tap an event note to fly the camera there.
3. Tap **What if**, choose **Remove all lions**, then **+30 days** twice. Switch between **Original** and
   **Changed**.
4. Open **Insights** to compare the two worlds, switch the chart between species, grass and water, and tap
   **Repeat with 10 seeds**.
5. Open the **⋯** menu and save the world. It appears under **Saved**, even after restarting the app.

Also try **Climate → Drought**, running the **Northern forest** preset into winter, adding five animals of a species
that does not belong, and **Guided → One meadow, two futures**.

## How Kotlin Multiplatform is used

Everything except two app entry points and three small platform adapters lives in `shared/src/commonMain`:
**11,133 of 11,299 nonblank Kotlin and Swift main-source lines, 98.5% shared** (tests, resources and build files
excluded). The ecosystem engine, the 3D renderer, every screen and every model are common code.

| Package | What it does |
| --- | --- |
| `ecology` | The ecosystem engine. Species and environments are data; one set of rules runs them all: climate, vegetation, water, behaviour, hunting, breeding, mortality, metrics, what-if forks, replay and saves. No Compose imports. |
| `simulation`, `experiment` | The original wolf–sheep–grass engine and its fork experiment, used by the guided lesson. |
| `scene` | The 3D pipeline: orbit camera, low-poly mesh building, nine procedural animal models, biome scenery and terrain. |
| `ui` | Every screen and state holder: home, builder, sandbox, sheets, insights, species cards, model explanation and the lesson. |

The platform code is 166 lines: `MainActivity` on Android, the SwiftUI wrapper on iOS, a reduced-motion check, a save
store (a file on Android, `NSUserDefaults` on iOS) and one function per platform that hands a finished triangle batch
to the native Skia canvas.

**One deterministic engine.** All simulation state is integer: positions in thousandths of a cell, energy and water in
thousandths of a day, biomass in grams, water in millilitres. Every random choice is a keyed draw on the SplitMix64
mixing function, so it depends only on what it is for, never on evaluation order. That is why Android and iOS produce
the same world, why a what-if copy with no change stays identical, and why a save is just *settings + changes + hours*.
A test asserts the same checkpoint hash on the JVM and on iOS.

**A shared 3D renderer, no engine and no model files.** Each frame, Kotlin projects triangles through the orbit camera
and hands vertex batches to Skia, the GPU-backed canvas Compose already uses on both platforms. The terrain is one
indexed heightfield with per-vertex colour; meshes transform each shared vertex once and skip back faces. Every model
is built in code, so the same Kotlin draws the same animals on both platforms.

## The model in brief

- **Time and space.** One step is one hour on a 24 × 24 grid. A model year is 40 days with four seasons; maturity,
  breeding and lifespan are compressed by the same factor so several generations fit in a lesson.
- **Climate and plants.** Seasonal temperature and rain per habitat. Plants grow while the soil is moist and, in the
  forest, warm enough. Waterholes fill with rain and lose water to evaporation and drinking.
- **Animals.** Each hour an animal flees a hunting predator, otherwise deals with whichever of thirst or hunger would
  kill it sooner, otherwise rests, follows its herd or explores.
- **Predation.** Predators hunt only prey within their size range, so calves can be prey when adults are not. A hunt
  is a stalk, a charge and a strike whose chance depends on pack help, prey condition and herd defence.
- **Births and deaths.** Breeding needs a well-fed adult female, a male nearby and the right season. Deaths are
  logged as predation, starvation, thirst, heat or cold stress, or old age.

Species differ only through their trait values; the engine has no per-species rules. The in-app *How the model works*
screen lists every assumption and source, and each species card marks which values come from the literature.

In the guided lesson (seed 42), removing the wolves at day 28 leaves 131 sheep at day 98 instead of 44. Across seeds
1001–1020, removing them gave more sheep and less ready grass in all 20 pairs.

## Tests

**132 shared tests** pass on the Android host and on the iOS simulator:

```bash
./gradlew :shared:testAndroidHostTest
```

```bash
./gradlew :shared:iosSimulatorArm64Test
```

They cover species validation, predator–prey rules, drought and thirst, population accounting (start + born − died =
alive), cross-platform determinism, what-if isolation, save round trips and version handling, the 3D placement of
animals, crowd separation, accessibility descriptions and the lesson's reference results. With an emulator
connected, `./gradlew :shared:connectedAndroidDeviceTest` runs the shared suite on a device, and
`./gradlew :androidApp:connectedDebugAndroidTest` runs the native accessibility checks.

## Known limits

- Saves replay from day 0, so a long-running world takes a moment to open, and worlds older than 5,000 days cannot be
  saved; the app explains this instead of writing a save it could not reopen.
- Small closed worlds are unstable: with predators, many seeds end in a boom and crash within 100–250 days. The
  compressed year makes populations swing faster than real ones.
- A what-if is one pair of runs; ten seeds show the spread, but they are not a statistical test.
- Drawn animals are nudged up to 0.8 cells apart and small species are drawn larger so they read at a distance; the
  simulation's positions are unchanged.
- No day and night cycle, sound, tablet layout or localisation. Frame rate has been measured on an iPhone 17 and on
  emulators, not on a mid-range Android phone.

## Credits

- All 3D content, icons and glyphs are original and built in code. No third-party models, textures, fonts or sounds.
- Species values come from the published sources shown on each species card in the app.
- The lesson follows predator–prey teaching models such as NetLogo's Wolf Sheep Predation. The keyed draws use the
  SplitMix64 mixing function (Steele, Lea and Flood, *Fast Splittable Pseudorandom Number Generators*, OOPSLA 2014).
- Built with Kotlin Multiplatform, Compose Multiplatform, Material 3 and AndroidX (Apache 2.0); rendering uses Skia
  through Compose (BSD 3-Clause).

## License

MeadowFork is released under the [Apache License 2.0](LICENSE).
