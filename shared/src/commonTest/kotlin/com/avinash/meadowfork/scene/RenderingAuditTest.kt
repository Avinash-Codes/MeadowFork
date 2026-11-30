package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Environments
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldConfig
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RenderingAuditTest {
    @Test
    fun sprintInterpolationTakesPrecedenceOverResolvedStrikePosture() {
        for (rules in 1..Eco.RULES) {
            for ((predatorId, preyId) in listOf("lion" to "zebra", "wolf" to "deer", "fox" to "rabbit")) {
                val outcomes = mutableSetOf<Activity>()
                for (seed in 1L..20L) {
                    val world = EcoEngine.create(
                        WorldConfig("Sprint pose", SpeciesCatalog.SAVANNA, seed,
                            listOf(predatorId to 1, preyId to 1), rules = rules),
                    )
                    world.tick = 22
                    world.meanTemperature = 250
                    val hunter = world.animals.first { it.species.id == predatorId }
                    val prey = world.animals.first { it.species.id == preyId }
                    val reach = hunter.species.hunting!!.chargeDistance
                    val (x, z) = (4000..17000 step 1000).flatMap { x ->
                        (4000..20000 step 1000).map { x to it }
                    }.first { (x, z) ->
                        world.map.waterBodies.all {
                            val dx = (it.x - x).toDouble()
                            val dz = (it.z - z).toDouble()
                            sqrt(dx * dx + dz * dz) > it.radius + 3500
                        }
                    }
                    hunter.x = x
                    hunter.z = z
                    prey.x = x + reach
                    prey.z = z
                    hunter.targetId = prey.id
                    hunter.activity = Activity.Stalking
                    hunter.energy = hunter.species.maxEnergy / 4
                    hunter.hydration = hunter.species.maxHydration
                    EcoEngine.step(world)
                    val outcome = hunter.activity
                    assertTrue(outcome == Activity.Resting || outcome == Activity.Feeding)
                    outcomes += outcome
                    assertTrue(hunter.sprinted)
                    assertTrue(world.copy().find(hunter.id)!!.sprinted)
                    val content = WorldSceneContent(AuditView(world))
                    val before = world.stateHash()
                    for (fraction in listOf(0f, 0.5f, 1f)) {
                        val pose = content.poseOf(world, hunter, fraction)
                        val context = "$predatorId rules $rules seed $seed $outcome fraction $fraction"
                        assertEquals(2f, pose.gait, context)
                        assertEquals(0f, pose.rest, context)
                        assertEquals(0f, pose.headDown, context)
                        assertEquals(0f, pose.crouch, context)
                    }
                    assertEquals(before, world.stateHash(), "Pose selection must not mutate ecology")
                    assertEquals(outcome, hunter.activity)
                    assertTrue(hunter.sprinted)

                    EcoEngine.step(world)
                    assertEquals(hunter.prevX, hunter.x)
                    assertEquals(hunter.prevZ, hunter.z)
                    assertTrue(!hunter.sprinted)
                    assertEquals(outcome, hunter.activity)
                    val stationary = content.poseOf(world, hunter, 1f)
                    assertEquals(0f, stationary.gait)
                    assertEquals(if (outcome == Activity.Resting) 1f else 0f, stationary.rest)
                    assertEquals(if (outcome == Activity.Feeding) 1f else 0f, stationary.headDown)
                    assertEquals(if (outcome == Activity.Feeding) 0.6f else 0f, stationary.crouch)
                }
                assertEquals(setOf(Activity.Resting, Activity.Feeding), outcomes, "$predatorId rules $rules")
            }
        }
    }

    @Test
    fun previewCamerasKeepAllModelVerticesBeyondTheNearPlaneThroughoutAnOrbit() {
        for (species in SpeciesCatalog.all) {
            for (male in listOf(false, true)) {
                val model = AnimalModels.forSpecies(species.id, male)
                val camera = modelPreviewCamera(model)
                for (heading in 0 until 36) {
                    camera.yaw = heading * PI.toFloat() / 18f
                    val frame = camera.frame(84f, 84f)
                    for (part in model.parts) {
                        val positions = part.mesh.positions
                        for (offset in positions.indices step 3) {
                            val depth = frame.depth(positions[offset], positions[offset + 1], positions[offset + 2])
                            assertTrue(
                                depth >= SceneRenderer.NEAR,
                                "${species.id} ${part.kind} at heading $heading clips at depth $depth " +
                                    "(near plane ${SceneRenderer.NEAR})",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun everySpeciesAndSexVariantHasFiniteCompleteGeometry() {
        val requiredParts = setOf(
            PartKind.Body, PartKind.Head, PartKind.FrontLeftLeg, PartKind.FrontRightLeg,
            PartKind.BackLeftLeg, PartKind.BackRightLeg,
        )
        val models = SpeciesCatalog.all.flatMap { species ->
            listOf(AnimalModels.forSpecies(species.id, true), AnimalModels.forSpecies(species.id, false))
        }.distinct()
        assertEquals(11, models.size, "Nine species plus lioness and hind")
        for (model in models) {
            assertTrue(model.centerHeight > 0f && model.legHeight > 0f && model.shadowRadius > 0f)
            assertTrue(model.parts.map { it.kind }.containsAll(requiredParts))
            for (part in model.parts) {
                val mesh = part.mesh
                assertTrue(mesh.triangleCount > 0, "Empty ${part.kind}")
                assertEquals(0, mesh.positions.size % 9)
                assertEquals(mesh.positions.size / 3, mesh.colors.size)
                assertTrue(mesh.positions.all { it.isFinite() }, "Nonfinite ${part.kind}")
                assertTrue(part.pivotY.isFinite() && part.pivotZ.isFinite())
                assertTrue(mesh.colors.all { it ushr 24 == 255 })
            }
        }
    }

    @Test
    fun eachModelRetainsVisibleFacesFromEightCameraHeadings() {
        val renderer = SceneRenderer()
        val painter = AnimalPainter()
        for (species in SpeciesCatalog.all) {
            val model = AnimalModels.forSpecies(species.id)
            val camera = OrbitCamera(homeDistance = 4f, homeTarget = Vec3(0f, model.centerHeight, 0f))
            for (heading in 0 until 8) {
                camera.yaw = heading * PI.toFloat() / 4f
                renderer.begin(camera.frame(360f, 640f))
                painter.begin()
                painter.draw(
                    renderer,
                    AnimalPose(species.id, model, species.index, 0f, 0f, 0f, 0f, 1f, 0f, 0f),
                    time = heading / 60f,
                    selected = false,
                    camera = null,
                )
                assertTrue(renderer.objects.count > 0, "All faces culled: ${species.id}, heading $heading")
                val centre = FloatArray(3)
                assertTrue(renderer.project(0f, model.centerHeight, 0f, centre))
                assertTrue(centre.all { it.isFinite() })
            }
        }
    }

    @Test
    fun terrainTrianglesHaveValidIndicesAndUpwardWindingInBothBiomes() {
        for (environment in Environments.all) {
            val world = EcoEngine.create(WorldConfig("Terrain audit", environment.id, 17, emptyList()))
            val surface = WorldTerrain(world.map).also { it.recolor(world) }.surface
            assertTrue(surface.positions.all { it.isFinite() })
            for (offset in surface.indices.indices step 3) {
                val a = surface.indices[offset].toInt()
                val b = surface.indices[offset + 1].toInt()
                val c = surface.indices[offset + 2].toInt()
                assertTrue(a in 0 until surface.vertexCount)
                assertTrue(b in 0 until surface.vertexCount)
                assertTrue(c in 0 until surface.vertexCount)
                fun axis(vertex: Int, coordinate: Int) = surface.positions[vertex * 3 + coordinate]
                val normalY = (axis(b, 2) - axis(a, 2)) * (axis(c, 0) - axis(a, 0)) -
                    (axis(b, 0) - axis(a, 0)) * (axis(c, 2) - axis(a, 2))
                assertTrue(normalY > 0f, "Downward/degenerate terrain triangle at $offset")
            }
            for (vertex in 0 until surface.vertexCount) {
                val x = surface.positions[vertex * 3]
                val z = surface.positions[vertex * 3 + 2]
                assertEquals(WorldScenery.height(world.map, x, z), surface.positions[vertex * 3 + 1], 0.0001f)
            }
        }
    }

    @Test
    fun zeroAndMaximumPopulationScenesSubmitWithoutMutatingEcology() {
        val founders = SpeciesCatalog.all.mapIndexed { index, traits ->
            traits.id to if (index == SpeciesCatalog.all.lastIndex) 40 else 45
        }
        assertEquals(Eco.MAX_ANIMALS, founders.sumOf { it.second })
        for (environment in Environments.all) {
            for (population in listOf(emptyList(), founders)) {
                val world = EcoEngine.create(WorldConfig("Population audit", environment.id, 29, population))
                assertEquals(population.sumOf { it.second }, world.animals.size)
                val before = world.stateHash()
                val content = WorldSceneContent(AuditView(world))
                val renderer = SceneRenderer()
                val painter = AnimalPainter()
                val camera = OrbitCamera(homeDistance = 24f)
                repeat(3) { frame -> submit(content, renderer, painter, camera, frame / 60f) }
                assertTrue(renderer.surface != null)
                assertTrue(renderer.objects.count > 0, "No scene geometry submitted")
                assertEquals(before, world.stateHash(), "Rendering altered ecological state")
            }
        }
    }

    @Test
    fun extraCameraFramesDoNotChangeTheSubsequentEcologicalResult() {
        for (preset in Presets.all.take(2)) {
            val rendered = EcoEngine.create(preset.config)
            val control = EcoEngine.create(preset.config)
            val content = WorldSceneContent(AuditView(rendered))
            val renderer = SceneRenderer()
            val painter = AnimalPainter()
            val camera = OrbitCamera(homeDistance = 24f)
            repeat(48) { frame ->
                camera.orbit(0.17f, if (frame % 2 == 0) 0.02f else -0.02f)
                camera.zoom(if (frame % 2 == 0) 1.03f else 1f / 1.03f)
                submit(content, renderer, painter, camera, frame / 30f)
                EcoEngine.step(rendered)
                EcoEngine.step(control)
                assertEquals(control.stateHash(), rendered.stateHash(), "Frame $frame, ${preset.id}")
            }
        }
    }

    private fun submit(
        content: WorldSceneContent,
        renderer: SceneRenderer,
        painter: AnimalPainter,
        camera: OrbitCamera,
        seconds: Float,
    ) {
        renderer.begin(camera.frame(360f, 640f, 80f, 96f))
        painter.begin()
        content.draw(ScenePass(renderer, painter, camera, seconds))
    }

    private class AuditView(override val world: World) : WorldView {
        override val tickFraction = 1f
        override val selectedId: Int? = null
        override fun advance(seconds: Float) = Unit
        override fun select(id: Int?) = Unit
    }
}
