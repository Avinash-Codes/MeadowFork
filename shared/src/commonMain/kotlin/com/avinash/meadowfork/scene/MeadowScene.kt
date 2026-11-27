package com.avinash.meadowfork.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.avinash.meadowfork.simulation.AnimalId
import com.avinash.meadowfork.simulation.Snapshot

interface SceneSource {
    val playhead: Float
    val selectedAnimal: AnimalId?

    fun visibleDays(): Pair<Snapshot, Snapshot?>?

    fun advance(seconds: Float)

    fun selectAnimal(id: AnimalId?)
}

@Composable
fun MeadowScene(
    source: SceneSource,
    camera: OrbitCamera,
    description: String,
    modifier: Modifier = Modifier,
    insetTop: Float = 0f,
    insetBottom: Float = 0f,
    reducedMotion: Boolean = false,
) {
    val content = remember(source) { LessonSceneContent(source) }
    Scene3D(content, camera, description, modifier, insetTop, insetBottom, reducedMotion = reducedMotion)
}

class LessonSceneContent(private val source: SceneSource) : SceneContent {
    private val scenery = SceneryFactory.build()
    private val placement = Matrix34()
    private var meadowKey: List<Int>? = null
    private var meadow: Pair<StaticGeometry, StaticGeometry>? = null

    override val skyTop: Int get() = Lighting.skyTop
    override val skyHorizon: Int get() = Lighting.skyHorizon
    override val selectedKey: Any? get() = source.selectedAnimal

    override fun advance(seconds: Float) = source.advance(seconds)

    override fun select(key: Any?) = source.selectAnimal(key as? AnimalId)

    override fun draw(pass: ScenePass) {
        val (from, to) = source.visibleDays() ?: return
        val fraction = source.playhead - from.world.day
        val grass = if (to != null && fraction > 0.6f) to.world.grassTimers else from.world.grassTimers
        val tiles = meadowFor(grass)
        val renderer = pass.renderer
        renderer.submitStatic(scenery.ground, renderer.ground)
        renderer.submitStatic(tiles.first, renderer.ground)
        renderer.submitStatic(scenery.props, renderer.objects)
        renderer.submitStatic(tiles.second, renderer.objects)
        scenery.clouds.forEachIndexed { index, cloud ->
            val drift = (pass.decorativeTime * 0.3f + index * 14f) % 44f - 22f
            placement.setPlacement(drift, 9.5f + index * 1.2f, -19f + index * 2.5f, 0.3f * index, 0f, 1.2f)
            renderer.submitMesh(cloud, placement, renderer.objects)
        }
        val selected = source.selectedAnimal
        for (pose in AnimalMotion.poses(from, to, fraction)) {
            pass.painter.draw(renderer, pose, pass.time, pose.key == selected, pass.camera, !pass.reducedMotion)
        }
    }

    private fun meadowFor(grassTimers: List<Int>): Pair<StaticGeometry, StaticGeometry> {
        val cached = meadow
        if (cached != null && meadowKey === grassTimers) return cached
        return SceneryFactory.buildMeadow(grassTimers).also {
            meadowKey = grassTimers
            meadow = it
        }
    }
}
