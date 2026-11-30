package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Presets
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

    @Test
    fun cameraPanStaysInsideBoundsAndTransitionsSettle() {
        val camera = OrbitCamera(homeDistance = 24f, homeTarget = Vec3(0f, 0f, 0f), bounds = 12f, minDistance = 5f)
        camera.frame(1000f, 2000f)
        repeat(200) { camera.pan(400f, -300f) }
        assertTrue(abs(camera.target.x) <= 12f && abs(camera.target.z) <= 12f)
        camera.flyTo(Vec3(3f, 0f, -2f), 8f, 0.5f)
        repeat(240) { camera.update(1f / 60f) }
        assertEquals(3f, camera.target.x, 0.05f)
        assertEquals(-2f, camera.target.z, 0.05f)
        assertEquals(8f, camera.distance, 0.06f)
        assertEquals(0.5f, camera.pitch, 0.01f)
        camera.orbit(2f, 0f)
        camera.reset()
        repeat(300) { camera.update(1f / 60f) }
        assertEquals(24f, camera.distance, 0.06f)
        assertEquals(OrbitCamera.DEFAULT_YAW, camera.yaw, 0.01f)
        camera.zoom(100f)
        assertEquals(5f, camera.distance)
    }

    @Test
    fun terrainSurfaceIsValidAndAnimalsStandOnIt() {
        val world = EcoEngine.create(Presets.all.first().config)
        val terrain = WorldTerrain(world.map)
        terrain.recolor(world)
        val surface = terrain.surface
        val vertices = surface.vertexCount
        assertTrue(surface.indices.all { it in 0 until vertices })
        assertEquals(0, surface.indices.size % 3)
        for (vertex in 0 until vertices step 7) {
            val x = surface.positions[vertex * 3]
            val z = surface.positions[vertex * 3 + 2]
            assertEquals(WorldScenery.height(world.map, x, z), surface.positions[vertex * 3 + 1], 1e-4f)
            assertEquals(0xFF, surface.colors[vertex] ushr 24)
        }
    }

    @Test
    fun terrainColourChangesSmoothlyBetweenNeighbours() {
        val world = EcoEngine.create(Presets.all.first().config)
        val surface = WorldTerrain(world.map).also { it.recolor(world) }.surface
        val columns = kotlin.math.sqrt(surface.vertexCount.toFloat()).toInt()
        var largest = 0
        for (row in 0 until columns) {
            for (column in 0 until columns - 1) {
                val a = surface.colors[row * columns + column]
                val b = surface.colors[row * columns + column + 1]
                for (shift in listOf(16, 8, 0)) {
                    largest = maxOf(largest, abs(((a shr shift) and 255) - ((b shr shift) and 255)))
                }
            }
        }
        assertTrue(largest < 90, "largest neighbour step $largest")
    }

    @Test
    fun aNewSpringForestIsNotDrawnUnderSnow() {
        val forest = Presets.all.first { it.id == "forest-classic" }.config
        assertEquals(0f, WorldScenery.snowAmount(EcoEngine.create(forest)))
        val winter = EcoEngine.create(forest.copy(startSeason = 3))
        EcoEngine.run(winter, 6 * 24)
        assertTrue(WorldScenery.snowAmount(winter) > 0f)
    }

    @Test
    fun overlappingAnimalsAreDrawnApartWithinABoundAndTheWorldIsUntouched() {
        val world = EcoEngine.create(Presets.all.first().config)
        val content = WorldSceneContent(object : WorldView {
            override val world = world
            override val tickFraction = 0f
            override val selectedId: Int? = null
            override fun advance(seconds: Float) = Unit
            override fun select(id: Int?) = Unit
        })
        val before = world.stateHash()
        val zebra = AnimalModels.forSpecies("zebra")
        val stack = List(4) { index ->
            AnimalPose(index, zebra, index, 1f, 0f, 1f, 0f, 0f, 0f, 0f, scale = WorldSceneContent.ANIMAL_SCALE)
        }
        var drawn = stack
        repeat(120) { drawn = content.spread(world, stack, 1f / 60f) }
        for (pose in drawn) {
            val dx = pose.x - 1f
            val dz = pose.z - 1f
            assertTrue(kotlin.math.sqrt(dx * dx + dz * dz) <= 0.8001f)
        }
        val closest = drawn.indices.flatMap { a -> drawn.indices.filter { it > a }.map { a to it } }.minOf { (a, b) ->
            val dx = drawn[a].x - drawn[b].x
            val dz = drawn[a].z - drawn[b].z
            kotlin.math.sqrt(dx * dx + dz * dz)
        }
        assertTrue(closest > 0.3f, "closest $closest")
        assertEquals(before, world.stateHash())
    }

    @Test
    fun grazersReachTheGrassAndEachSpeciesRestsInItsOwnWay() {
        for (id in listOf("zebra", "gazelle", "deer", "sheep", "rabbit")) {
            val model = AnimalModels.forSpecies(id)
            val head = model.parts.first { it.kind == PartKind.Head }
            val c = kotlin.math.cos(model.headPitch)
            val s = kotlin.math.sin(model.headPitch)
            var lowest = Float.MAX_VALUE
            val p = head.mesh.positions
            for (i in p.indices step 3) {
                lowest = minOf(lowest, head.pivotY + c * (p[i + 1] - head.pivotY) - s * (p[i + 2] - head.pivotZ))
            }
            assertTrue(lowest < 0.22f, "$id head stops at $lowest")
        }
        val styles = listOf("lion", "wolf", "fox", "zebra", "elephant", "gazelle", "deer", "sheep", "rabbit")
            .associateWith { AnimalModels.forSpecies(it).rest }
        assertEquals(RestStyle.Sphinx, styles["lion"])
        assertEquals(RestStyle.Sphinx, styles["wolf"])
        assertEquals(RestStyle.Sphinx, styles["fox"])
        assertEquals(RestStyle.Stand, styles["zebra"])
        assertEquals(RestStyle.Stand, styles["elephant"])
        for (id in listOf("gazelle", "deer", "sheep", "rabbit")) assertEquals(RestStyle.Lie, styles[id])
    }
}
