package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.Animal
import com.avinash.meadowfork.ecology.Climate
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.Fallen
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldMap
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

interface WorldView {
    val world: World
    val tickFraction: Float
    val selectedId: Int?
    val highlightSpecies: String? get() = null

    fun advance(seconds: Float)

    fun select(id: Int?)
}

class WorldSceneContent(private val view: WorldView) : SceneContent {
    private val clouds = SceneryFactory.buildClouds().map { cloud ->
        val colors = IntArray(cloud.colors.size) {
            if (cloud.positions[it * 3 + 1] > 0.1f) opaque(0xFFFFFF) else opaque(0xD9E4EC)
        }
        Mesh(cloud.positions, colors)
    }
    private val placement = Matrix34()
    private var terrainMap: WorldMap? = null
    private var terrain: WorldTerrain? = null
    private var skirt: StaticGeometry? = null
    private var water: List<Mesh> = emptyList()
    private var groundWorld: World? = null
    private var groundKey = -1
    private var details: StaticGeometry? = null
    private var propsWorld: World? = null
    private var propsKey = -1
    private var props: Props? = null
    private val nudges = HashMap<Int, FloatArray>()
    private var crowdMap: WorldMap? = null
    private var crowdTick = -1
    private var crowdKeys = IntArray(0)
    private var crowdAnchors = FloatArray(0)
    private var crowdBlockers = FloatArray(0)
    private var crowdTargets = FloatArray(0)
    private var lastTime = -1f

    override val skyTop: Int
        get() = tinted(WorldScenery.look(view.world.environment.id).skyTop)
    override val skyHorizon: Int
        get() = tinted(WorldScenery.look(view.world.environment.id).skyHorizon)
    override val selectedKey: Any? get() = view.selectedId
    override val canInspectAnimals: Boolean get() = view.world.animals.isNotEmpty()
    override val inspectedAnimalDescription: String
        get() {
            val animal = view.selectedId?.let { view.world.find(it) } ?: return ""
            val traits = animal.species
            val energy = (animal.energy * 100 / traits.maxEnergy).coerceIn(0, 100)
            val water = (animal.hydration * 100 / traits.maxHydration).coerceIn(0, 100)
            return "${traits.name}. ${animal.activity.label}. Energy $energy percent. Water $water percent."
        }

    override fun inspectNextAnimal(): Boolean = inspectAnimal(1)

    override fun inspectPreviousAnimal(): Boolean = inspectAnimal(-1)

    private fun inspectAnimal(direction: Int): Boolean {
        val animals = view.world.animals.sortedBy { it.id }
        if (animals.isEmpty()) return false
        val current = animals.indexOfFirst { it.id == view.selectedId }
        val next = if (current < 0) 0 else (current + direction + animals.size) % animals.size
        view.select(animals[next].id)
        return true
    }

    override fun advance(seconds: Float) = view.advance(seconds)

    override fun select(key: Any?) = view.select(key as? Int)

    override fun draw(pass: ScenePass) {
        val world = view.world
        val map = world.map
        val renderer = pass.renderer
        val look = WorldScenery.look(world.environment.id)
        renderer.light = look.light
        val ground = terrainFor(world)
        renderer.surface = ground.surface
        skirt?.let { renderer.submitStatic(it, renderer.ground) }
        val scenery = propsFor(world)
        renderer.submitStatic(scenery.decals, renderer.shadows, cull = false)
        renderer.submitStatic(detailsFor(world), renderer.details, cull = false)
        renderer.submitStatic(scenery.solid, renderer.objects)
        for (index in map.waterBodies.indices) {
            val radius = world.waterRadius(index)
            if (radius <= 0) continue
            val body = map.waterBodies[index]
            val x = WorldScenery.toScene(body.x, map)
            val z = WorldScenery.toScene(body.z, map)
            val fill = (world.waterVolume[index].toFloat() / body.capacityMillilitres).coerceIn(0f, 1.5f)
            val level = WorldScenery.height(map, x, z) + 0.05f + 0.12f * fill
            placement.setPlacement(x, level, z, 0f, 0f, radius / 1000f)
            renderer.submitMesh(water[index], placement, renderer.shadows, lit = false)
            placement.setPlacement(x, level + 0.01f, z, pass.decorativeTime * 0.05f + index * 2f, 0f, radius / 1000f)
            renderer.submitMesh(WorldScenery.waterGlint, placement, renderer.shadows, lit = false)
        }
        for (carcass in world.carcasses) {
            val x = WorldScenery.toScene(carcass.x, map)
            val z = WorldScenery.toScene(carcass.z, map)
            val size = (0.6f + carcass.grams / 60_000f).coerceAtMost(1.8f) * ANIMAL_SCALE
            placement.setPlacement(x, WorldScenery.height(map, x, z), z, carcass.x * 0.01f, 0f, size)
            renderer.submitMesh(AnimalModels.carcass, placement, renderer.objects)
        }
        clouds.forEachIndexed { index, cloud ->
            val drift = (pass.decorativeTime * 0.25f + index * 22f) % 66f - 33f
            placement.setPlacement(drift, 9f + index * 1.2f, -22f + index * 3f, 0.3f * index, 0f, 1.6f)
            renderer.submitMesh(cloud, placement, renderer.objects, lit = false)
        }
        val t = view.tickFraction.coerceIn(0f, 1f)
        val selected = view.selectedId
        val highlight = view.highlightSpecies
        val seconds = if (lastTime < 0f) 0f else (pass.time - lastTime).coerceIn(0f, 0.1f)
        lastTime = pass.time
        val poses = spread(
            world, world.animals.map { poseOf(world, it, t) }, seconds,
            world.animals.map { poseOf(world, it, 1f) },
        )
        for ((index, animal) in world.animals.withIndex()) {
            val pose = poses[index]
            pass.painter.draw(renderer, pose, pass.time, animal.id == selected, pass.camera, !pass.reducedMotion)
            if (animal.id == selected) {
                marker(renderer, pose, pass.decorativeTime, AnimalModels.selectionPin, 1f)
            } else if (animal.species.id == highlight) {
                marker(renderer, pose, pass.decorativeTime, AnimalModels.locatePin, 0.75f)
            }
        }
        for (fallen in world.fallen) {
            pass.painter.draw(renderer, fallenPoseOf(world, fallen, t), pass.time, false, null)
        }
    }

    internal fun fallenPoseOf(world: World, fallen: Fallen, t: Float): AnimalPose {
        val progress = ((world.tick - fallen.tick - 1 + t) / Eco.FALLEN_TICKS).coerceIn(0f, 1f)
        val offset = nudges[fallen.id]
        val x = WorldScenery.toScene(fallen.x, world.map) + (offset?.get(0) ?: 0f)
        val z = WorldScenery.toScene(fallen.z, world.map) + (offset?.get(1) ?: 0f)
        return AnimalPose(
            key = fallen.id,
            model = AnimalModels.forSpecies(fallen.species.id, fallen.id % 2 != 0),
            seed = fallen.id,
            x = x,
            y = WorldScenery.height(world.map, x, z),
            z = z,
            headingX = 0f,
            headingZ = 0f,
            gait = 0f,
            headDown = 0f,
            fallen = (progress * 2.5f).coerceAtMost(1f),
            scale = (0.45f + 0.55f * fallen.growthPermille / 1000f) * ANIMAL_SCALE *
                boost(AnimalModels.forSpecies(fallen.species.id)),
            alpha = 1f - progress,
            alive = false,
        )
    }

    private fun marker(renderer: SceneRenderer, pose: AnimalPose, time: Float, pin: Mesh, size: Float) {
        val lift = pose.model.centerHeight * pose.scale * 2.1f + 0.35f + sin(time * 3f) * 0.06f
        placement.setPlacement(pose.x, pose.y + lift, pose.z, time * 1.5f, 0f, size)
        renderer.submitMesh(pin, placement, renderer.overlay, lit = false)
    }

    internal fun poseOf(world: World, animal: Animal, t: Float): AnimalPose {
        val map = world.map
        val x = WorldScenery.toScene(animal.prevX, map) + (animal.x - animal.prevX) / 1000f * t
        val z = WorldScenery.toScene(animal.prevZ, map) + (animal.z - animal.prevZ) / 1000f * t
        val dx = (animal.x - animal.prevX) / 1000f
        val dz = (animal.z - animal.prevZ) / 1000f
        val moving = dx * dx + dz * dz > 0.0009f
        val activity = animal.activity
        val running = activity == Activity.Charging || activity == Activity.Fleeing || animal.sprinted
        val traits = animal.species
        val lying = !running && activity == Activity.Resting && (traits.hunting != null || !traits.isActive(world.hour))
        val model = AnimalModels.forSpecies(traits.id, !animal.female)
        return AnimalPose(
            key = animal.id,
            model = model,
            seed = animal.id,
            x = x,
            y = WorldScenery.height(map, x, z),
            z = z,
            headingX = if (moving) dx else 0f,
            headingZ = if (moving) dz else 0f,
            gait = if (!moving) 0f else if (running) 2f else 1f,
            headDown = if (running) 0f else when (activity) {
                Activity.Grazing, Activity.Drinking, Activity.Feeding -> 1f
                Activity.Stalking -> 0.35f
                Activity.Browsing -> -0.2f
                else -> 0f
            },
            rest = if (lying) 1f else 0f,
            crouch = when {
                running -> 0f
                activity == Activity.Stalking -> 1f
                activity == Activity.Feeding && traits.hunting != null -> 0.6f
                else -> 0f
            },
            alert = if (activity == Activity.Fleeing) 1f else 0f,
            scale = (0.45f + 0.55f * animal.growthPermille(world.day) / 1000f) * ANIMAL_SCALE * boost(model),
        )
    }

    private fun boost(model: AnimalModel): Float = sqrt(0.5f / model.centerHeight).coerceIn(1f, 1.45f)

    internal fun spread(
        world: World,
        poses: List<AnimalPose>,
        seconds: Float,
        targets: List<AnimalPose> = poses,
    ): List<AnimalPose> {
        if (crowdMap !== world.map || world.tick < crowdTick) {
            nudges.clear()
            crowdAnchors = FloatArray(0)
            crowdMap = world.map
        }
        crowdTick = world.tick
        if (poses.isEmpty()) {
            nudges.keys.retainAll(world.fallen.mapTo(HashSet()) { it.id })
            return poses
        }
        val count = poses.size
        val keys = IntArray(count) { poses[it].key as Int }
        val anchors = FloatArray(count * 3)
        for (index in poses.indices) {
            anchors[index * 3] = targets[index].x
            anchors[index * 3 + 1] = targets[index].z
            anchors[index * 3 + 2] = targets[index].model.shadowRadius * targets[index].scale * 0.8f
        }
        val scenery = propsFor(world).obstacles
        val blockers = FloatArray(scenery.size + world.map.waterBodies.size * 3)
        scenery.copyInto(blockers)
        for (index in world.map.waterBodies.indices) {
            val body = world.map.waterBodies[index]
            val offset = scenery.size + index * 3
            blockers[offset] = WorldScenery.toScene(body.x, world.map)
            blockers[offset + 1] = WorldScenery.toScene(body.z, world.map)
            blockers[offset + 2] = world.waterRadius(index) / 1000f * 0.85f
        }
        if (!keys.contentEquals(crowdKeys) || !anchors.contentEquals(crowdAnchors) ||
            !blockers.contentEquals(crowdBlockers)
        ) {
            crowdTargets = pack(world.map.size / 2f, targets, anchors, blockers)
            crowdKeys = keys
            crowdAnchors = anchors
            crowdBlockers = blockers
        }
        val elapsed = if (seconds.isFinite()) seconds.coerceIn(0f, 0.1f) else 0f
        val rate = 1f - exp(-elapsed * 10f)
        if (nudges.size > count * 2 + world.fallen.size + 64) {
            val visible = keys.toMutableSet()
            world.fallen.mapTo(visible) { it.id }
            nudges.keys.retainAll(visible)
        }
        val half = world.map.size / 2f
        return poses.mapIndexed { index, pose ->
            val targetX = crowdTargets[index * 2] - anchors[index * 3]
            val targetZ = crowdTargets[index * 2 + 1] - anchors[index * 3 + 1]
            val offset = nudges.getOrPut(keys[index]) { floatArrayOf(targetX, targetZ) }
            val dx = targetX - offset[0]
            val dz = targetZ - offset[1]
            val distance = sqrt(dx * dx + dz * dz)
            val blend = if (distance > 0f) minOf(rate, elapsed * 2f / distance) else 0f
            offset[0] += dx * blend
            offset[1] += dz * blend
            val x = (pose.x + offset[0]).coerceIn(-half, half)
            val z = (pose.z + offset[1]).coerceIn(-half, half)
            offset[0] = x - pose.x
            offset[1] = z - pose.z
            pose.at(x, WorldScenery.height(world.map, x, z), z)
        }
    }

    private fun pack(half: Float, poses: List<AnimalPose>, anchors: FloatArray, blockers: FloatArray): FloatArray {
        val count = poses.size
        val result = FloatArray(count * 2) { offset -> anchors[offset / 2 * 3 + offset % 2] }
        val order = poses.indices.sortedWith(compareBy<Int> { poses[it].x }.thenBy { poses[it].key as Int })
        val widest = poses.indices.maxOf { anchors[it * 3 + 2] }
        fun constrain(index: Int) {
            val base = index * 3
            val at = index * 2
            val dx = result[at] - anchors[base]
            val dz = result[at + 1] - anchors[base + 1]
            val length = sqrt(dx * dx + dz * dz)
            if (length > MAX_NUDGE) {
                result[at] = anchors[base] + dx * MAX_NUDGE / length
                result[at + 1] = anchors[base + 1] + dz * MAX_NUDGE / length
            }
            result[at] = result[at].coerceIn(-half, half)
            result[at + 1] = result[at + 1].coerceIn(-half, half)
        }
        fun clearBlockers(index: Int) {
            val at = index * 2
            for (obstacle in 0 until blockers.size / 3) {
                val base = obstacle * 3
                if (blockers[base + 2] <= 0f) continue
                val limit = blockers[base + 2] + anchors[index * 3 + 2] * 0.6f
                val dx = result[at] - blockers[base]
                val dz = result[at + 1] - blockers[base + 1]
                if (dx > limit || dx < -limit || dz > limit || dz < -limit) continue
                val gap = sqrt(dx * dx + dz * dz)
                if (gap >= limit) continue
                val angle = poses[index].seed * 2.399963f
                result[at] += (if (gap > 0.0001f) dx / gap else cos(angle)) * (limit - gap)
                result[at + 1] += (if (gap > 0.0001f) dz / gap else sin(angle)) * (limit - gap)
                constrain(index)
            }
        }
        val previous = FloatArray(result.size)
        for (iteration in 0 until 16) {
            result.copyInto(previous)
            for (first in order.indices) {
                val a = order[first]
                val radius = anchors[a * 3 + 2]
                for (second in first + 1 until count) {
                    val b = order[second]
                    if (poses[b].x - poses[a].x > radius + widest + MAX_NUDGE * 2f) break
                    val dx = result[b * 2] - result[a * 2]
                    val dz = result[b * 2 + 1] - result[a * 2 + 1]
                    val limit = radius + anchors[b * 3 + 2]
                    if (dx > limit || dx < -limit || dz > limit || dz < -limit) continue
                    val gap = sqrt(dx * dx + dz * dz)
                    if (gap >= limit) continue
                    val angle = (poses[a].seed * 7 + poses[b].seed * 13) * 2.399963f
                    val pushX = (if (gap > 0.0001f) dx / gap else cos(angle)) * (limit - gap) * 0.5f
                    val pushZ = (if (gap > 0.0001f) dz / gap else sin(angle)) * (limit - gap) * 0.5f
                    result[a * 2] -= pushX
                    result[a * 2 + 1] -= pushZ
                    result[b * 2] += pushX
                    result[b * 2 + 1] += pushZ
                    constrain(a)
                    constrain(b)
                }
            }
            for (index in order) {
                clearBlockers(index)
                constrain(index)
            }
            if (result.indices.all { kotlin.math.abs(result[it] - previous[it]) < 0.00001f }) break
        }
        return result
    }

    private fun terrainFor(world: World): WorldTerrain {
        val key = world.tick / GROUND_REFRESH_TICKS * 1000 + world.vegetationScale
        var current = terrain
        if (current == null || terrainMap !== world.map) {
            current = WorldTerrain(world.map)
            terrain = current
            terrainMap = world.map
            skirt = WorldScenery.buildSkirt(world.map, WorldScenery.look(world.environment.id).light)
            water = world.map.waterBodies.indices.map { WorldScenery.waterMesh(world.seed.toInt() + it * 31) }
            groundWorld = null
        }
        if (groundWorld !== world || groundKey != key) {
            current.recolor(world)
            details = WorldScenery.buildDetails(world)
            groundWorld = world
            groundKey = key
        }
        return current
    }

    private fun detailsFor(world: World): StaticGeometry = details ?: WorldScenery.buildDetails(world)

    private fun propsFor(world: World): Props {
        val key = Climate.season(world, world.day)
        val cached = props
        if (cached != null && propsWorld?.map === world.map && propsKey == key) return cached
        return WorldScenery.buildProps(world).also {
            props = it
            propsWorld = world
            propsKey = key
        }
    }

    private fun tinted(color: Int): Int {
        val snow = WorldScenery.snowAmount(view.world)
        return if (snow <= 0f) color else WorldScenery.mix(color, opaque(0xDCE4EA), snow * 0.8f)
    }

    companion object {
        const val ANIMAL_SCALE = 1.6f
        private const val MAX_NUDGE = 0.8f
        private const val GROUND_REFRESH_TICKS = 6
    }
}
