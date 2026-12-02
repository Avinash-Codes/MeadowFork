package com.avinash.meadowfork.scene

import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.forkMeadow
import com.avinash.meadowfork.simulation.AnimalId
import com.avinash.meadowfork.simulation.Snapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SceneAccessibilityTest {
    @Test
    fun lessonInspectionCyclesOnlyVisibleLivingAnimalsAndReportsSnapshotContext() {
        val run = forkMeadow(42, 28, 49)
        val from = run.snapshot(Branch.Baseline, 48)
        val to = run.snapshot(Branch.Baseline, 49)
        val source = Source(from to to, 48.85f)
        val content = LessonSceneContent(source)
        val expected = AnimalMotion.poses(from, to, 0.85f)
            .filter { it.alive && it.alpha > 0.5f }.map { it.key as AnimalId }.distinct().sorted()
        assertTrue(expected.isNotEmpty())
        assertTrue(content.canInspectAnimals)
        for (id in expected) {
            assertTrue(content.inspectNextAnimal())
            assertEquals(id, source.selectedAnimal)
            assertEquals(id, content.selectedKey)
            assertTrue(content.inspectedAnimalDescription.contains("snapshot"))
            assertTrue(content.inspectedAnimalDescription.contains("Energy"))
        }
        assertTrue(content.inspectNextAnimal())
        assertEquals(expected.first(), source.selectedAnimal)
        assertTrue(content.inspectPreviousAnimal())
        assertEquals(expected.last(), source.selectedAnimal)
        content.select(null)
        assertEquals(null, source.selectedAnimal)
    }

    @Test
    fun emptyLessonHasNoInspectionActionOrFabricatedAnimalDetails() {
        val content = LessonSceneContent(Source(null, 0f))
        assertFalse(content.canInspectAnimals)
        assertFalse(content.inspectNextAnimal())
        assertFalse(content.inspectPreviousAnimal())
        assertTrue(content.inspectedAnimalDescription.contains("No living animals"))
        assertEquals(null, content.selectedKey)
    }

    private class Source(
        private val snapshots: Pair<Snapshot, Snapshot?>?,
        override val playhead: Float,
    ) : SceneSource {
        override var selectedAnimal: AnimalId? = null
        override fun visibleDays() = snapshots
        override fun advance(seconds: Float) = Unit
        override fun selectAnimal(id: AnimalId?) { selectedAnimal = id }
    }
}
