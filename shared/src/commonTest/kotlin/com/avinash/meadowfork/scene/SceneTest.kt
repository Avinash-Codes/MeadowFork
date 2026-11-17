package com.avinash.meadowfork.scene

import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.experiment.forkMeadow
import com.avinash.meadowfork.simulation.Animal
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SceneTest {

    private val run = forkMeadow(seed = 42, forkDay = 28, endDay = 98)

    @Test
    fun wholeDaysShowEveryAnimalOnItsSimulatedTile() {
        for (day in listOf(28, 49, 98)) {
            val snapshot = run.snapshot(Branch.Baseline, day)
            val animals = snapshot.world.sheep + snapshot.world.wolves
            val poses = AnimalMotion.poses(snapshot, null, 0.7f)
            assertEquals<List<Any>>(animals.map(Animal::id), poses.map { it.key })
            for ((animal, pose) in animals.zip(poses)) {
                assertEquals(AnimalMotion.worldX(animal.tile, animal.id), pose.x)
                assertEquals(AnimalMotion.worldZ(animal.tile, animal.id), pose.z)
                assertTrue(abs(pose.x - MeadowSpace.tileX(animal.tile)) < 0.5f)
                assertTrue(abs(pose.z - MeadowSpace.tileZ(animal.tile)) < 0.5f)
            }
        }
    }

    @Test
    fun transitionEndsOnTomorrowsTilesAndFadesTheDead() {
        val from = run.snapshot(Branch.Baseline, 48)
        val to = run.snapshot(Branch.Baseline, 49)
        val poses = AnimalMotion.poses(from, to, 1f).associateBy { it.key }
        for (animal in to.world.sheep + to.world.wolves) {
            val pose = poses.getValue(animal.id)
            assertEquals(AnimalMotion.worldX(animal.tile, animal.id), pose.x, 1e-4f)
            assertEquals(AnimalMotion.worldZ(animal.tile, animal.id), pose.z, 1e-4f)
        }
        for (dead in to.activity.deaths.keys) {
            assertEquals(0f, poses.getValue(dead).alpha)
        }
        val start = AnimalMotion.poses(from, to, 0f).map { it.key }.toSet()
        assertTrue(to.activity.born.none { it in start })
    }

    @Test
    fun cameraCentresTargetInVisibleAreaAndRespectsLimits() {
        val camera = OrbitCamera()
        val frame = camera.frame(1000f, 2000f, insetTop = 300f, insetBottom = 700f)
        val target = camera.target
        val depth = frame.depth(target.x, target.y, target.z)
        assertTrue(abs(frame.screenX(target.x, target.y, target.z, depth) - 500f) < 0.5f)
        assertTrue(abs(frame.screenY(target.x, target.y, target.z, depth) - 800f) < 0.5f)
        camera.orbit(0f, 10f)
        assertEquals(OrbitCamera.MAX_PITCH, camera.pitch)
        camera.zoom(100f)
        assertEquals(OrbitCamera.MIN_DISTANCE, camera.distance)
    }

    @Test
    fun meshBuilderFacesPointOutward() {
        val mesh = MeshBuilder().apply { blob(Vec3(1f, 2f, 3f), Vec3(1f, 1f, 1f), opaque(0xFFFFFF)) }.build()
        val center = Vec3(1f, 2f, 3f)
        for (triangle in 0 until mesh.triangleCount) {
            val p = mesh.positions
            val o = triangle * 9
            val a = Vec3(p[o], p[o + 1], p[o + 2])
            val b = Vec3(p[o + 3], p[o + 4], p[o + 5])
            val c = Vec3(p[o + 6], p[o + 7], p[o + 8])
            assertTrue(((b - a) cross (c - a)) dot (a - center) >= 0f)
        }
    }
}
