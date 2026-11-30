package com.avinash.meadowfork.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.Animal
import com.avinash.meadowfork.ecology.Climate
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.EventKind
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.Hunt
import com.avinash.meadowfork.ecology.Intervention
import com.avinash.meadowfork.ecology.Insights
import com.avinash.meadowfork.ecology.PopulationCheckpoint
import com.avinash.meadowfork.ecology.PairedOutcome
import com.avinash.meadowfork.ecology.PairedRepeat
import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldConfig
import com.avinash.meadowfork.scene.WorldView
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class Speed(val label: String, val ticksPerSecond: Float)

enum class SightingKind { Hunt, Birth, Death, Herd, Water, Grass, Extinction }

class Sighting(
    val serial: Int,
    val day: Int,
    val kind: SightingKind,
    val text: String,
    val speciesId: String,
    val x: Int? = null,
    val z: Int? = null,
    val focusId: Int? = null,
)

val SPEEDS = listOf(Speed("1×", 3f), Speed("3×", 9f), Speed("8×", 24f), Speed("24×", 72f))

class InspectedAnimal(
    val animal: Animal,
    val lifeStage: String,
    val energyPercent: Int,
    val waterPercent: Int,
    val doing: String,
    val challenges: List<String>,
)

class SandboxSession(
    val config: WorldConfig,
    initial: World? = null,
    val hint: String? = null,
    autoPlay: Boolean = true,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : WorldView {
    var primary by mutableStateOf(initial ?: EcoEngine.create(config))
        private set
    var alternate by mutableStateOf<World?>(null)
        private set
    var whatIf by mutableStateOf<Intervention?>(null)
        private set
    var forkDay by mutableIntStateOf(0)
        private set
    private var forkTick = 0
    var forkBaseline by mutableStateOf<PopulationCheckpoint?>(null)
        private set
    var repeat by mutableStateOf<List<PairedOutcome>?>(null)
        private set
    var repeatDay by mutableIntStateOf(0)
        private set
    var repeating by mutableStateOf(false)
        private set
    var repeatProgress by mutableIntStateOf(0)
        private set
    var viewingAlternate by mutableStateOf(false)
    private var playbackState by mutableStateOf(autoPlay)
    private var playbackVersion = 0
    var playing: Boolean
        get() = playbackState
        set(value) {
            val wasPlaying = playbackState
            playbackVersion++
            playbackState = value
            if (wasPlaying && !value) pulse++
        }
    var alerts by mutableStateOf(true)
    var speedIndex by mutableIntStateOf(1)
    var pulse by mutableIntStateOf(0)
        private set
    var busy by mutableStateOf(false)
        private set
    var busyProgress by mutableIntStateOf(0)
        private set
    override var selectedId by mutableStateOf<Int?>(null)
        private set
    override var tickFraction = 0f
        private set
    override var highlightSpecies by mutableStateOf<String?>(null)
    var sighting by mutableStateOf<Sighting?>(null)
        private set
    val sightings = ArrayList<Sighting>()
    private var watched: World? = null
    private var seenId = 0
    private var seenEvents = 0
    private var serial = 0
    private var waterLow = false
    private var grassLow = false
    private val lastToast = HashMap<String, Int>()
    private var accumulator = 0f
    private var sincePulse = 0f
    private var workVersion = 0

    override val world: World get() = if (viewingAlternate) alternate ?: primary else primary

    val live: World get() = if (pulse < 0) primary else world

    val comparing: Boolean get() = alternate != null

    override fun advance(seconds: Float) {
        if (!playing || busy || repeating) return
        accumulator += seconds * SPEEDS[speedIndex].ticksPerSecond
        var steps = 0
        while (accumulator >= 1f && steps < MAX_STEPS_PER_FRAME) {
            EcoEngine.step(primary)
            alternate?.let(EcoEngine::step)
            discover(world)
            accumulator -= 1f
            steps++
        }
        if (accumulator > 1f) accumulator = 1f
        tickFraction = accumulator
        sincePulse += seconds
        if (sincePulse >= PULSE_SECONDS) {
            sincePulse = 0f
            pulse++
        }
    }

    override fun select(id: Int?) {
        selectedId = id
    }

    fun locate(speciesId: String?) {
        highlightSpecies = speciesId
    }

    fun dismissSighting() {
        sighting = null
    }

    private fun discover(current: World) {
        if (current !== watched) {
            watched = current
            seenId = current.nextId
            seenEvents = current.events.size
            return
        }
        val day = current.day
        for (fallen in current.fallen) {
            if (fallen.tick != current.tick - 1) continue
            val prey = fallen.species
            val killer = current.find(fallen.killerId)
            when {
                killer != null -> report(
                    current,
                    SightingKind.Hunt,
                    "${article(killer.species.id).capitalized()} caught ${article(prey.id)}",
                    prey.id,
                    fallen.x,
                    fallen.z,
                    killer.id,
                )
                fallen.fate == Fate.Thirst || fallen.fate == Fate.Starvation -> report(
                    current,
                    SightingKind.Death,
                    "${article(prey.id).capitalized()} ${fallen.fate.label.lowercase()}",
                    prey.id,
                    fallen.x,
                    fallen.z,
                    null,
                )
                else -> Unit
            }
        }
        if (current.nextId > seenId) {
            for (animal in current.animals) {
                if (animal.id < seenId || animal.motherId < 0) continue
                val key = "birth-${animal.species.id}"
                if (lastToast[key] == day) continue
                lastToast[key] = day
                report(
                    current,
                    SightingKind.Birth,
                    "A young ${animal.species.id} was born",
                    animal.species.id,
                    animal.x,
                    animal.z,
                    animal.id,
                )
            }
            seenId = current.nextId
        }
        while (seenEvents < current.events.size) {
            val event = current.events[seenEvents++]
            when (event.kind) {
                EventKind.Extinction -> report(current, SightingKind.Extinction, event.text, "")
                EventKind.Water -> report(current, SightingKind.Water, event.text, "")
                else -> Unit
            }
        }
        if (current.hour == 12) {
            val water = current.waterPercent()
            if (!waterLow && water < 15) report(current, SightingKind.Water, "Water is running critically low", "")
            waterLow = water < 25 && (waterLow || water < 15)
            val grass = current.grassPercent()
            if (!grassLow && grass < 20) report(current, SightingKind.Grass, "Grazing is becoming scarce", "")
            grassLow = grass < 30 && (grassLow || grass < 20)
            val drinkers = current.animals.filter { it.activity == Activity.Drinking }.groupBy { it.species }
            for ((traits, group) in drinkers) {
                val key = "herd-${traits.id}"
                if (group.size < HERD_SIZE || (lastToast[key] ?: -10) > day - 3) continue
                lastToast[key] = day
                val lead = group.first()
                report(
                    current,
                    SightingKind.Herd,
                    "${group.size} ${traits.plural.lowercase()} are drinking together",
                    traits.id,
                    lead.x,
                    lead.z,
                    lead.id,
                )
            }
        }
    }

    private fun report(
        current: World,
        kind: SightingKind,
        text: String,
        speciesId: String,
        x: Int? = null,
        z: Int? = null,
        focusId: Int? = null,
    ) {
        val found = Sighting(serial++, current.day, kind, text, speciesId, x, z, focusId)
        sightings += found
        if (sightings.size > MAX_SIGHTINGS) sightings.removeAt(0)
        sighting = found
    }

    private fun article(speciesId: String): String =
        if (speciesId.first() in "aeiou") "an $speciesId" else "a $speciesId"

    private fun String.capitalized(): String = replaceFirstChar(Char::uppercaseChar)

    fun cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.size
    }

    fun apply(intervention: Intervention) {
        if (comparing) return
        invalidatePendingWork()
        EcoEngine.apply(primary, intervention)
        pulse++
    }

    fun startWhatIf(intervention: Intervention) {
        invalidatePendingWork()
        forkBaseline = Insights.checkpoint(primary)
        alternate = EcoEngine.fork(primary, intervention)
        whatIf = intervention
        forkDay = primary.day
        forkTick = primary.tick
        repeat = null
        viewingAlternate = true
        selectedId = null
        pulse++
    }

    fun endWhatIf(keepChanged: Boolean) {
        val changed = alternate ?: return
        invalidatePendingWork()
        if (keepChanged) primary = changed
        alternate = null
        whatIf = null
        forkBaseline = null
        repeat = null
        viewingAlternate = false
        selectedId = null
        pulse++
    }

    suspend fun repeatAcrossSeeds(count: Int) {
        val change = whatIf ?: return
        if (count <= 0 || busy || repeating || alternate == null) return
        val version = ++workVersion
        repeating = true
        repeatProgress = 0
        val wasPlaying = playing
        playing = false
        val pausedVersion = playbackVersion
        try {
            val config = primary.config
            val log = primary.log.toList()
            val start = forkTick
            val end = primary.tick
            val results = withContext(workerDispatcher) {
                List(count) { index ->
                    coroutineContext.ensureActive()
                    if (version != workVersion) return@withContext emptyList<PairedOutcome>()
                    PairedRepeat.one(config, log, start, end, change, config.seed + index).also {
                        if (version == workVersion) repeatProgress = (index + 1) * 100 / count
                    }
                }
            }
            if (version != workVersion) return
            repeat = results
            repeatDay = end / Eco.HOURS_PER_DAY
        } finally {
            if (version == workVersion) {
                repeating = false
                if (playbackVersion == pausedVersion) playbackState = wasPlaying
            }
        }
    }

    fun restart() {
        invalidatePendingWork()
        primary = EcoEngine.create(config)
        alternate = null
        whatIf = null
        forkBaseline = null
        repeat = null
        viewingAlternate = false
        selectedId = null
        accumulator = 0f
        pulse++
    }

    suspend fun skipDays(days: Int) {
        if (days <= 0 || busy || repeating) return
        val version = ++workVersion
        busy = true
        busyProgress = 0
        try {
            val first = primary.copy()
            val second = alternate?.copy()
            withContext(workerDispatcher) {
                for (day in 0 until days) {
                    coroutineContext.ensureActive()
                    if (version != workVersion) return@withContext
                    EcoEngine.run(first, Eco.HOURS_PER_DAY)
                    second?.let { EcoEngine.run(it, Eco.HOURS_PER_DAY) }
                    if (version == workVersion) busyProgress = (day + 1) * 100 / days
                }
            }
            if (version != workVersion) return
            primary = first
            if (second != null) alternate = second
            accumulator = 0f
            tickFraction = 1f
        } finally {
            if (version == workVersion) {
                busy = false
                pulse++
            }
        }
    }

    private fun invalidatePendingWork() {
        workVersion++
        busy = false
        repeating = false
    }

    @OptIn(ExperimentalTime::class)
    fun capture(name: String): SavedWorld = SaveCodec.capture(primary, name, Clock.System.now().toEpochMilliseconds())

    fun inspect(id: Int): InspectedAnimal? {
        val current = world
        val animal = current.find(id) ?: return null
        val traits = animal.species
        val day = current.day
        val energy = animal.energy * 100 / traits.maxEnergy
        val water = animal.hydration * 100 / traits.maxHydration
        val challenges = buildList {
            if (energy < 35) add("Hungry: energy is down to $energy%")
            if (water < 40) add("Thirsty: water is down to $water%")
            if (animal.activity == Activity.Thirsty) add("No drinkable water left in this world")
            val felt = current.temperature / 10
            if (felt > traits.comfortMaxC) add("Too hot: $felt°C against a comfort limit of ${traits.comfortMaxC}°C")
            if (felt < traits.comfortMinC) add("Too cold: $felt°C against a comfort limit of ${traits.comfortMinC}°C")
            if (!traits.isNativeTo(current.environment.id)) {
                add("Not native to the ${current.environment.name}")
            }
            current.find(animal.threatId)?.let { add("Being chased · ${it.species.name}") }
            val alone = current.animals.none { it.species === traits && it !== animal }
            if (alone) add("The last of its kind here, so it cannot breed")
            if (traits.hunting != null && Hunt.isHunter(animal, day)) {
                val prey = current.animals.any { Hunt.canHunt(traits, it.species, it.massGrams(day)) }
                if (!prey && traits.plantSharePercent == 0) add("No prey of a size it can hunt")
            }
            if (isEmpty()) add("Doing well right now")
        }
        val doing = when (animal.activity) {
            Activity.Stalking, Activity.Charging ->
                current.find(animal.targetId)?.let { "${animal.activity.label} · ${it.species.name}" }
                    ?: animal.activity.label
            else -> animal.activity.label
        }
        val stage = when {
            !animal.isAdult(day) -> "Young, ${animal.growthPermille(day) / 10}% grown"
            animal.ageDays(day) > animal.lifespanDays * 8 / 10 -> "Old adult"
            else -> "Adult"
        }
        return InspectedAnimal(
            animal,
            "$stage · ${if (animal.female) "female" else "male"}",
            energy,
            water,
            doing,
            challenges,
        )
    }

    fun statusLine(): String {
        val current = world
        val weather = when {
            current.drought -> "drought"
            current.rainToday > 0 -> "rain ${current.rainToday} mm"
            else -> "dry"
        }
        return "${Climate.seasonName(current)} · ${current.temperature / 10}°C · $weather"
    }

    private companion object {
        const val MAX_STEPS_PER_FRAME = 6
        const val PULSE_SECONDS = 0.25f
        const val MAX_SIGHTINGS = 40
        const val HERD_SIZE = 5
    }
}
