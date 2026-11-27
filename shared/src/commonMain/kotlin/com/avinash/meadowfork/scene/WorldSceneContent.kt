package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.Animal
import com.avinash.meadowfork.ecology.Climate
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldMap
import kotlin.math.cos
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
    private var lastTime = -1f

    override val skyTop: Int
        get() = tinted(WorldScenery.look(view.world.environment.id).skyTop)
    override val skyHorizon: Int
        get() = tinted(WorldScenery.look(view.world.environment.id).skyHorizon)
    override val selectedKey: Any? get() = view.selectedId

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
        val poses = spread(world, world.animals.map { poseOf(world, it, t) }, seconds)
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
            val progress = ((world.tick - fallen.tick - 1 + t) / Eco.FALLEN_TICKS).coerceIn(0f, 1f)
            val x = WorldScenery.toScene(fallen.x, map)
            val z = WorldScenery.toScene(fallen.z, map)
            val pose = AnimalPose(
                key = -1 - fallen.id,
                model = AnimalModels.forSpecies(fallen.species.id, fallen.id % 2 != 0),
                seed = fallen.id,
                x = x,
                y = WorldScenery.height(map, x, z),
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
            pass.painter.draw(renderer, pose, pass.time, false, null)
        }
    }

    private fun marker(renderer: SceneRenderer, pose: AnimalPose, time: Float, pin: Mesh, size: Float) {
        val lift = pose.model.centerHeight * pose.scale * 2.1f + 0.35f + sin(time * 3f) * 0.06f
        placement.setPlacement(pose.x, pose.y + lift, pose.z, time * 1.5f, 0f, size)
        renderer.submitMesh(pin, placement, renderer.overlay, lit = false)
    }

    private fun poseOf(world: World, animal: Animal, t: Float): AnimalPose {
        val map = world.map
        val x = WorldScenery.toScene(animal.prevX, map) + (animal.x - animal.prevX) / 1000f * t
        val z = WorldScenery.toScene(animal.prevZ, map) + (animal.z - animal.prevZ) / 1000f * t
        val dx = (animal.x - animal.prevX) / 1000f
        val dz = (animal.z - animal.prevZ) / 1000f
        val moving = dx * dx + dz * dz > 0.0009f
        val activity = animal.activity
        val running = activity == Activity.Charging || activity == Activity.Fleeing || animal.sprinted
        val traits = animal.species
        val lying = activity == Activity.Resting && (traits.hunting != null || !traits.isActive(world.hour))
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
            headDown = when (activity) {
                Activity.Grazing, Activity.Drinking, Activity.Feeding -> 1f
                Activity.Stalking -> 0.35f
                Activity.Browsing -> -0.2f
                else -> 0f
            },
            rest = if (lying) 1f else 0f,
            crouch = when {
                activity == Activity.Stalking -> 1f
                activity == Activity.Feeding && traits.hunting != null -> 0.6f
                else -> 0f
            },
            alert = if (activity == Activity.Fleeing) 1f else 0f,
            scale = (0.45f + 0.55f * animal.growthPermille(world.day) / 1000f) * ANIMAL_SCALE * boost(model),
        )
    }

    private fun boost(model: AnimalModel): Float = sqrt(0.5f / model.centerHeight).coerceIn(1f, 1.45f)

    internal fun spread(world: World, poses: List<AnimalPose>, seconds: Float): List<AnimalPose> {
        val count = poses.size
        val offsets = Array(count) { nudges.getOrPut(poses[it].key as Int) { FloatArray(2) } }
        val xs = FloatArray(count) { poses[it].x + offsets[it][0] }
        val zs = FloatArray(count) { poses[it].z + offsets[it][1] }
        val reach = FloatArray(count) { poses[it].model.shadowRadius * poses[it].scale * 0.8f }
        val widest = reach.maxOrNull() ?: 0f
        val pushX = FloatArray(count)
        val pushZ = FloatArray(count)
        val order = (0 until count).sortedBy { xs[it] }
        for (first in 0 until count) {
            val a = order[first]
            for (second in first + 1 until count) {
                val b = order[second]
                if (xs[b] - xs[a] > reach[a] + widest) break
                val dx = xs[b] - xs[a]
                val dz = zs[b] - zs[a]
                val limit = reach[a] + reach[b]
                val squared = dx * dx + dz * dz
                if (squared >= limit * limit) continue
                val gap = sqrt(squared)
                val angle = (poses[a].seed * 7 + poses[b].seed * 13) % 360 * 0.01745f
                val ux = if (gap > 0.0001f) dx / gap else cos(angle)
                val uz = if (gap > 0.0001f) dz / gap else sin(angle)
                val overlap = (limit - gap) * 0.5f
                pushX[a] -= ux * overlap
                pushZ[a] -= uz * overlap
                pushX[b] += ux * overlap
                pushZ[b] += uz * overlap
            }
        }
        val ponds = world.map.waterBodies.indices.filter { world.waterRadius(it) > 0 }.flatMap {
            val body = world.map.waterBodies[it]
            listOf(
                WorldScenery.toScene(body.x, world.map),
                WorldScenery.toScene(body.z, world.map),
                world.waterRadius(it) / 1000f * 0.85f,
            )
        }
        val blockers = (props?.obstacles ?: FloatArray(0)) + ponds.toFloatArray()
        for (index in 0 until count) {
            for (obstacle in 0 until blockers.size / 3) {
                val dx = xs[index] - blockers[obstacle * 3]
                val dz = zs[index] - blockers[obstacle * 3 + 1]
                val limit = blockers[obstacle * 3 + 2] + reach[index] * 0.6f
                if (dx > limit || dx < -limit || dz > limit || dz < -limit) continue
                val gap = sqrt(dx * dx + dz * dz)
                if (gap >= limit) continue
                val angle = poses[index].seed % 360 * 0.01745f
                pushX[index] += (if (gap > 0.0001f) dx / gap else cos(angle)) * (limit - gap)
                pushZ[index] += (if (gap > 0.0001f) dz / gap else sin(angle)) * (limit - gap)
            }
        }
        val rate = minOf(1f, seconds * 4f)
        val settle = minOf(1f, seconds * 0.6f)
        if (nudges.size > count * 2 + 64) {
            val alive = poses.mapTo(HashSet()) { it.key }
            nudges.keys.retainAll(alive)
        }
        return poses.mapIndexed { index, pose ->
            val offset = offsets[index]
            offset[0] += pushX[index] * rate - offset[0] * settle
            offset[1] += pushZ[index] * rate - offset[1] * settle
            val length = sqrt(offset[0] * offset[0] + offset[1] * offset[1])
            if (length > MAX_NUDGE) {
                offset[0] *= MAX_NUDGE / length
                offset[1] *= MAX_NUDGE / length
            }
            val x = pose.x + offset[0]
            val z = pose.z + offset[1]
            pose.at(x, WorldScenery.height(world.map, x, z), z)
        }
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
