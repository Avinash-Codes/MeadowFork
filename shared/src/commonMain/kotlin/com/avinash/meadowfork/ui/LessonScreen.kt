package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.ForkRun
import com.avinash.meadowfork.scene.MeadowScene
import com.avinash.meadowfork.scene.OrbitCamera
import kotlinx.coroutines.launch

private const val SELECTED_DISTANCE = 10f

@Composable
fun LessonScreen(onBack: () -> Unit) {
    val reducedMotion = prefersReducedMotion()
    val largeText = LocalDensity.current.fontScale > 1.15f
    val lesson = remember { LessonState(reducedMotion = reducedMotion) }
    val camera = remember { OrbitCamera() }
    val scope = rememberCoroutineScope()
    var showRules by remember { mutableStateOf(false) }
    var headerHeight by remember { mutableIntStateOf(0) }
    var panelHeight by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { lesson.playing = false }
    LaunchedEffect(lesson.selectedAnimal) {
        if (lesson.selectedAnimal != null) camera.zoomTowards(SELECTED_DISTANCE)
    }

    Box(Modifier.fillMaxSize()) {
        val world = lesson.snapshot(lesson.branch).world
        if (largeText) {
            Column(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeaderBar(lesson, onBack = onBack, onResetView = camera::reset, onRules = { showRules = true })
                PopulationCards(lesson)
                MeadowScene(
                    source = lesson,
                    camera = camera,
                    description = "${if (lesson.run == null) "Meadow" else lesson.branch.label} on day ${lesson.day}: " +
                        "${world.sheep.size} sheep, ${world.wolves.size} wolves, ${grassText(world.readyGrass)} ready grass",
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    reducedMotion = reducedMotion,
                    allowOneFingerOrbit = false,
                )
                lesson.selectedAnimal?.let { id ->
                    InspectorCard(lesson.inspect(id)) {
                        lesson.selectAnimal(null)
                        camera.reset()
                    }
                }
                ExperimentPanel(lesson, onFork = { scope.launch { lesson.fork() } },
                    onForkAgain = { scope.launch { lesson.forkAgain() } })
            }
        } else {
            MeadowScene(
                source = lesson,
                camera = camera,
                description = "${if (lesson.run == null) "Meadow" else lesson.branch.label} on day ${lesson.day}: " +
                    "${world.sheep.size} sheep, ${world.wolves.size} wolves, ${grassText(world.readyGrass)} ready grass",
                modifier = Modifier.fillMaxSize(),
                insetTop = headerHeight.toFloat(),
                insetBottom = panelHeight.toFloat(),
                reducedMotion = reducedMotion,
            )
            Column(
                Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height }.statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeaderBar(lesson, onBack = onBack, onResetView = camera::reset, onRules = { showRules = true })
                PopulationCards(lesson)
            }
            lesson.selectedAnimal?.let { id ->
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = with(LocalDensity.current) { panelHeight.toDp() } + 8.dp,
                        ),
                ) {
                    InspectorCard(lesson.inspect(id)) {
                        lesson.selectAnimal(null)
                        camera.reset()
                    }
                }
            }
            ExperimentPanel(
                lesson = lesson,
                onFork = { scope.launch { lesson.fork() } },
                onForkAgain = { scope.launch { lesson.forkAgain() } },
                modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { panelHeight = it.height },
            )
        }
    }

    val run = lesson.run
    if (lesson.showResults && run != null) {
        ResultsSheet(lesson, run, onRepeat = { lesson.repeatAcrossSeeds(scope) })
    }
    if (showRules) {
        AlertDialog(
            onDismissRequest = { showRules = false },
            confirmButton = { TextButton(onClick = { showRules = false }) { Text("Close") } },
            title = { Text("Meadow rules") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { MeadowRulesList() } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultsSheet(lesson: LessonState, run: ForkRun, onRepeat: () -> Unit) {
    ModalBottomSheet(onDismissRequest = { lesson.showResults = false }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Summary(lesson = lesson, run = run, onGrassEvidence = lesson::showGrassEvidence, onRepeat = onRepeat)
            Charts(lesson, run)
            Text(
                "Switch between ${Branch.Baseline.label} and ${Branch.Comparison.label} below the meadow to compare " +
                    "the same day in both futures. Results describe this teaching model, not a real meadow.",
            )
        }
    }
}
