package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Fallen
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldConfig
import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.forkMeadow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnimationAuditTest {
    @Test
    fun fastContinuousTravelStillAdvancesTheStrideForEverySpecies() {
        for (species in SpeciesCatalog.all) {
            val painter = AnimalPainter()
            val first = pose(species.id, gait = 2f)
            val before = painter.motionOf(first, 0f).phase
            val moved = pose(species.id, x = 2f, gait = 2f)
            val after = painter.motionOf(moved, 1f / 30f)
            assertTrue(after.phase > before, "${species.id}: fast continuous movement froze the stride")
            assertTrue(after.phase - before <= 1f, "${species.id}: stride jumped instead of respecting cadence")
            assertFinite(after)
        }
    }

    @Test
    fun stoppingDisplacementSettlesLocomotionEvenWhenTheLastTickWasRunning() {
        for (species in SpeciesCatalog.all) {
            val painter = AnimalPainter()
            repeat(61) { frame -> painter.motionOf(pose(species.id, x = frame * 0.02f, gait = 2f), frame / 60f) }
            val phase = painter.motionOf(pose(species.id, x = 1.2f, gait = 2f), 1f).phase
            var stopped = painter.motionOf(pose(species.id, x = 1.2f, gait = 2f), 1f)
            repeat(120) { frame ->
                stopped = painter.motionOf(pose(species.id, x = 1.2f, gait = 2f), 1f + (frame + 1) / 60f)
            }
            assertEquals(phase, stopped.phase, "${species.id}: a stopped animal kept stepping")
            assertTrue(stopped.gait < 0.001f, "${species.id}: a stopped animal retained its running gait")
        }
    }

    @Test
    fun aFallenAnimalCannotKeepItsLivingStrideOrClockDrivenPosture() {
        for (species in SpeciesCatalog.all) {
            val painter = AnimalPainter()
            painter.motionOf(pose(species.id, gait = 2f, headDown = 1f, rest = 1f, crouch = 1f), 0f)
            painter.motionOf(pose(species.id, x = 0.2f, gait = 2f, headDown = 1f, rest = 1f, crouch = 1f), 0.1f)
            val dead = pose(species.id, x = 0.2f, alive = false)
            val initial = painter.motionOf(dead, 0.2f)
            assertEquals(0f, initial.gait, species.id)
            val frozen = renderState(initial)
            for (time in listOf(0.3f, 0.5f, 1f, 3f)) {
                assertEquals(frozen, renderState(painter.motionOf(dead, time)), species.id)
            }
        }
    }

    @Test
    fun nativeWorldDeathKeepsTheLastLivingOrientationAndPostureForEverySpecies() {
        for (species in SpeciesCatalog.all) {
            val world = EcoEngine.create(WorldConfig("Death transition", species.nativeTo.firstOrNull()
                ?: SpeciesCatalog.TEMPERATE, 11, listOf(species.id to 1)))
            val animal = world.animals.single()
            animal.prevX = animal.x - 600
            animal.prevZ = animal.z
            animal.activity = Activity.Stalking
            val content = WorldSceneContent(View(world))
            val painter = AnimalPainter()
            val living = painter.motionOf(content.poseOf(world, animal, 1f), 0f)
            val frozen = listOf(living.yaw, living.headDown, living.rest, living.crouch, living.alert, living.phase)
            val fallen = Fallen(animal.id, species, animal.x, animal.z,
                animal.growthPermille(world.day), Fate.OldAge, world.tick)
            world.tick++
            val dead = painter.motionOf(content.fallenPoseOf(world, fallen, 0f), 0.1f)
            assertEquals(frozen, listOf(dead.yaw, dead.headDown, dead.rest, dead.crouch, dead.alert, dead.phase),
                "${species.id}: falling replaced the last living pose")
            assertEquals(0f, dead.gait)
        }
    }

    @Test
    fun turningAcrossTheAngleWrapIsBoundedAndAllTransitionsStayFinite() {
        for (species in SpeciesCatalog.all) {
            val painter = AnimalPainter()
            var time = 0f
            var state = painter.motionOf(pose(species.id, heading = PI.toFloat() - 0.02f), time)
            var yaw = state.yaw
            repeat(240) { frame ->
                time += 1f / 60f
                val heading = if (frame < 30) -PI.toFloat() + 0.02f else frame * 0.04f
                state = painter.motionOf(pose(species.id, x = frame * 0.01f, heading = heading,
                    gait = if (frame % 3 == 0) 2f else 1f, headDown = (frame % 2).toFloat(),
                    rest = if (frame > 180) 1f else 0f, crouch = if (frame < 60) 1f else 0f), time)
                assertTrue(abs(state.yaw - yaw) <= 5f / 60f + 0.0001f, species.id)
                assertFinite(state)
                yaw = state.yaw
            }
        }
    }

    @Test
    fun everyBehaviorMapsToFiniteSpeciesPosesWithoutChangingTheWorld() {
        for (species in SpeciesCatalog.all) {
            val world = EcoEngine.create(WorldConfig("Animation mapping", species.nativeTo.firstOrNull()
                ?: SpeciesCatalog.TEMPERATE, 11, listOf(species.id to 1)))
            val animal = world.animals.single()
            val content = WorldSceneContent(View(world))
            for (activity in Activity.entries) {
                animal.activity = activity
                animal.prevX = animal.x - if (activity in movingActivities) 600 else 0
                animal.prevZ = animal.z
                val before = world.stateHash()
                val poses = listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { content.poseOf(world, animal, it) }
                for (mapped in poses) {
                    assertTrue(listOf(mapped.x, mapped.y, mapped.z, mapped.headingX, mapped.headingZ, mapped.gait,
                        mapped.headDown, mapped.rest, mapped.crouch, mapped.alert, mapped.scale).all { it.isFinite() })
                    assertTrue(mapped.scale > 0f)
                    when (activity) {
                        Activity.Charging, Activity.Fleeing -> assertEquals(2f, mapped.gait)
                        Activity.Grazing, Activity.Drinking, Activity.Feeding -> assertEquals(1f, mapped.headDown)
                        Activity.Browsing -> assertEquals(-0.2f, mapped.headDown)
                        Activity.Stalking -> assertEquals(1f, mapped.crouch)
                        else -> Unit
                    }
                }
                assertEquals(before, world.stateHash(), "${species.id} $activity")
            }
        }
    }

    @Test
    fun legacyBirthAndDeathPosesRemainFiniteAndTheDeadStopWalking() {
        val run = forkMeadow(42, 28, 98)
        var births = 0
        var deaths = 0
        for (day in 29..60) {
            val from = run.snapshot(Branch.Baseline, day - 1)
            val to = run.snapshot(Branch.Baseline, day)
            for (fraction in listOf(0f, 0.3f, 0.65f, 0.7f, 0.85f, 1f)) {
                for (mapped in AnimalMotion.poses(from, to, fraction)) {
                    assertTrue(listOf(mapped.x, mapped.y, mapped.z, mapped.gait, mapped.headDown,
                        mapped.scale, mapped.alpha, mapped.fallen).all { it.isFinite() })
                    assertTrue(mapped.scale > 0f && mapped.alpha in 0f..1f && mapped.fallen in 0f..1f)
                    if (!mapped.alive) {
                        assertEquals(0f, mapped.gait, "Dead animal ${mapped.key} is still walking at $fraction")
                        assertEquals(0f, mapped.headDown)
                        deaths++
                    }
                    if (mapped.key in to.activity.born) births++
                }
            }
        }
        assertTrue(births > 0 && deaths > 0)
    }

    private fun pose(species: String, x: Float = 0f, gait: Float = 0f, headDown: Float = 0f,
        rest: Float = 0f, crouch: Float = 0f, heading: Float = 0f, alive: Boolean = true) =
        AnimalPose(species, AnimalModels.forSpecies(species), SpeciesCatalog.get(species).index,
            x, 0f, 0f, sin(heading), cos(heading), gait, headDown, rest, crouch, alive = alive)

    private fun renderState(state: AnimalPainter.Motion) =
        listOf(state.yaw, state.headDown, state.rest, state.crouch, state.alert, state.gait, state.phase)

    private fun assertFinite(state: AnimalPainter.Motion) {
        assertTrue(renderState(state).all { it.isFinite() })
        assertTrue(state.gait in 0f..2f && state.rest in 0f..1f && state.crouch in 0f..1f)
    }

    private class View(override val world: World) : WorldView {
        override val tickFraction = 1f
        override val selectedId: Int? = null
        override fun advance(seconds: Float) = Unit
        override fun select(id: Int?) = Unit
    }

    private companion object {
        val movingActivities = setOf(Activity.Exploring, Activity.FollowingHerd, Activity.SeekingWater,
            Activity.SearchingFood, Activity.Stalking, Activity.Charging, Activity.Fleeing)
    }
}
