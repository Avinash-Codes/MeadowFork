# The MeadowFork ecosystem model

This document describes the generalized ecosystem model behind the MeadowFork sandbox. It loosely follows the ODD
protocol (Overview, Design concepts, Details) used to describe individual-based models (Grimm et al. 2006, 2020).

The code is in `shared/src/commonMain/kotlin/com/avinash/meadowfork/ecology`. The original wolf–sheep–grass lesson
uses a separate, simpler engine in `simulation`; its rules are listed at the end.

**Status.** This is a teaching model. Parameters were chosen from the literature where a value was available and
then simplified and tuned so that a small world behaves plausibly. It has not been calibrated or validated against
field data. Its results describe this model, not a real ecosystem.

## 1. Purpose

To let a learner build a small ecosystem, watch individual animals meet their needs, change one thing and compare
the two outcomes. The model is meant to show mechanisms and their interactions: food and water limitation,
competition between grazers, predation and its dependence on body size, seasonality, drought, and density
dependence. It is not meant to forecast population sizes.

## 2. Entities, state variables and scales

**World.** A 24 × 24 grid of cells. Each cell has a habitat (grassland, woodland, bare ground or water), a ground
height used only for drawing, and two vegetation pools: grass and browse (leaves, shrubs, fruit), each with a
capacity. A world has two water bodies with a volume, a capacity, a rain catchment and, in the temperate
environment, a stream inflow.

**Animals.** Each animal has an identity, species, sex, mother, birth day, lifespan, position, heading, energy,
hydration, current activity, hunting target, threat, and cooldowns. Energy and hydration are measured in days of
reserve: an animal with 6 days of energy reserve that eats nothing starves in about 6 days at normal effort.

**Carcasses.** A kill leaves a carcass with a mass that feeds predators and scavengers and decays.

**Climate.** Day of year, mean and hourly temperature, rain today, soil moisture, and whether a drought is on.

**Units.** All state is integer. Positions are in thousandths of a cell, energy and hydration in thousandths of a
day, biomass in grams, water in millilitres, temperature in tenths of a degree Celsius.

**Time.** One step is one hour; 24 steps make a day.

**Compression, stated plainly.**

- *Seasons and life history.* One model year is 40 days, in four seasons of 10 days. Gestation, age at maturity,
  birth interval and lifespan are scaled by about 40/365. This lets several generations fit in a few minutes.
- *Daily needs are not compressed.* Animals eat and drink a real daily ration. Because a model year is about nine
  times shorter than a real one, prey populations renew about nine times faster, relative to what predators eat,
  than in nature. This is what allows a few dozen animals to stand in for herds of hundreds, and it is the largest
  single distortion in the model.
- *Space.* The map is tiny compared with a real home range. A cell holds 30–40 kg of grass at capacity, roughly the
  standing dry matter of a ten-metre square of productive grassland, while animals cross a cell in an hour. Speeds
  are in cells per hour and are relative, not literal.
- *Numbers.* A world holds at most 400 animals.

## 3. Process overview and scheduling

At the first hour of each day:

1. Mean temperature for the day is interpolated between seasonal means.
2. Rain is drawn from the season's chance and range. A drought divides the chance by four and halves the amount.
3. Soil moisture dries by a temperature-dependent fraction and gains from rain.
4. Grass and browse grow or die back in every cell.
5. Water bodies gain rain and inflow and lose evaporation.
6. Carcasses decay. Breeding is evaluated. Animals past their lifespan die of old age.
7. The day's populations, resources, births and deaths by cause are recorded.

Every hour, each living animal in order of identity:

1. Chooses and carries out one behaviour (section 5).
2. Pays its energy and water cost for that hour, including heat or cold stress.
3. Dies of starvation, thirst or exposure if a reserve reaches zero.

Animals act in a fixed order by identity. Every random choice is a keyed draw from
`(world seed, hour, purpose, animal identity, salt)` using the SplitMix64 mixing function, so a choice does not
depend on what else was evaluated before it.

## 4. Design concepts

**Emergence.** Population curves, where herds gather, which species runs out of food first, and whether predators
persist are not scripted. They follow from the rules below.

**Adaptation.** Animals choose among behaviours from their own state: the more urgent of hunger and thirst wins,
and a desperate animal tolerates a nearby resting predator to reach water.

**Sensing.** Animals perceive others within a species-specific vision radius, reduced when the other animal is in
woodland. Prey notice a stalking predator by chance, more often if the species is vigilant and if several herd
members are close.

**Interaction.** Indirect competition through shared grass, browse and water; predation; scavenging; herd defence;
pack hunting; crowding of one's own species.

**Stochasticity.** Rain, movement jitter, noticing a stalker, hunt success, litter size, breeding and lifespan
variation are random but reproducible from the seed.

**Observation.** Daily counts per species, births, deaths by cause, a predator-by-prey kill matrix, grass, browse
and water as a share of capacity, temperature, rain, and an event log (first births, water sources drying or
refilling, changes made by the user, species dying out).

## 5. Submodels

### Vegetation

For each cell and pool, with biomass *B*, capacity *K*, rate *r* and a growth factor *g* between 0 and 1:

    B ← B + r · B · (1 − B/K) · g + 0.004 · K · g − loss · B

The second term lets bare cells recolonise. For grass, *g* is soil moisture (0 to 1), multiplied in the temperate
environment by a warmth factor that reaches zero at 5 °C. Browse uses *0.5 + g/2*, so woody plants keep growing
slowly in dry spells. Loss is 3% a day when frozen and 1.5% a day when *g* is below 0.15 (a third of that for
browse). *r* is 0.30 a day for grass and 0.12–0.14 for browse.

Grazers can only crop a cell down to a species-specific floor: 12% of capacity for zebra, 4% for gazelle, 2% for
rabbit. Small grazers can therefore keep feeding where large ones no longer can (after Bell 1971).

### Water

Each day a water body gains *rain × catchment + inflow*, scaled by the world's water setting, and loses a fixed
fraction to evaporation, scaled by temperature. Drinking removes the volume drunk. Below 50 litres a body counts as
dry. The drawn size of each waterhole follows its volume.

### Climate

| Environment | Season means (°C) | Rain chance per day | Notes |
| --- | --- | --- | --- |
| African savanna | 25, 23, 26, 30 | 55%, 8%, 40%, 4% | Two wet and two dry seasons, no inflow, strong evaporation. |
| Temperate forest and grassland | 11, 20, 10, 0 | 35%, 30%, 40%, 35% | Stream inflow, weak evaporation, no plant growth below 5 °C. |

Temperature follows a daily cycle around the mean, peaking at 14:00. Woodland gives shade on hot days.

### Energy and water budgets

Each hour an animal loses 1/24 of a day of energy at an effort of 100%. Effort is 70% resting or drinking, 90%
feeding, 110% walking, 120% stalking and 280% sprinting. Each tenth of a degree outside the species' comfort range
adds 1% of the hourly base. Water loss is the same base, increased by heat above 25 °C and by sprinting. An animal
whose energy reaches zero dies of starvation, or of exposure if it was well outside its comfort range; one whose
hydration reaches zero dies of thirst.

Body mass grows linearly from birth mass to adult mass at maturity. Rations and prey eligibility use current mass.

### Behaviour

Each hour, in priority order:

1. **Flee** a predator that is hunting it, or any predator able to take it that is closer than 0.6 cells. A resting
   or feeding predator further away is tolerated. Fleeing animals run directly away and break toward the middle of
   the map if cornered.
2. **Rest** outside the species' active hours, unless energy is below 30% or hydration below 40%.
3. **Drink or feed**, whichever reserve is lower, once hydration falls below 60% or energy below 65% (55% for
   hunters). Animals walk to the nearest drinkable water and drink to 95%, or go to the best cell within reach for
   their diet and feed until 92% full. Hunters look for prey or a carcass instead.
4. **Top up** on a nearby carcass if able to eat carrion and below 88% energy.
5. **Follow** the mother if young and more than 1.5 cells from her, or rejoin the herd or pack.
6. **Explore.**

### Predation

A predator may hunt an animal of another species if that animal's current mass lies within the predator's minimum
and maximum prey mass. It prefers prey near its preferred mass and nearby. A hunt has three stages: a stalk, during
which the prey may notice and flee; a charge, limited by the predator's stamina; and a strike within 0.7 cells.

Strike chance = base success + pack bonus × (allies within 3 cells, up to 3), +15 points for young prey, +10 for
prey below 30% energy, halved for prey heavier than twice the preferred mass, and reduced by the prey species' herd
defence when two or more adults of its kind are within 2.5 cells. A failed hunt costs the energy of the sprint and
a cooldown. A kill leaves 60% of the prey's mass as edible carcass, which loses 20% a day.

Young predators cannot hunt until 50–60% grown and depend on carcasses.

### Reproduction

Once a day, a female breeds with a species-specific chance if she is adult, above 55% energy and 35% hydration, in
a breeding season for her species, past her birth interval, has an adult male within 8 cells, and has fewer of her
own species within 8 cells than the species' crowding limit. Sex is fixed by identity. Litter size is drawn from
the species' range. Young are born beside the mother at 60% energy and 70% hydration, and each one costs the
mother 6% of her full energy reserve.

The crowding limit is the model's stand-in for territoriality and social regulation. It is a simplification, not a
measured value.

### Mortality

Predation, starvation, thirst, exposure and old age. Lifespan varies by ±15% between individuals. There is no
disease, accident or infant mortality: litter sizes for predators are set to the number of young that typically
survive infancy instead.

### Interventions and what-if runs

Adding animals, removing a species, starting or ending a drought, and scaling water or vegetation are recorded with
the hour they happened. A what-if copies the entire world state, applies one intervention to the copy and steps both
worlds with the same seed. Because draws are keyed, an animal that is unaffected by the change makes the same
choices in both worlds, so differences come only from the change and what follows from it.

A saved world is its settings, its list of interventions and its age in hours. Loading replays it.

## 6. Species parameters

Durations are in model days (40 per model year). "Lit." marks values taken from, or set within the range given by,
the cited source before time compression; "Simpl." marks values chosen for the model.

| Species | Adult mass | Food / day | Water / day | Comfort °C | Maturity | Lifespan | Young | Crowding limit |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Lion | 160 kg | 6 kg meat | 5 L | 5 to 36 | 140 | 480 | 1–2 | 5 |
| African elephant | 4,500 kg | 70 kg plants | 150 L | 8 to 38 | 440 | 2,400 | 1 | 10 |
| Plains zebra | 280 kg | 8 kg plants | 12 L | 5 to 36 | 120 | 800 | 1 | 30 |
| Thomson's gazelle | 22 kg | 0.7 kg plants | 1.5 L | 8 to 38 | 40 | 400 | 1 | 36 |
| Grey wolf | 40 kg | 3 kg meat | 2 L | −25 to 28 | 80 | 280 | 2–3 | 6 |
| Red deer | 130 kg | 3.5 kg plants | 8 L | −15 to 27 | 100 | 480 | 1 | 24 |
| European rabbit | 1.8 kg | 0.12 kg plants | 0.2 L | −10 to 28 | 16 | 80 | 3–5 | 45 |
| Red fox | 6 kg | 0.45 kg mixed | 0.5 L | −20 to 30 | 33 | 160 | 2–3 | 4 |
| Domestic sheep | 60 kg | 1.5 kg plants | 4 L | −5 to 26 | 60 | 440 | 1–2 | 30 |

| Predator | Prey mass range | Preferred | Base success | Pack bonus |
| --- | --- | --- | --- | --- |
| Lion | 15–600 kg | 300 kg | 30% | +8% per ally |
| Grey wolf | 8–350 kg | 100 kg | 16% | +9% per ally |
| Red fox | 0.1–6 kg | 1.8 kg | 35% | none |

Basis of the main values:

| Value | Basis |
| --- | --- |
| Body masses, litter sizes, lifespans | Lit.: Nowak 1999; AnAge (de Magalhães & Costa 2009). Lifespans and maturity then compressed. |
| Lion prey preference and intake | Lit.: Hayward & Kerley 2005; Schaller 1972. |
| Lion and wolf hunting success | Lit. for order of magnitude: Schaller 1972; Mech & Boitani 2003. Then tuned. |
| Herbivore intake of 1–2.5% of body mass a day | Lit.: Owen-Smith 1988. |
| Grazing succession (crop floors) | Lit. for the idea: Bell 1971. Floor values Simpl. |
| Activity hours, herd and pack behaviour | Lit.: Estes 1991; Mech & Boitani 2003; Clutton-Brock et al. 1982; Lloyd 1980. |
| Water needs | Lit. for elephant (Owen-Smith 1988); others scaled by body mass. Simpl. |
| Reserve days, speeds, vision, vigilance, herd defence, breeding chance, crowding limits | Simpl., tuned for plausible behaviour. |
| Wolf and fox litters of 2–3 | Simpl.: counts young that survive infancy, not litter size at birth. |
| Environment capacities, growth rates, rain, evaporation | Simpl. |

The app shows the same notes on each species card, each marked "From the literature" with its source or
"Simplified for this model".

Sheep are included as an experimental species. They are native to neither environment and are flagged as such.
Any species may be placed in either environment; a non-native species follows the same rules, and the inspector
reports when heat, cold or a lack of suitable prey is hurting it.

## 7. What is left out

Disease and parasites; fire; migration and dispersal in or out of the world; learning and memory; genetics;
nursing and parental provisioning beyond following; territories and dominance; sex-specific behaviour beyond
breeding; plant species, seed banks and nutrient cycling; snow cover as a barrier to feeding; scavenger and
decomposer communities; humans.

## 8. Known behaviour and limits

- **Predator boom and bust.** In a closed world this small, predators that do well tend to eat their prey down and
  then starve. Across seeds the savanna preset commonly loses its lions between day 100 and day 250, and some
  seeds keep all four species for longer. This is the classic result for closed predator–prey systems
  (Huffaker 1958) and for simple predator–prey models without refuges (Rosenzweig & MacArthur 1963). It is
  reported, not hidden.
- **Sensitivity to the seed.** Two worlds with the same settings and different seeds can end very differently. A
  single what-if comparison is one pair of runs and should be read that way. The app's *Repeat with 10 seeds* replays
  the same setup and the same change with ten seeds (the first is the world's own) and plots changed minus original
  for each species, so a learner can see whether a difference repeats or was one run's luck. Ten seeds show spread;
  they are not a statistical test.
- **Elephants in dry worlds.** Elephants need so much food and water that they are often the first to starve when
  smaller grazers have cropped a dry savanna.
- **Tuned, not fitted.** Parameters marked Simpl. were adjusted by hand until behaviour looked reasonable. No
  formal sensitivity analysis has been done.

## 9. How the model is checked

The shared tests assert species validity, predator–prey eligibility, feeding and water differences, drought and
winter effects, thirst deaths under scarcity, per-species accounting (start + born − died = alive), state bounds,
replay determinism, a fixed state hash that must match on the JVM and on iOS, what-if isolation, branching from a
stored state, real effects of adding and removing species, and save and load round trips. They check that the model
does what this document says. Further tests check that the ten-seed repeat reproduces the interactive comparison
exactly when given the world's own seed, that every predation death records its hunter, that the event notes shown in
the app come from recorded kills, births and water changes and never alter the simulation, and that saves written
before the summary fields existed still load and replay to the same state. They do not check that the model matches
nature.

## 10. Review: what the 40-day year distorts

This section was written after a critical review of the compression described in section 2. Nothing in the engine
was changed as a result; the reasons and a versioned path for changing it follow.

**The issue.** Life-history durations (maturity, birth interval, lifespan) were taken from real values and multiplied
by 40/365. Daily rations, daily plant growth, daily water use and hourly hunting were not. So the amount an animal eats
between one birth and the next is about 9.1 times smaller than in nature:

| Species | Model days between births | Food eaten between births in the model | Same interval uncompressed |
| --- | --- | --- | --- |
| Lion | 80 | 480 kg meat | about 4,400 kg |
| African elephant | 180 | 12,600 kg plants | about 115,000 kg |
| Plains zebra | 45 | 360 kg plants | about 3,300 kg |
| Thomson's gazelle | 23 | 16 kg plants | about 150 kg |
| Grey wolf | 40 | 120 kg meat | about 1,100 kg |
| Red deer | 40 | 140 kg plants | about 1,300 kg |
| European rabbit | 5 | 0.6 kg plants | about 5.5 kg |
| Red fox | 40 | 18 kg mixed | about 160 kg |

**What it distorts.**

- *Reproduction relative to feeding.* Every species turns food into offspring about nine times more efficiently
  than it would in nature. Numbers therefore respond to good and bad conditions within weeks of model time.
- *Predator–prey balance.* In model years, one lion eats roughly 240 kg a year, which a single zebra's yearly
  production of young can almost replace; in nature a lion needs the yearly production of several zebras. The
  higher effective conversion from prey to predators is the textbook condition for unstable, overshooting
  predator–prey cycles (Rosenzweig 1971; Rosenzweig & MacArthur 1963). The predator boom and bust in section 8 is
  at least partly a product of this compression, not only of the small closed map.
- *Resource depletion.* Daily grazing and daily regrowth are balanced at real rates, but herbivore numbers can grow
  nine times faster per kilogram eaten, so after a wet season they overshoot and crop the grass down quickly.
- *Seasonal survival.* Each season lasts 10 days. Most species carry 6–20 days of energy reserve, so an adult can live
  through an entire dry season on reserves if it can reach water. Real dry-season die-offs, which build over months,
  are underrepresented; thirst, through shrinking waterholes, is the main seasonal killer instead.
- *Survival patterns.* A lifespan is 9.1 times shorter in days, but the daily risk of being hunted is not reduced, so
  an animal faces far fewer days of risk per lifetime than a real one. Deaths from old age are therefore more common,
  and the age structure older, than the literature would suggest.
- *Long-term dynamics.* Taken together, populations cycle faster and with larger swings than real ones, and
  extinctions in small worlds come sooner. Results should be read as qualitative directions ("more zebras without
  lions"), never as rates or timings.

**Classification of values.**

| Kind | Examples |
| --- | --- |
| Literature-supported | Body masses, litter sizes, daily rations (1–2.5% of body mass), prey size preferences, activity hours |
| Simplified assumptions | The 40-day year, ten-day seasons, the 24 × 24 map, single-step hunts, no disease or migration |
| Tuned by hand | Reserve days, speeds, vision, vigilance, breeding chance, crowding limits, hunting success after the base value |
| Emergent results | Herds gathering at water, predator boom and bust, which species dies out first, what-if differences |

**A versioned path, not yet taken.** Making reproduction slower would change every run, every saved world and every
guided result, and it would not by itself make the model accurate. The proposed change is therefore a rule version
rather than an edit: a `rules` number in the world settings and in saves, where version 1 is today's behaviour and is
what every existing save and preset replays with, and version 2 scales the birth interval, maturity and lifespan by a
single documented factor while leaving daily needs unchanged. It would be accepted only with: the existing version 1
state hash and reference tests left untouched; a sensitivity test comparing versions 1 and 2 across the same seeds for
the size and timing of predator swings; and a note in the app on which rule version a world uses. Until then the
distortion is stated here and in the app instead of being tuned away.

## 11. The original lesson's model

A 20 × 20 meadow of grass, sheep and wolves with one step per day:

- Animals stay or move one tile each day and use 1 energy. A move off the edge becomes a stay.
- On a shared tile each wolf catches at most one sheep (+20 energy). Caught sheep are removed before grazing.
- Each ready grass tile feeds one sheep per day (+7 energy) and then regrows for 16 days.
- Energy is capped at 40, and an animal at 0 energy starves.
- Sheep with 12+ energy have a 9% daily chance of a lamb; wolves with 18+ energy have a 4% chance. Parent and young
  split the parent's energy.
- Competition on a tile is settled in a fixed order by animal identity.

It leaves out seasons, ageing, water and body size, and is kept for its fixed, repeatable reference experiment.

## References

- Bell, R. H. V. (1971). A grazing ecosystem in the Serengeti. *Scientific American* 225.
- Clutton-Brock, T. H., Guinness, F. E. & Albon, S. D. (1982). *Red Deer: Behavior and Ecology of Two Sexes*.
- de Magalhães, J. P. & Costa, J. (2009). A database of vertebrate longevity records and their relation to other
  life-history traits. *Journal of Evolutionary Biology* 22. (AnAge)
- Estes, R. D. (1991). *The Behavior Guide to African Mammals*.
- Grimm, V. et al. (2006). A standard protocol for describing individual-based and agent-based models.
  *Ecological Modelling* 198; and Grimm, V. et al. (2020). The ODD protocol: a second update. *JASSS* 23.
- Hayward, M. W. & Kerley, G. I. H. (2005). Prey preferences of the lion. *Journal of Zoology* 267.
- Holling, C. S. (1959). The components of predation as revealed by a study of small-mammal predation of the
  European pine sawfly. *The Canadian Entomologist* 91.
- Huffaker, C. B. (1958). Experimental studies on predation: dispersion factors and predator–prey oscillations.
  *Hilgardia* 27.
- Kleiber, M. (1947). Body size and metabolic rate. *Physiological Reviews* 27.
- Lloyd, H. G. (1980). *The Red Fox*.
- Lotka, A. J. (1925). *Elements of Physical Biology*. Volterra, V. (1926). Fluctuations in the abundance of a
  species considered mathematically. *Nature* 118.
- Mech, L. D. & Boitani, L. (eds) (2003). *Wolves: Behavior, Ecology, and Conservation*.
- Nowak, R. M. (1999). *Walker's Mammals of the World*, 6th edition.
- Owen-Smith, R. N. (1988). *Megaherbivores*.
- Rosenzweig, M. L. (1971). Paradox of enrichment: destabilization of exploitation ecosystems in ecological time.
  *Science* 171.
- Rosenzweig, M. L. & MacArthur, R. H. (1963). Graphical representation and stability conditions of
  predator–prey interactions. *The American Naturalist* 97.
- Schaller, G. B. (1972). *The Serengeti Lion*.
- Steele, G. L., Lea, D. & Flood, C. H. (2014). Fast splittable pseudorandom number generators. *OOPSLA 2014*.
- Wilensky, U. (1997). NetLogo Wolf Sheep Predation model. Center for Connected Learning, Northwestern University.
