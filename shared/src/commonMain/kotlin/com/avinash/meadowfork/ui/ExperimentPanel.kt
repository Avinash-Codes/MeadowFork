package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.ForkRun
import kotlin.math.roundToInt

@Composable
fun ExperimentPanel(lesson: LessonState, onFork: () -> Unit, onForkAgain: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 8.dp,
    ) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val run = lesson.run
            if (run == null) PredictionStep(lesson, onFork) else ComparisonControls(lesson, run, onForkAgain)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PredictionStep(lesson: LessonState, onFork: () -> Unit) {
    val largeText = LocalDensity.current.fontScale > 1.15f
    Text(
        "If we remove the wolves, what happens to the sheep and the grass by day ${lesson.endDay}?",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
    )
    PredictionRow("Sheep", lesson.sheepPrediction, Trend::sheepLabel, onSelect = lesson::predictSheep)
    PredictionRow("Ready grass", lesson.grassPrediction, Trend::grassLabel, onSelect = lesson::predictGrass)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = lesson::replayFromStart) { Text("Replay") }
        Button(onClick = onFork, enabled = lesson.canFork,
            modifier = if (largeText) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
            Text(
                when {
                    lesson.forking -> "Copying the meadow…"
                    lesson.canFork -> "Remove wolves in a copy"
                    else -> "Predict both first"
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComparisonControls(lesson: LessonState, run: ForkRun, onForkAgain: () -> Unit) {
    val largeText = LocalDensity.current.fontScale > 1.15f
    if (largeText) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Branch.entries.forEach { branch ->
                FilterChip(selected = lesson.branch == branch, onClick = { lesson.branch = branch },
                    label = { Text(branch.label) })
            }
        }
    } else {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Branch.entries.forEachIndexed { index, branch ->
                SegmentedButton(
                    selected = lesson.branch == branch,
                    onClick = { lesson.branch = branch },
                    shape = SegmentedButtonDefaults.itemShape(index, Branch.entries.size),
                ) {
                    Text(branch.label)
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = { lesson.step(-1) },
            enabled = lesson.day > run.forkDay,
            modifier = Modifier.semantics { contentDescription = "Previous day" },
        ) {
            Text("◀")
        }
        Slider(
            value = lesson.day.toFloat(),
            onValueChange = { lesson.scrub(it.roundToInt()) },
            valueRange = run.forkDay.toFloat()..run.endDay.toFloat(),
            modifier = Modifier.weight(1f).semantics {
                contentDescription = "Simulation day"
                stateDescription = "Day ${lesson.day} of ${run.endDay}"
            },
        )
        TextButton(
            onClick = { lesson.step(1) },
            enabled = lesson.day < run.endDay,
            modifier = Modifier.semantics { contentDescription = "Next day" },
        ) {
            Text("▶")
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Day ${lesson.day} · week ${(lesson.day - run.forkDay) / 7} of 10",
            style = MaterialTheme.typography.labelLarge,
            modifier = if (largeText) Modifier.fillMaxWidth() else Modifier.weight(1f),
        )
        TextButton(onClick = onForkAgain, enabled = lesson.canForkAgain) {
            Text(if (lesson.forking) "Copying…" else "Fork here")
        }
        TextButton(onClick = lesson::startOver) { Text("Restart") }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = lesson::togglePlaying, modifier = if (largeText) Modifier else Modifier.weight(1f)) {
            Text(
                when {
                    lesson.playing -> "Pause"
                    lesson.day == lesson.forkDay && !lesson.reachedEnd -> "Run 10 weeks"
                    lesson.day == lesson.endDay -> "Replay"
                    else -> "Play"
                },
                maxLines = if (largeText) Int.MAX_VALUE else 1,
            )
        }
        FilledTonalButton(
            onClick = {
                val next = (PLAYBACK_SPEEDS.indexOf(lesson.speed) + 1) % PLAYBACK_SPEEDS.size
                lesson.speed = PLAYBACK_SPEEDS[next]
            },
            modifier = Modifier.semantics { contentDescription = "Speed ${lesson.speed.toInt()} days per second" },
        ) {
            Text("${lesson.speed.toInt()}×")
        }
        OutlinedButton(onClick = lesson::skipToResults) {
            Text("Results", maxLines = if (largeText) Int.MAX_VALUE else 1)
        }
    }
}
