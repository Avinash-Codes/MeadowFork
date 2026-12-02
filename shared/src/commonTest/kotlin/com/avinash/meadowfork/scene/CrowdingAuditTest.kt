package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Fallen
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.World
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CrowdingAuditTest {
    @Test
    fun feasibleCoincidentZebrasClearWithoutAnEquilibriumOverlap() {
        val world = EcoEngine.create(Presets.all.first().config)
        val content = content(world)
        val anchors = listOf(pose(1, 0f, 0f), pose(2, 0f, 0f))
        var arranged = anchors
        repeat(120) { arranged = content.spread(world, anchors, 1f / 60f) }
        assertTrue(penetration(arranged) < 0.001f, "Residual ${penetration(arranged)}")
        bounded(world, anchors, arranged)
    }

    @Test
    fun waterholePresetsReduceMeasuredCrowdingAndClearReachableBlockers() {
        for (preset in Presets.all.take(3)) {
            val world = EcoEngine.create(preset.config)
            EcoEngine.run(world, 14 * Eco.HOURS_PER_DAY)
            val content = content(world)
            val before = (SaveCodec.encode(listOf(SaveCodec.capture(world, "Crowding"))) to world.stateHash())
            val positions = world.animals.map { listOf(it.id, it.x, it.z, it.prevX, it.prevZ) }
            val anchors = world.animals.map { content.poseOf(world, it, 1f) }
            var arranged = anchors
            repeat(120) { arranged = content.spread(world, anchors, 1f / 60f) }
            val raw = penetration(anchors)
            val packed = penetration(arranged)
            val blocked = blockerPenetration(world, arranged)
            println("CROWDING ${preset.id} n=${anchors.size} raw=$raw packed=$packed blockers=$blocked")
            assertTrue(packed < raw * 0.06f, "${preset.id}: $packed of $raw")
            assertTrue(blockerPenetration(world, arranged) < 0.001f, preset.id)
            bounded(world, anchors, arranged)
            assertEquals(positions, world.animals.map { listOf(it.id, it.x, it.z, it.prevX, it.prevZ) })
            assertEquals(before, (SaveCodec.encode(listOf(SaveCodec.capture(world, "Crowding"))) to world.stateHash()))
        }
    }

    @Test
    fun isolatedSceneryAndShorelineAreClearedWithinTheCosmeticBound() {
        val world = EcoEngine.create(Presets.all.first().config)
        val blockers = blockers(world)
        val sceneryCount = WorldScenery.buildProps(world).obstacles.size / 3
        for (range in listOf(0 until sceneryCount, sceneryCount until blockers.size / 3)) {
            var found = false
            for (obstacle in range) {
                for (heading in 0 until 16) {
                    val angle = heading * 0.392699f
                    val radius = blockers[obstacle * 3 + 2] + reach(pose(1, 0f, 0f)) * 0.6f - 0.15f
                    val anchor = pose(1, blockers[obstacle * 3] + cos(angle) * radius,
                        blockers[obstacle * 3 + 1] + sin(angle) * radius)
                    if (abs(anchor.x) > 11f || abs(anchor.z) > 11f) continue
                    if (blockerPenetration(world, listOf(anchor)) > 0.151f) continue
                    val arranged = content(world).spread(world, listOf(anchor), 0f)
                    assertTrue(blockerPenetration(world, arranged) < 0.001f)
                    bounded(world, listOf(anchor), arranged)
                    found = true
                    break
                }
                if (found) break
            }
            assertTrue(found, "Need a reachable isolated obstacle for $range")
        }
    }

    @Test
    fun denseInfeasibleGroupsStayFiniteBoundedAndKeepEveryAnimalIdentity() {
        val world = EcoEngine.create(Presets.all.first().config)
        val before = (SaveCodec.encode(listOf(SaveCodec.capture(world, "Crowding"))) to world.stateHash())
        val anchors = List(Eco.MAX_ANIMALS) { pose(it, 11.95f, 11.95f, "elephant") }
        val content = content(world)
        var arranged = content.spread(world, anchors, 0f)
        repeat(30) { arranged = content.spread(world, anchors, 1f / 60f) }
        bounded(world, anchors, arranged)
        assertEquals(anchors.map { it.key }, arranged.map { it.key })
        assertEquals(before, (SaveCodec.encode(listOf(SaveCodec.capture(world, "Crowding"))) to world.stateHash()))
        assertTrue(penetration(arranged) > 0f, "The displacement cap cannot fit 400 elephants at one point")
    }

    @Test
    fun pausedPackingAndInputReorderingCannotJitterTheLayout() {
        val world = EcoEngine.create(Presets.all.first().config)
        val anchors = List(8) { pose(it + 1, 0f, 0f, "rabbit") }
        val first = content(world).spread(world, anchors, 0f).associateBy { it.key }
        val content = content(world)
        var arranged = content.spread(world, anchors.reversed(), 0f)
        repeat(120) { arranged = content.spread(world, anchors.reversed(), 1f / 60f) }
        for (pose in arranged) {
            assertEquals(first.getValue(pose.key).x, pose.x)
            assertEquals(first.getValue(pose.key).z, pose.z)
        }
    }

    @Test
    fun interpolatedMotionUsesFinalTickPackingAndOffsetTransitionsAreBounded() {
        val world = EcoEngine.create(Presets.all.first().config)
        val content = content(world)
        val final = listOf(pose(1, 0f, 0f), pose(2, 0f, 0f))
        val early = final.map { it.at(it.x - 0.5f, it.y, it.z) }
        val first = content.spread(world, early, 0f, final)
        val last = content.spread(world, final, 0f, final)
        for (index in final.indices) {
            assertTrue(abs(last[index].x - first[index].x - 0.5f) < 0.00001f)
            assertEquals(first[index].z, last[index].z)
        }
        val separated = listOf(pose(1, -3f, 0f), pose(2, 3f, 0f))
        val moved = content.spread(world, separated, 1f / 60f)
        for (index in separated.indices) {
            val oldX = last[index].x - final[index].x
            val oldZ = last[index].z - final[index].z
            val newX = moved[index].x - separated[index].x
            val newZ = moved[index].z - separated[index].z
            assertTrue(distance(oldX - newX, oldZ - newZ) <= 2f / 60f + 0.00001f)
        }
    }

    @Test
    fun reusedIdsOnANewMapOrRewoundWorldDoNotKeepAnOldOffset() {
        val world = EcoEngine.create(Presets.all.first().config)
        world.tick = 12
        val content = content(world)
        val stacked = listOf(pose(1, 0f, 0f), pose(2, 0f, 0f))
        content.spread(world, stacked, 0f)
        val separated = listOf(pose(1, -3f, 0f), pose(2, 3f, 0f))
        world.tick = 0
        val rewound = content.spread(world, separated, 0f)
        val fresh = content(world).spread(world, separated, 0f)
        assertEquals(fresh.map { it.x to it.z }, rewound.map { it.x to it.z })
        content.spread(world, stacked, 0f)
        val other = EcoEngine.create(Presets.all[1].config)
        val changedMap = content.spread(other, separated, 0f)
        val otherFresh = content(other).spread(other, separated, 0f)
        assertEquals(otherFresh.map { it.x to it.z }, changedMap.map { it.x to it.z })
    }

    @Test
    fun fallenAnimalsKeepTheirLastLivingCosmeticOffsetThroughoutTheFade() {
        val world = EcoEngine.create(Presets.all.first().config.copy(founders = listOf("zebra" to 2)))
        world.tick = 10
        world.animals.forEach { it.x = 12000; it.z = 12000; it.prevX = it.x; it.prevZ = it.z }
        val content = content(world)
        val anchors = world.animals.map { content.poseOf(world, it, 1f) }
        val arranged = content.spread(world, anchors, 0f)
        val animal = world.animals.first()
        val lastLiving = arranged.first { it.key == animal.id }
        assertTrue(distance(lastLiving.x - anchors.first().x, lastLiving.z - anchors.first().z) > 0.1f)
        val fallen = Fallen(animal.id, animal.species, animal.x, animal.z,
            animal.growthPermille(world.day), Fate.OldAge, world.tick)
        world.fallen += fallen
        world.animals.clear()
        val before = world.stateHash()
        for (elapsed in 0..Eco.FALLEN_TICKS) {
            world.tick = fallen.tick + elapsed
            content.spread(world, emptyList(), 1f / 60f)
            val pose = content.fallenPoseOf(world, fallen, 1f)
            assertEquals(lastLiving.x, pose.x)
            assertEquals(lastLiving.z, pose.z)
            assertEquals(WorldScenery.height(world.map, pose.x, pose.z), pose.y)
            assertEquals(0f, pose.gait)
            assertTrue(!pose.alive)
            assertEquals(1f - elapsed.toFloat() / Eco.FALLEN_TICKS, pose.alpha)
            assertEquals(animal.x, fallen.x)
            assertEquals(animal.z, fallen.z)
        }
        world.tick = fallen.tick
        assertEquals(before, world.stateHash())
        world.fallen.clear()
        content.spread(world, emptyList(), 0f)
        val cleaned = content.fallenPoseOf(world, fallen, 1f)
        assertEquals(WorldScenery.toScene(fallen.x, world.map), cleaned.x)
        assertEquals(WorldScenery.toScene(fallen.z, world.map), cleaned.z)
    }

    @Test
    fun emptyWorldAndDifferentRenderRatesKeepStableFinitePlacement() {
        val world = EcoEngine.create(Presets.all.first().config)
        assertTrue(content(world).spread(world, emptyList(), Float.NaN).isEmpty())
        val stack = listOf(pose(1, 0f, 0f), pose(2, 0f, 0f))
        val separated = listOf(pose(1, -3f, 0f), pose(2, 3f, 0f))
        val runs = listOf(30, 60).map { rate ->
            val content = content(world)
            content.spread(world, stack, 0f)
            var drawn = separated
            repeat(rate * 2) { drawn = content.spread(world, separated, 1f / rate) }
            bounded(world, separated, drawn)
            drawn
        }
        for (index in separated.indices) {
            assertTrue(distance(runs[0][index].x - runs[1][index].x, runs[0][index].z - runs[1][index].z) < 0.001f)
        }
    }

    @Test
    fun accessibleInspectionCyclesLiveIdsAndReportsTheActualAnimalWithoutChangingEcology() {
        val world = EcoEngine.create(Presets.all.first().config)
        world.animals.reverse()
        val ids = world.animals.map { it.id }.sorted()
        var selected: Int? = null
        val content = WorldSceneContent(object : WorldView {
            override val world = world
            override val tickFraction = 1f
            override val selectedId: Int? get() = selected
            override fun advance(seconds: Float) = Unit
            override fun select(id: Int?) { selected = id }
        })
        val before = world.stateHash()
        assertTrue(content.canInspectAnimals)
        assertEquals("", content.inspectedAnimalDescription)
        assertTrue(content.inspectPreviousAnimal())
        assertEquals(ids.first(), selected)
        assertTrue(content.inspectPreviousAnimal())
        assertEquals(ids.last(), selected)
        assertTrue(content.inspectNextAnimal())
        assertEquals(ids.first(), selected)
        for (id in ids.drop(1)) {
            assertTrue(content.inspectNextAnimal())
            assertEquals(id, selected)
            val animal = world.find(id)!!
            val energy = animal.energy * 100 / animal.species.maxEnergy
            val water = animal.hydration * 100 / animal.species.maxHydration
            assertEquals(
                "${animal.species.name}. ${animal.activity.label}. Energy $energy percent. Water $water percent.",
                content.inspectedAnimalDescription,
            )
        }
        assertEquals(before, world.stateHash())
        world.animals.clear()
        assertTrue(!content.canInspectAnimals)
        assertTrue(!content.inspectNextAnimal())
        assertTrue(!content.inspectPreviousAnimal())
        assertEquals("", content.inspectedAnimalDescription)
    }

    private fun bounded(world: World, anchors: List<AnimalPose>, arranged: List<AnimalPose>) {
        assertEquals(anchors.size, arranged.size)
        for (index in anchors.indices) {
            val pose = arranged[index]
            assertTrue(pose.x.isFinite() && pose.y.isFinite() && pose.z.isFinite())
            assertTrue(distance(pose.x - anchors[index].x, pose.z - anchors[index].z) <= 0.80001f)
            assertTrue(abs(pose.x) <= world.map.size / 2f && abs(pose.z) <= world.map.size / 2f)
            assertEquals(WorldScenery.height(world.map, pose.x, pose.z), pose.y)
            assertEquals(anchors[index].key, pose.key)
            assertEquals(anchors[index].model, pose.model)
            assertEquals(anchors[index].scale, pose.scale)
            assertEquals(anchors[index].gait, pose.gait)
            assertEquals(anchors[index].headDown, pose.headDown)
            assertEquals(anchors[index].rest, pose.rest)
            assertEquals(anchors[index].crouch, pose.crouch)
            assertEquals(anchors[index].alert, pose.alert)
            assertEquals(anchors[index].fallen, pose.fallen)
            assertEquals(anchors[index].alive, pose.alive)
            assertEquals(anchors[index].alpha, pose.alpha)
            assertEquals(anchors[index].headingX, pose.headingX)
            assertEquals(anchors[index].headingZ, pose.headingZ)
        }
    }

    private fun penetration(poses: List<AnimalPose>): Float {
        var total = 0f
        for (a in poses.indices) for (b in a + 1 until poses.size) {
            val apart = distance(poses[a].x - poses[b].x, poses[a].z - poses[b].z)
            total += (reach(poses[a]) + reach(poses[b]) - apart).coerceAtLeast(0f)
        }
        return total
    }

    private fun blockers(world: World): FloatArray = WorldScenery.buildProps(world).obstacles +
        world.map.waterBodies.indices.flatMap {
            val body = world.map.waterBodies[it]
            listOf(
                WorldScenery.toScene(body.x, world.map),
                WorldScenery.toScene(body.z, world.map),
                world.waterRadius(it) / 1000f * 0.85f,
            )
        }.toFloatArray()

    private fun blockerPenetration(world: World, poses: List<AnimalPose>): Float {
        val blockers = blockers(world)
        var total = 0f
        for (pose in poses) for (o in 0 until blockers.size / 3) {
            if (blockers[o * 3 + 2] <= 0f) continue
            total += (blockers[o * 3 + 2] + reach(pose) * 0.6f -
                distance(pose.x - blockers[o * 3], pose.z - blockers[o * 3 + 1])).coerceAtLeast(0f)
        }
        return total
    }

    private fun reach(pose: AnimalPose): Float = pose.model.shadowRadius * pose.scale * 0.8f

    private fun distance(x: Float, z: Float): Float = sqrt(x * x + z * z)

    private fun pose(key: Int, x: Float, z: Float, species: String = "zebra"): AnimalPose = AnimalPose(
        key, AnimalModels.forSpecies(species), key, x, 0f, z, 1f, 0f, 0f, 0f, scale = WorldSceneContent.ANIMAL_SCALE,
    )

    private fun content(world: World): WorldSceneContent = WorldSceneContent(object : WorldView {
        override val world = world
        override val tickFraction = 1f
        override val selectedId: Int? = null
        override fun advance(seconds: Float) = Unit
        override fun select(id: Int?) = Unit
    })
}
