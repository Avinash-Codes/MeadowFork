package com.avinash.meadowfork.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.avinash.meadowfork.experiment.BatchSummary
import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.COMPARISON_DAYS
import com.avinash.meadowfork.experiment.ForkRun
import com.avinash.meadowfork.experiment.PairedOutcome
import com.avinash.meadowfork.experiment.REPEAT_SEEDS
import com.avinash.meadowfork.experiment.forkFrom
import com.avinash.meadowfork.experiment.meadowHistory
import com.avinash.meadowfork.experiment.pairedOutcome
import com.avinash.meadowfork.scene.SceneSource
import com.avinash.meadowfork.simulation.AnimalId
import com.avinash.meadowfork.simulation.DeathCause
import com.avinash.meadowfork.simulation.Snapshot
import com.avinash.meadowfork.simulation.Species
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val GRASS_LANDMARK_PERCENT = 25
const val OPENING_DAY = 28
private const val INTRO_FIRST_DAY = 20
val PLAYBACK_SPEEDS = listOf(1f, 2f, 4f)

class AnimalInfo(val id: AnimalId, val species: Species, val energy: Int?, val activity: String)

enum class Trend(val sheepLabel: String, val grassLabel: String) {
    Up("More", "More"),
    Same("Same", "Same"),
    Down("Fewer", "Less"),
}

class LessonState(private val seed: Long = 42, reducedMotion: Boolean = false) : SceneSource {
    val prelude: List<Snapshot> = meadowHistory(seed, OPENING_DAY)

    var sheepPrediction by mutableStateOf<Trend?>(null)
        private set
    var grassPrediction by mutableStateOf<Trend?>(null)
        private set
    var run by mutableStateOf<ForkRun?>(null)
        private set
    var forking by mutableStateOf(false)
        private set
    var day by mutableIntStateOf(if (reducedMotion) OPENING_DAY else INTRO_FIRST_DAY)
        private set
    override var playhead by mutableFloatStateOf(day.toFloat())
        private set
    var speed by mutableFloatStateOf(PLAYBACK_SPEEDS[1])
    override var selectedAnimal by mutableStateOf<AnimalId?>(null)
        private set
    var showResults by mutableStateOf(false)
    var branch by mutableStateOf(Branch.Comparison)
    var playing by mutableStateOf(!reducedMotion)
    var reachedEnd by mutableStateOf(false)
        private set
    var showAccounting by mutableStateOf(false)
    var showRules by mutableStateOf(false)
    var batchOutcomes by mutableStateOf<List<PairedOutcome>>(emptyList())
        private set
    var batchRunning by mutableStateOf(false)
        private set
    private var batchJob: Job? = null

    val forkDay: Int get() = run?.forkDay ?: OPENING_DAY
    val endDay: Int get() = run?.endDay ?: (OPENING_DAY + COMPARISON_DAYS)
    private val firstDay: Int get() = if (run == null) 0 else forkDay
    private val lastDay: Int get() = if (run == null) OPENING_DAY else endDay

    val batchSummary: BatchSummary?
        get() = if (!batchRunning && batchOutcomes.isNotEmpty()) BatchSummary.of(batchOutcomes) else null

    val canFork: Boolean get() = sheepPrediction != null && grassPrediction != null && run == null && !forking

    val canForkAgain: Boolean get() = run != null && !forking && day != forkDay

    val revealDay: Int get() = if (reachedEnd) endDay else day

    val grassEvidenceDay: Int? get() = run?.firstDayGrassBelow(Branch.Comparison, GRASS_LANDMARK_PERCENT)

    fun predictSheep(trend: Trend) {
        sheepPrediction = trend
        settleOpening()
    }

    fun predictGrass(trend: Trend) {
        grassPrediction = trend
        settleOpening()
    }

    fun replayFromStart() {
        select(firstDay)
        playing = true
    }

    suspend fun fork() = startFork(prelude.last())

    suspend fun forkAgain() {
        val current = run ?: return
        startFork(current.snapshot(Branch.Baseline, day))
    }

    fun togglePlaying() {
        if (!playing && day >= lastDay) select(firstDay)
        playing = !playing
    }

    override fun advance(seconds: Float) {
        if (!playing) return
        val next = playhead + seconds * speed
        if (next >= lastDay) {
            select(lastDay)
            playing = false
        } else {
            playhead = next
            if (next.toInt() != day) day = next.toInt()
        }
    }

    override fun selectAnimal(id: AnimalId?) {
        selectedAnimal = id
    }

    override fun visibleDays(): Pair<Snapshot, Snapshot?> {
        val from = snapshotAt(branch, day) ?: prelude.last()
        val to = if (playhead > day) snapshotAt(branch, day + 1) else null
        return from to to
    }

    fun snapshotAt(branch: Branch, atDay: Int): Snapshot? {
        val current = run
        return when {
            current == null -> prelude.getOrNull(atDay)
            atDay < current.forkDay || atDay > current.endDay -> null
            else -> current.snapshot(branch, atDay)
        }
    }

    fun scrub(toDay: Int) {
        playing = false
        select(toDay.coerceIn(firstDay, lastDay))
    }

    fun step(days: Int) = scrub(day + days)

    fun skipToResults() {
        scrub(endDay)
        showResults = true
    }

    fun startOver() {
        cancelBatch()
        playing = false
        run = null
        sheepPrediction = null
        grassPrediction = null
        reachedEnd = false
        showAccounting = false
        showResults = false
        selectedAnimal = null
        branch = Branch.Comparison
        select(OPENING_DAY)
    }

    fun repeatAcrossSeeds(scope: CoroutineScope) {
        cancelBatch()
        val batchForkDay = forkDay
        batchRunning = true
        batchJob = scope.launch {
            for (seed in REPEAT_SEEDS) {
                val outcome = withContext(Dispatchers.Default) {
                    pairedOutcome(seed, batchForkDay, batchForkDay + COMPARISON_DAYS)
                }
                batchOutcomes = batchOutcomes + outcome
            }
            batchRunning = false
        }
    }

    fun showGrassEvidence() {
        branch = Branch.Comparison
        showResults = false
        scrub(grassEvidenceDay ?: endDay)
    }

    fun inspect(id: AnimalId): AnimalInfo {
        val today = snapshotAt(branch, day) ?: prelude.last()
        val animal = (today.world.sheep + today.world.wolves).firstOrNull { it.id == id }
        val yesterday = snapshotAt(branch, day - 1)
        val activity = when {
            animal == null -> {
                val death = today.activity.deaths[id]
                when (death?.cause) {
                    DeathCause.Eaten -> "Caught by a wolf on day $day"
                    DeathCause.Starved -> "Starved on day $day"
                    null -> "Not in this meadow on day $day"
                }
            }
            id in today.activity.born -> "Born today"
            id in today.activity.grazed -> "Grazed a ready grass tile today"
            today.activity.deaths.values.any { it.predator == id } -> "Caught a sheep today"
            yesterday != null && (yesterday.world.sheep + yesterday.world.wolves).any {
                it.id == id && it.tile != animal.tile
            } -> "Moved to a new patch today"
            else -> "Resting"
        }
        return AnimalInfo(id, id.species, animal?.energy, activity)
    }

    fun snapshot(branch: Branch): Snapshot = run?.snapshot(branch, day) ?: prelude[day]

    private fun settleOpening() {
        if (run != null) return
        playing = false
        select(OPENING_DAY)
    }

    private suspend fun startFork(atFork: Snapshot) {
        playing = false
        cancelBatch()
        forking = true
        run = withContext(Dispatchers.Default) { forkFrom(seed, atFork) }
        forking = false
        reachedEnd = false
        showAccounting = false
        showResults = false
        branch = Branch.Comparison
        select(atFork.world.day)
    }

    private fun cancelBatch() {
        batchJob?.cancel()
        batchJob = null
        batchRunning = false
        batchOutcomes = emptyList()
    }

    private fun select(newDay: Int) {
        day = newDay
        playhead = newDay.toFloat()
        if (run != null && newDay == endDay) reachedEnd = true
    }
}
