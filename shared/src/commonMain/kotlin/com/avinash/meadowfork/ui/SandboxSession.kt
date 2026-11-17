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
import com.avinash.meadowfork.ecology.Hunt
import com.avinash.meadowfork.ecology.Intervention
import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldConfig
import com.avinash.meadowfork.scene.WorldView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class Speed(val label: String, val ticksPerSecond: Float)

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
) : WorldView {
    var primary by mutableStateOf(initial ?: EcoEngine.create(config))
        private set
    var alternate by mutableStateOf<World?>(null)
        private set
    var whatIf by mutableStateOf<Intervention?>(null)
        private set
    var forkDay by mutableIntStateOf(0)
        private set
    var viewingAlternate by mutableStateOf(false)
    var playing by mutableStateOf(autoPlay)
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
    private var accumulator = 0f
    private var sincePulse = 0f

    override val world: World get() = if (viewingAlternate) alternate ?: primary else primary

    val live: World get() = if (pulse < 0) primary else world

    val comparing: Boolean get() = alternate != null

    override fun advance(seconds: Float) {
        if (!playing || busy) return
        accumulator += seconds * SPEEDS[speedIndex].ticksPerSecond
        var steps = 0
        while (accumulator >= 1f && steps < MAX_STEPS_PER_FRAME) {
            EcoEngine.step(primary)
            alternate?.let(EcoEngine::step)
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

    fun cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.size
    }

    fun apply(intervention: Intervention) {
        if (comparing) return
        EcoEngine.apply(primary, intervention)
        pulse++
    }

    fun startWhatIf(intervention: Intervention) {
        alternate = EcoEngine.fork(primary, intervention)
        whatIf = intervention
        forkDay = primary.day
        viewingAlternate = true
        selectedId = null
        pulse++
    }

    fun endWhatIf(keepChanged: Boolean) {
        val changed = alternate ?: return
        if (keepChanged) primary = changed
        alternate = null
        whatIf = null
        viewingAlternate = false
        selectedId = null
        pulse++
    }

    fun restart() {
        primary = EcoEngine.create(config)
        alternate = null
        whatIf = null
        viewingAlternate = false
        selectedId = null
        accumulator = 0f
        pulse++
    }

    suspend fun skipDays(days: Int) {
        if (busy) return
        busy = true
        busyProgress = 0
        try {
            val first = primary.copy()
            val second = alternate?.copy()
            withContext(Dispatchers.Default) {
                for (day in 0 until days) {
                    coroutineContext.ensureActive()
                    EcoEngine.run(first, Eco.HOURS_PER_DAY)
                    second?.let { EcoEngine.run(it, Eco.HOURS_PER_DAY) }
                    busyProgress = (day + 1) * 100 / days
                }
            }
            primary = first
            if (second != null) alternate = second
            accumulator = 0f
            tickFraction = 1f
        } finally {
            busy = false
            pulse++
        }
    }

    fun capture(name: String): SavedWorld = SaveCodec.capture(primary, name)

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
    }
}
