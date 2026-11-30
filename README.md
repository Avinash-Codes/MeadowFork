# MeadowFork

*Build a living world. Change one thing. Compare the two futures.*

MeadowFork is a wildlife ecosystem sandbox for Android and iOS, built with Kotlin Multiplatform and Compose
Multiplatform. You choose a habitat, release its animals and watch a low-poly 3D world run: herds walk to water,
grazers crop the grass down, lions stalk zebra at dusk, waterholes shrink in the dry season. Every animal is an
individual with its own energy, water, age and intent, simulated by one deterministic Kotlin engine that is shared by
both platforms.

At any moment you can ask **What if?** MeadowFork copies the exact world, applies one change to the copy only
(remove a species, add animals, start a drought, cut the water or the vegetation) and runs both worlds side by side.
It shows what differed and what the model recorded in each world, and it can repeat the same comparison across ten
seeds so you can see whether a difference holds up or was one run's luck.

It is a teaching model. It shows how ecological mechanisms interact; it is not validated against field data and it
does not predict real wildlife populations. The in-app *How the model works* screen and each species card state
its assumptions and sources.

**Verification, 30 November 2026:** a QA audit found two serious defects and a set of smaller issues. Both serious
defects and most of the smaller issues are now fixed: a charge that ends in a strike now costs sprint effort under
engine rule 2, older saves keep replaying with rule 1, and worlds past the 5,000-day replay limit are refused with an
explanation instead of being saved and lost. 132 shared tests pass on the Android host and the iOS simulator.
Follow-up checks cover all nine species through controlled native Android animation fixtures, native accessibility
actions, large text and scoped performance measurements on an iPhone 17. Minimum frame rate across supported
devices and a complete manual screen-reader review remain unverified.

## Try it in two minutes

1. On the home screen tap **Create an ecosystem**. Pick the **African savanna**, keep the suggested lions, elephants,
   zebras and gazelles (tap any species to read what the model assumes about it and where each number comes from),
   and tap **Create world**.
2. Watch. Drag to orbit, pinch to zoom, drag with two fingers to pan, and tap any animal to follow it: a field-guide
   card shows its species, life stage, energy, water, what it is doing right now and what is troubling it. Tap the
   wildlife counter to see every species with its trend and a **Find** button, and tap an event note (a hunt, a
   birth, a waterhole drying up) to fly the camera there.
3. Tap **What if**, choose **Remove all lions**, then **+30 days** twice. Switch between **Original** and **Changed**.
4. Open **Insights**: original against changed for every species with the difference, a chart you can switch
   between species, grass and water, the counts each world recorded, and **Repeat with 10 seeds**. Below that are
   population curves, species health, grass and water, and who ate whom.
5. Open the **⋯** menu to save the world. It reappears under **Saved**, even after restarting the app.

Other things to try: **Climate → Drought**, **Animals → +5** of a species that does not belong (it is marked
*Not native* and the inspector tells you why it struggles), the **Northern forest** preset, and
**Guided → One meadow, two futures**, the original wolf–sheep–grass lesson with its fixed reference results.

## What is in the app

| Area | What you get |
| --- | --- |
| Home | Create ecosystem, presets, guided experiments, saved worlds and an in-app explanation of the model, over a live savanna. |
| Builder | Three steps: environment (African savanna or temperate forest and grassland), wildlife with counts, then vegetation, water, starting season, seed and name. |
| Species | Lion, African elephant, plains zebra, Thomson's gazelle, grey wolf, red deer, European rabbit, red fox, and domestic sheep as an experimental species. Nine distinct low-poly models. |
| World | A full-screen 3D diorama with a compact top bar, a collapsible wildlife counter, play, pause, four speeds, run ahead 10/30/60 days, add or remove animals while it runs, drought and water and fertility controls. |
| Camera | Overview, Explore (flies to the busiest area) and Follow (tracks the selected animal from a low angle); drag to orbit, pinch to zoom, two fingers to pan, all bounded to the map. |
| Events | Optional notes built only from what the engine recorded: hunts with the actual hunter, births, deaths from thirst or hunger, herds drinking together, waterholes drying, scarce grass, extinctions. Tap one to fly there. |
| Inspector | Field-guide card: species, scientific name, sex and life stage, energy, water, current behaviour, current problems, and the full species knowledge panel. |
| What if | Two worlds from one stored state, switchable at any time, with difference bars, a switchable comparison chart, recorded counts kept apart from interpretation, and a 10-seed paired repeat. |
| Insights | Population trends, species health (trend, average energy and water, status), grass, browse and water, births and deaths by cause, who ate whom, recent sightings. |
| Saves | Versioned, stored on the device, restored by deterministic replay, listed with a 3D thumbnail, species counts and when they were saved. |

## Android quick start

Requirements: Android Studio with Android SDK 37, and an emulator or an Android phone. Gradle downloads JDK 21 on
first use. Earlier development notes used the `android-37.1` Google APIs Play Store (16 KB pages) arm64 image at
720 × 1280. The current audit used an API 35 / Android 15 emulator with a compact 360 × 640 dp viewport
(720 × 1280 pixels).

From Android Studio, open the project folder, pick the `androidApp` run configuration and press Run.

From a terminal, Gradle needs to know where the SDK is. Android Studio writes `local.properties` for you; otherwise
set `ANDROID_HOME`, for example:

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
```

Build the release APK (non-debuggable, not minified, and signed with the local debug key so it installs directly)
and install it on one device. Use `adb devices` to find the serial if more than one device is connected:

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

Requirements: a Mac with Xcode 27.2 and an iOS Simulator runtime of iOS 18.2 or later. Earlier development notes
used an iPhone 17e simulator running iOS 26.5. The current compact-screen audit used an iPhone SE simulator at
375 × 667 pt (750 × 1334 pixels), including an actual modified-world save, app restart and restore.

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

The current suite has **132 shared tests**, all passing on the Android host runner and an iOS ARM64 simulator. The
API 35 instrumented runner also passed 133 tests: the shared suite plus the native animation gallery:

```bash
./gradlew :shared:testAndroidHostTest
```

```bash
./gradlew :shared:iosSimulatorArm64Test
```

With an Android emulator or device connected, the shared instrumented suite runs with:

```bash
./gradlew -Pkotlin.incremental=false :shared:connectedAndroidDeviceTest
```

The final full audit rerun disabled incremental compilation after a failure in Kotlin's incremental compiler. These
are shared logic and rendering tests. Additional Android application instrumentation checks native accessibility
selection, sliders, switches, animal inspection and the guided lesson. The TalkBack-specific check requires the
reader and touch exploration to be enabled; it verifies native focus and activation, without certifying speech or
physical gestures. Native animation contact sheets use the actual renderer with controlled fixtures.

The original 57 tests remain. Their 28 ecosystem-engine tests cover:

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
- save and load round trips, and rejection of broken or future-format saves; saves written before the counts and
  save-time fields existed still load and replay to the same state;
- the 10-seed repeat reproducing the interactive comparison exactly when given the world's own seed, and every
  predation death recording the animal that made the kill.

Two original tests cover the sandbox session: event notes come only from recorded kills, births and water changes,
and watching for them never changes the simulation. Four original tests cover the renderer and camera: panning
stays inside the map and camera transitions settle where they were sent; the terrain surface is valid and animals are placed at its
exact height; terrain colour changes smoothly between neighbouring vertices, so the simulation grid is not drawn;
and a new spring forest is not drawn under snow before its first simulated hour.

The other 23 original tests are the lesson's: its keyed random draws, rules, reference checkpoints, fork isolation,
the 20-seed batch, and the 3D placement of every animal on its simulated tile.

The audit adds 27 regressions: nine session/HUD tests for pending-work isolation, lifecycle pause and displayed-day
coherence; four strict save-decoder tests; two complete-state copy/replay tests; six geometry, preview-camera and
rendering-isolation tests; two palette-contrast tests; and four population-ledger, exact-fork-counter and death-copy
tests. These checks do not certify every animation, screen, accessibility flow or device-performance target.

Eight follow-up tests cover the audit fixes: a charge that ends in a strike costs sprint effort under rule 2 while
rule 1 keeps its recorded cost (all 20 seeds of the audit's scenario); the rule version is saved, and saves without
one replay with rule 1 to the same state; unreadable saves are kept when the library is rewritten; worlds past the
replay limit are refused before saving; totals since creation start from the founders and include day-0 births;
halving vegetation shows up in absolute grass; removing a species is not reported as dying out; and overlapping
animals are drawn apart within a fixed bound without touching the simulation. A ninth checks that grazers can
reach the grass and that each species keeps its resting style.

Eighteen further regressions cover save admission and storage failures, sprint pose precedence, the three
predators' energy and hydration costs, and Home copy and error-message contrast. Save ages are checked again when
capturing, encoding and restoring, so a world crossing the replay limit cannot be written through a stale Save
button. A failed library
read blocks writes until a successful retry; Save can retry without leaving the current world. Updates use the
latest library even before the UI refreshes. Failed saves and deletions report the problem without replacing the
loaded library. Unreadable records retain their original contents. Replay comparisons also include founder counts,
per-hour sprint state and absolute resource history. Both ecological rule-version reference hashes are unchanged.

Another 21 shared regressions cover bounded crowd separation, all-species motion and death transitions, actual
animal selection in both scenes, and chart descriptions. Large text uses wrapping choices and a scrollable guided
lesson; its predictions, fork, branches and timeline have native interaction checks.

Android lint runs with `./gradlew :androidApp:lintDebug` and reports no errors, with one warning about the redundant
`drawable-v24` folder.

## Architecture

Everything except two app entry points and three small platform adapters lives in the `shared` module. The
28 November verification counted **10,709 common / 10,875 total nonblank Kotlin and Swift main-source lines:
98.473563% shared**.
The count includes code and comments, and excludes tests, resources, build configuration and generated/build
output. This measures source lines, not binary size or share of functionality.

| Package in `shared/src/commonMain` | What it does |
| --- | --- |
| `ecology` | The generalized ecosystem engine. Species are data (`Traits`), environments are data, and one set of rules runs them all: climate, vegetation, water, needs-based behaviour, hunting, breeding, mortality, metrics, what-if forks, replay and the save format. No Compose imports. |
| `simulation`, `experiment` | The original wolf–sheep–grass engine and its fork experiment, kept unchanged with their reference results. |
| `scene` | The 3D pipeline: orbit camera, low-poly mesh building, nine procedural animal models, biome scenery, and a generic `SceneContent` interface that both the sandbox and the original lesson draw through. |
| `ui` | Screens and state holders: home, builder, sandbox, sheets, insights, species knowledge, model explanation, and the original lesson. |

Platform code is 146 nonblank lines in this count: `MainActivity` on Android, the SwiftUI wrapper on iOS, a reduced-motion check,
a save store (a file on Android, `NSUserDefaults` on iOS) and one function per platform that hands a finished
triangle batch to the native Skia canvas.

### Why the engine is deterministic

All simulation state is integer: positions in thousandths of a cell, energy and water in thousandths of a day of
reserve, biomass in grams, water in millilitres. Every random choice is a keyed draw
(`roll(seed, hour, purpose, animal, salt)`) built on the SplitMix64 mixing function, so a choice depends only on
what it is for, never on evaluation order. The only floating-point call is `sqrt`, which is exactly rounded on every
platform. That is why a what-if copy with no change stays identical to the original, why a save can be stored as
*settings + list of changes + number of hours* and replayed, and why Android and iOS produce the same world.

The scene loop advances fixed hourly engine steps from elapsed frame time and interpolates animals between their
previous and current positions. For the same settings, seed, interventions and number of simulation ticks,
ecological outcomes are deterministic; camera reads do not change them. Slow rendering can reduce wall-clock
playback speed.

### How the 3D works

The scene is drawn by a small shared Kotlin pipeline on top of Skia, the GPU-backed renderer Compose already uses on
both platforms. Each frame, Kotlin projects triangles through the orbit camera and hands vertex batches to the
native canvas, one per layer: terrain, ground, shadows and water, grass, objects, and an overlay for locator pins.

- **Terrain without a grid.** The ground is one indexed heightfield at half-cell resolution with a colour per vertex.
  Each vertex samples the simulated cells around it (grass left, browse left, habitat) through a gentle domain warp,
  adds low-frequency variation, and is lit with a smooth normal, so the GPU blends colour across the surface. The
  simulation is still a 24 × 24 grid; the drawing no longer shows it. The colours are recomputed every six hours of
  model time, so grazing, drought and snow show on the ground; positions and indices are built once per world.
- **Biomes.** The savanna has flat-topped acacias, termite mounds, rock outcrops on bare ground and warm low sun; the
  forest has conifer stands, broadleaf trees that turn in autumn and lose their leaves in winter, shrubs, fallen logs
  and cooler light. Trees and shrubs cast soft shadows; animals have soft contact shadows.
- **Water.** Waterholes are irregular, deep in the middle, shallow and translucent at the edge, ringed with wet mud,
  and carry slow glints. They shrink with the simulated water volume and expose the muddy bed as they dry.
- **Animals.** Nine procedural low-poly models with tapered jointed legs, eyes and species features (mane, trunk and
  ear fans, stripes, lyre horns, antlers, bushy tails), drawn about 1.6 times life size against the map so they read
  at a distance. Every pose comes from the engine's state: stride length follows the distance actually walked;
  running gallops; stalking crouches; fleeing raises the tail; grazing, browsing, drinking and feeding lower the
  head to the grass; predators crouch over a kill. Resting follows each species: lions, wolves and foxes lie like a
  sphinx, gazelles, deer, sheep and rabbits fold their legs under them while about one in four stays standing,
  and zebras and elephants doze on their feet; animals lie down a moment apart rather than all at once. Idle animals
  breathe; the dead fall and fade.

Considered and rejected after checking the alternatives: SceneView's Compose Multiplatform module is a single-model
viewer (alpha on iOS, no per-frame callback there, and its iOS backend is the deprecated SceneViewSwift package), so
it cannot drive hundreds of independently animated animals; a native Filament plus RealityKit pair would need two
renderers, a Swift bridge and converted assets. Per-vertex colour and an indexed terrain were the missing pieces in
the shared pipeline, so it was improved rather than replaced. No GLB assets are used, because this renderer does not
load them and the procedural models are drawn by the same code on both platforms.

The audit's API 35 software-emulator forest sample recorded 48 ms p50 frame latency and 24.60% janky frames.
Profiling showed animal mesh submission was the main CPU cost, because every triangle re-transformed its three
corners. Meshes now transform each shared vertex once and skip back faces before shading, and legs, antlers and horns
lost hidden triangles. On the same emulator after the fix, a 10-second forest sample recorded 30 ms p50, 44 ms p95
and 2.5% janky frames, and the savanna 27 ms p50 and 1.2%. The samples are shorter than the audit's, so they
indicate rather than prove the improvement.
On 30 November, a signed Release build was measured on an iPhone 17 with Apple's application-scoped XCTest hitch,
CPU and memory metrics. The checks covered Home, both habitats, camera motion, a 7-animal world, a paused
126-animal world, rapid playback, what-if calculations and Insights scrolling. Three measured iterations per
scenario produced mean hitch ratios from 0 to 11.43 ms/s; the small savanna sample had the largest ratio, so
occasional hitches remain a concern. These measurements do not establish a minimum FPS, sustained leak freedom,
or performance on a mid-range Android phone. The world is capped at 400 animals; use Release when judging performance.

## The ecosystem model in brief

- **Time.** One step is one hour. A model year is 40 days with four 10-day seasons; maturity, birth intervals and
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

Species differ only through their trait values. There are no per-species rules in the engine. The app's *How the
model works* screen lists the assumptions, sources and what is left out, and each species card marks its values as
taken from the literature or simplified for the model.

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

- Saves replay from day 0, so loading an old world takes a moment, and replays are limited to 5,000 days. Older
  worlds cannot be saved; the app says so instead of writing a save it could not reopen.
- Drawn animal positions are nudged up to 0.8 cells apart so herds do not interpenetrate and animals do not stand
  inside trunks, shrubs, rocks or the water, and small species are drawn up to 1.45 times larger so they read at a
  distance. The simulation's own positions are unchanged.
- Small closed worlds are unstable. With predators present, many seeds end in a predator boom and crash within
  100 to 250 days. Those are reported outcomes of the uncalibrated teaching model, influenced by its time compression; they do not
  establish how a real ecosystem of this size behaves. Long runs can lose species.
- Two environments and nine species. Adding more means adding data, a model and tests, not new rules.
- A what-if is one pair of runs; *Repeat with 10 seeds* shows the spread across seeds, but ten seeds are not a
  statistical test.
- The 40-day model year makes populations swing faster and harder than real ones, because animals still eat a real
  daily ration while breeding nine times faster. The app's *How the model works* screen says so.
- Event notes can fly the camera to where something happened, but the app does not store past states, so it cannot
  jump back to that moment.
- Trees can still hide animals in dense forest; the locator pins draw over them.
- No day and night cycle, no wind in the trees, no sound, no tablet-specific layout, no localisation.
- Rendering timings have only been sampled on Android emulators. Physical-device and iOS frame-rate targets remain unverified.

## Credits

- All 3D content is original and built in code from simple low-poly shapes in `scene/AnimalModels.kt`,
  `scene/Scenery.kt` and `scene/WorldScenery.kt`. No third-party models, textures, fonts, icons or sounds are used;
  the interface glyphs are drawn in `ui/Glyphs.kt`.
- Species values come from the published sources shown in the app on each species card and in *How the model works*.
- The wolf–sheep–grass lesson follows the tradition of predator–prey teaching models such as NetLogo's
  Wolf Sheep Predation. The keyed draws use the SplitMix64 mixing function (Steele, Lea and Flood, *Fast Splittable
  Pseudorandom Number Generators*, OOPSLA 2014).
- Built with Kotlin Multiplatform, Compose Multiplatform, Material 3 and AndroidX libraries, all under the Apache
  License 2.0. Rendering uses Skia through Compose (BSD 3-Clause).

## License

MeadowFork is released under the [Apache License 2.0](LICENSE).
