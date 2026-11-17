package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.Animal
import com.avinash.meadowfork.ecology.Climate
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.World

interface WorldView {
    val world: World
    val tickFraction: Float
    val selectedId: Int?

    fun advance(seconds: Float)

    fun select(id: Int?)
}

class WorldSceneContent(private val view: WorldView) : SceneContent {
    private val clouds = SceneryFactory.buildClouds()
    private val placement = Matrix34()
    private var frameWorld: World? = null
    private var frame: StaticGeometry? = null
    private var groundWorld: World? = null
    private var groundKey = -1
    private var ground: Pair<StaticGeometry, StaticGeometry>? = null
    private var propsWorld: World? = null
    private var propsKey = -1
    private var props: StaticGeometry? = null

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
        renderer.submitStatic(frameFor(world), renderer.ground)
        val tiles = groundFor(world)
        renderer.submitStatic(tiles.first, renderer.ground)
        renderer.submitStatic(tiles.second, renderer.objects)
        renderer.submitStatic(propsFor(world), renderer.objects)
        for (index in map.waterBodies.indices) {
            val radius = world.waterRadius(index)
            if (radius <= 0) continue
            val body = map.waterBodies[index]
            val x = WorldScenery.toScene(body.x, map)
            val z = WorldScenery.toScene(body.z, map)
            placement.setPlacement(x, WorldScenery.height(map, x, z) + 0.05f, z, 0f, 0f, radius / 1000f)
            renderer.submitMesh(WorldScenery.water, placement, renderer.shadows, lit = false)
        }
        for (carcass in world.carcasses) {
            val x = WorldScenery.toScene(carcass.x, map)
            val z = WorldScenery.toScene(carcass.z, map)
            val size = (0.6f + carcass.grams / 60_000f).coerceAtMost(1.8f)
            placement.setPlacement(x, WorldScenery.height(map, x, z), z, carcass.x * 0.01f, 0f, size)
            renderer.submitMesh(AnimalModels.carcass, placement, renderer.objects)
        }
        clouds.forEachIndexed { index, cloud ->
            val drift = (pass.time * 0.3f + index * 16f) % 52f - 26f
            placement.setPlacement(drift, 11f + index * 1.3f, -22f + index * 3f, 0.3f * index, 0f, 1.3f)
            renderer.submitMesh(cloud, placement, renderer.objects)
        }
        val t = view.tickFraction.coerceIn(0f, 1f)
        val selected = view.selectedId
        for (animal in world.animals) {
            pass.painter.draw(renderer, poseOf(world, animal, t), pass.time, animal.id == selected, pass.camera)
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
                stridePhase = 0f,
                headDown = 0f,
                fallen = (progress * 2.5f).coerceAtMost(1f),
                scale = 0.45f + 0.55f * fallen.growthPermille / 1000f,
                alpha = 1f - progress,
            )
            pass.painter.draw(renderer, pose, pass.time, false, null)
        }
    }

    private fun poseOf(world: World, animal: Animal, t: Float): AnimalPose {
        val map = world.map
        val x = WorldScenery.toScene(animal.prevX, map) + (animal.x - animal.prevX) / 1000f * t
        val z = WorldScenery.toScene(animal.prevZ, map) + (animal.z - animal.prevZ) / 1000f * t
        val dx = (animal.x - animal.prevX) / 1000f
        val dz = (animal.z - animal.prevZ) / 1000f
        val moving = dx * dx + dz * dz > 0.0009f
        val running = animal.activity == Activity.Charging || animal.activity == Activity.Fleeing
        val traits = animal.species
        val lying = animal.activity == Activity.Resting && (traits.hunting != null || !traits.isActive(world.hour))
        return AnimalPose(
            key = animal.id,
            model = AnimalModels.forSpecies(traits.id, !animal.female),
            seed = animal.id,
            x = x,
            y = WorldScenery.height(map, x, z),
            z = z,
            headingX = if (moving) dx else 0f,
            headingZ = if (moving) dz else 0f,
            gait = if (!moving) 0f else if (running) 2f else 1f,
            stridePhase = (x + z) * STRIDE_PER_UNIT,
            headDown = when (animal.activity) {
                Activity.Grazing, Activity.Drinking, Activity.Feeding -> 1f
                Activity.Stalking -> 0.35f
                Activity.Browsing -> -0.2f
                else -> 0f
            },
            rest = if (lying) 1f else 0f,
            scale = 0.45f + 0.55f * animal.growthPermille(world.day) / 1000f,
        )
    }

    private fun frameFor(world: World): StaticGeometry {
        val cached = frame
        if (cached != null && frameWorld?.map === world.map) return cached
        return WorldScenery.buildFrame(world).also {
            frame = it
            frameWorld = world
        }
    }

    private fun groundFor(world: World): Pair<StaticGeometry, StaticGeometry> {
        val key = world.tick / GROUND_REFRESH_TICKS * 1000 + world.vegetationScale
        val cached = ground
        if (cached != null && groundWorld === world && groundKey == key) return cached
        return WorldScenery.buildGround(world).also {
            ground = it
            groundWorld = world
            groundKey = key
        }
    }

    private fun propsFor(world: World): StaticGeometry {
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

    private companion object {
        const val STRIDE_PER_UNIT = 9f
        const val GROUND_REFRESH_TICKS = 6
    }
}
