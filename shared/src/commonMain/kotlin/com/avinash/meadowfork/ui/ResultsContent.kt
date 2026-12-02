package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.BranchTotals
import com.avinash.meadowfork.experiment.DifferenceSummary
import com.avinash.meadowfork.experiment.ForkRun
import com.avinash.meadowfork.experiment.REPEAT_SEEDS
import com.avinash.meadowfork.simulation.MeadowRules
import kotlin.math.abs

internal val Branch.label: String
    get() = when (this) {
        Branch.Baseline -> "With wolves"
        Branch.Comparison -> "Wolves removed"
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PredictionRow(title: String, selected: Trend?, label: (Trend) -> String, onSelect: (Trend) -> Unit) {
    val largeText = LocalDensity.current.fontScale > 1.15f
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            modifier = if (largeText) {
                Modifier.fillMaxWidth()
            } else {
                Modifier.width(84.dp).align(Alignment.CenterVertically)
            },
        )
        Trend.entries.forEach { trend ->
            FilterChip(
                selected = selected == trend,
                onClick = { onSelect(trend) },
                label = { Text(label(trend)) },
                modifier = Modifier.semantics { contentDescription = "$title: ${label(trend)}" },
            )
        }
    }
}

@Composable
internal fun Charts(lesson: LessonState, run: ForkRun) {
    val sheep = Branch.entries.associateWith { branch -> run.history(branch).map { it.world.sheep.size } }
    val grass = Branch.entries.associateWith { branch -> run.history(branch).map { it.world.readyGrass } }
    val evidenceDay = lesson.grassEvidenceDay
    ComparisonChart(
        title = "Sheep alive",
        series = sheep,
        firstDay = run.forkDay,
        selectedDay = lesson.day,
        revealDay = lesson.revealDay,
        maxValue = sheep.values.maxOf { it.max() } * 11 / 10,
        format = { "$it" },
        branchLabel = { it.label },
    )
    val crossing = evidenceDay?.takeIf { it <= lesson.revealDay }
        ?.let { " ${Branch.Comparison.label} first fell below it on day $it." }
        .orEmpty()
    ComparisonChart(
        title = "Ready grass",
        series = grass,
        firstDay = run.forkDay,
        selectedDay = lesson.day,
        revealDay = lesson.revealDay,
        maxValue = MeadowRules.TILES,
        format = ::percentText,
        branchLabel = { it.label },
        landmarkValue = MeadowRules.TILES * GRASS_LANDMARK_PERCENT / 100,
        markerDay = evidenceDay,
        footnote = "Dotted line: $GRASS_LANDMARK_PERCENT% ready grass.$crossing",
    )
}

@Composable
internal fun Summary(lesson: LessonState, run: ForkRun, onGrassEvidence: () -> Unit, onRepeat: () -> Unit) {
    val baseline = run.totals(Branch.Baseline)
    val removal = run.totals(Branch.Comparison)
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("After 10 weeks (day ${run.endDay})", style = MaterialTheme.typography.titleMedium)
            SummaryRow("", Branch.Baseline.label, Branch.Comparison.label, "Difference", bold = true)
            SummaryRow(
                "Sheep alive",
                "${baseline.endSheep}",
                "${removal.endSheep}",
                signed(removal.endSheep - baseline.endSheep),
            )
            SummaryRow(
                "Ready grass",
                percentText(baseline.endReadyGrass),
                percentText(removal.endReadyGrass),
                "${signed(removal.endReadyGrass - baseline.endReadyGrass)} tiles",
            )
            SummaryRow(
                "Sheep that starved",
                "${baseline.sheepStarved}",
                "${removal.sheepStarved}",
                signed(removal.sheepStarved - baseline.sheepStarved),
            )
            val evidenceDay = lesson.grassEvidenceDay
            OutlinedButton(onClick = onGrassEvidence, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (evidenceDay != null) {
                        "Ready grass: show day $evidenceDay, first below $GRASS_LANDMARK_PERCENT%"
                    } else {
                        "Ready grass: never below $GRASS_LANDMARK_PERCENT%, show day ${run.endDay}"
                    },
                )
            }
            OutlinedButton(
                onClick = { lesson.showAccounting = !lesson.showAccounting },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (lesson.showAccounting) "Hide sheep accounting" else "Sheep that starved: show accounting")
            }
            if (lesson.showAccounting) SheepAccounting(baseline, removal, run)
            RepeatPanel(lesson, run, onRepeat)
            val sheep = lesson.sheepPrediction?.sheepLabel?.lowercase()
            val grass = lesson.grassPrediction?.grassLabel?.lowercase()
            Text("You predicted: sheep $sheep, ready grass $grass.", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun SheepAccounting(baseline: BranchTotals, removal: BranchTotals, run: ForkRun) {
    Text(
        "Sheep accounting, totals over days ${run.forkDay + 1}–${run.endDay}",
        style = MaterialTheme.typography.titleSmall,
    )
    SummaryRow("", Branch.Baseline.label, Branch.Comparison.label, "Difference", bold = true)
    listOf<Pair<String, (BranchTotals) -> Int>>(
        "Start (day ${run.forkDay})" to BranchTotals::startSheep,
        "+ Born" to BranchTotals::sheepBorn,
        "− Eaten by wolves" to BranchTotals::sheepEaten,
        "− Starved" to BranchTotals::sheepStarved,
        "= Alive (day ${run.endDay})" to BranchTotals::endSheep,
    ).forEach { (label, value) ->
        SummaryRow(label, "${value(baseline)}", "${value(removal)}", signed(value(removal) - value(baseline)))
    }
    Branch.entries.forEach { branch ->
        val t = run.totals(branch)
        Text(
            "${branch.label}: ${t.startSheep} + ${t.sheepBorn} − ${t.sheepEaten} − ${t.sheepStarved} = ${t.endSheep}",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    Text(
        "How can the wolf-free meadow end with more sheep alive and also record more sheep that starved?",
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
internal fun RepeatPanel(lesson: LessonState, run: ForkRun, onRepeat: () -> Unit) {
    val total = REPEAT_SEEDS.count()
    val seedRange = "${REPEAT_SEEDS.first}–${REPEAT_SEEDS.last}"
    val summary = lesson.batchSummary
    when {
        lesson.batchRunning -> {
            Text("Repeating with seeds $seedRange: ${lesson.batchOutcomes.size} of $total done")
            LinearProgressIndicator(
                progress = { lesson.batchOutcomes.size / total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        summary != null -> {
            Text("Repeated across ${summary.seeds} seeds ($seedRange)", style = MaterialTheme.typography.titleSmall)
            Text(
                "Each seed grows its own meadow to day ${run.forkDay}, copies it, removes the wolves in the copy " +
                    "and compares both at day ${run.endDay}. Differences are wolves removed minus with wolves.",
                style = MaterialTheme.typography.bodySmall,
            )
            DifferenceLines("Sheep alive", summary.sheep, summary.seeds, "")
            DifferenceLines("Ready grass", summary.grass, summary.seeds, " tiles")
            DifferenceLines("Sheep that starved", summary.starved, summary.seeds, "")
            Text(
                "These are the observed results for these ${summary.seeds} seeds under these model rules.",
                style = MaterialTheme.typography.labelSmall,
            )
        }
        else -> OutlinedButton(onClick = onRepeat, modifier = Modifier.fillMaxWidth()) {
            Text("Repeat across $total seeds")
        }
    }
}

@Composable
internal fun DifferenceLines(label: String, summary: DifferenceSummary, seeds: Int, unit: String) {
    Column {
        Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
        Text(
            "Higher in ${summary.higher}, same in ${summary.equal}, lower in ${summary.lower} of $seeds seeds",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "Median ${signedMedian(summary.median)}$unit, range ${signed(summary.min)} to ${signed(summary.max)}$unit",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun SummaryRow(label: String, baseline: String, removal: String, difference: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.SemiBold else FontWeight.Normal
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        listOf(label, baseline, removal, difference).forEachIndexed { index, value ->
            Text(
                value,
                Modifier.weight(if (index == 0) 1.3f else 1f),
                fontWeight = if (index == 0) FontWeight.SemiBold else weight,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

internal fun grassText(tiles: Int) = "${percentText(tiles)} ($tiles tiles)"

internal fun percentText(tiles: Int): String {
    val tenths = tiles * 1000 / MeadowRules.TILES
    return if (tenths % 10 == 0) "${tenths / 10}%" else "${tenths / 10}.${tenths % 10}%"
}

internal fun signed(value: Int) = if (value > 0) "+$value" else if (value < 0) "−${-value}" else "0"

internal fun signedMedian(value: Double): String {
    val magnitude = abs(value)
    val text = if (magnitude % 1.0 == 0.0) "${magnitude.toInt()}" else "$magnitude"
    return if (value > 0) "+$text" else if (value < 0) "−$text" else "0"
}
