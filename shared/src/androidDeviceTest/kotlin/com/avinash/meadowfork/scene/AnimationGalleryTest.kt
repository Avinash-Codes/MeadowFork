package com.avinash.meadowfork.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.platform.app.InstrumentationRegistry
import com.avinash.meadowfork.ecology.Activity
import com.avinash.meadowfork.ecology.Animal
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Fallen
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.Hunt
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.Traits
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldConfig
import java.io.File
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnimationGalleryTest {
    @Test
    fun renderAllSpeciesAnimationContactSheetsThroughTheNativeAdapter() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        val directory = File(root, "animation-audit").apply { mkdirs() }
        val manifest = StringBuilder("species\tfixture\tseconds\tnative_pixels_sha256\n")
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF18362A.toInt(); textSize = 19f }
        val times = listOf(0f, 0.5f, 1f, 2.5f)
        for (traits in SpeciesCatalog.all) {
            val world = EcoEngine.create(WorldConfig("Native animation gallery", traits.nativeTo.firstOrNull()
                ?: SpeciesCatalog.TEMPERATE, 11, listOf(traits.id to 2)))
            val adult = world.animals.last()
            val young = Animal(adult.id + 1000, traits, adult.id, 0, traits.lifespanDays,
                adult.x, adult.z, traits.maxEnergy * 6 / 10, traits.maxHydration * 7 / 10, 0)
            val content = WorldSceneContent(View(world))
            val sheet = Bitmap.createBitmap(LABEL + WIDTH * times.size, HEADER + HEIGHT * Fixture.entries.size,
                Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            canvas.drawColor(BACKGROUND)
            text.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(traits.name, 12f, 27f, text)
            text.typeface = Typeface.DEFAULT
            text.textSize = 12f
            val note = "Controlled fixtures; native Android renderer, not natural behavior or FPS evidence"
            canvas.drawText(note, 12f, 47f, text)
            times.forEachIndexed { index, time ->
                canvas.drawText("t = $time s", LABEL + index * WIDTH + 12f, 68f, text)
            }
            for ((row, fixture) in Fixture.entries.withIndex()) {
                val top = HEADER + row * HEIGHT
                fixture.label.split('|').forEachIndexed { line, label ->
                    canvas.drawText(label, 8f, top + 24f + line * 17f, text)
                }
                if (!applicable(fixture, traits)) {
                    canvas.drawText("Not implemented for this species", LABEL + 10f, top + 55f, text)
                    continue
                }
                val painter = AnimalPainter()
                val renderer = SceneRenderer()
                renderer.light = if (world.environment.id == SpeciesCatalog.SAVANNA) Light.Savanna else Light.Forest
                val model = AnimalModels.forSpecies(traits.id, male = true)
                val baseScale = content.poseOf(world, adult, 1f).scale
                val radius = model.parts.maxOf { part ->
                    var largest = 0f
                    for (index in part.mesh.positions.indices step 3) {
                        val x = part.mesh.positions[index]
                        val y = part.mesh.positions[index + 1] - model.centerHeight
                        val z = part.mesh.positions[index + 2]
                        largest = maxOf(largest, x * x + y * y + z * z)
                    }
                    sqrt(largest)
                }
                val hashes = ArrayList<String>()
                val anchorX = adult.x
                val anchorZ = adult.z
                var frame = -30
                for (time in times) {
                    val targetFrame = (time * 60).toInt()
                    while (frame < targetFrame) {
                        frame++
                        val elapsed = frame / 60f
                        val pose = if (frame < 0) {
                            val dying = fixture == Fixture.Death || fixture == Fixture.DeadHold
                            val previous = if (dying) Fixture.Run else Fixture.Idle
                            mappedPose(content, world, adult, anchorX, anchorZ, previous, elapsed)
                        } else {
                            fixturePose(content, world, if (fixture == Fixture.Young) young else adult,
                                anchorX, anchorZ, fixture, elapsed)
                        }
                        painter.motionOf(pose, elapsed + 1f)
                    }
                    val pose = fixturePose(content, world, if (fixture == Fixture.Young) young else adult,
                        anchorX, anchorZ, fixture, time)
                    val camera = OrbitCamera(homeDistance = radius * baseScale * 3f + 1f,
                        homeTarget = Vec3(pose.x, pose.y + model.centerHeight * baseScale, pose.z),
                        homePitch = 0.22f)
                    val frameBitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
                    val native = Canvas(frameBitmap)
                    native.drawColor(BACKGROUND)
                    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(native),
                        Size(WIDTH.toFloat(), HEIGHT.toFloat())) {
                        renderer.begin(camera.frame(size.width, size.height), fogStart = 1000f, fogEnd = 2000f)
                        painter.begin()
                        painter.draw(renderer, pose, time + 1f, false, null,
                            animateIdle = fixture != Fixture.ReducedMotion)
                        if (!pose.alive) {
                            assertEquals(null, painter.pick(Offset(WIDTH / 2f, HEIGHT / 2f), 1000f),
                                "${traits.id}: a fallen animal remains selectable")
                        }
                        renderer.drawAll(this)
                    }
                    val pixels = IntArray(WIDTH * HEIGHT)
                    frameBitmap.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
                    val hash = hash(pixels)
                    hashes += hash
                    manifest.append("${traits.id}\t${fixture.name}\t$time\t$hash\n")
                    if (pose.alpha > 0.1f) {
                        val message = "${traits.id} $fixture has no native rasterized pixels"
                        assertTrue(pixels.any { it != BACKGROUND }, message)
                    }
                    if (fixture == Fixture.Death && time == times.last()) {
                        assertTrue(pixels.all { it == BACKGROUND }, "${traits.id}: fully faded corpse remains visible")
                    }
                    canvas.drawBitmap(frameBitmap, (LABEL + times.indexOf(time) * WIDTH).toFloat(), top.toFloat(), null)
                    frameBitmap.recycle()
                }
                if (fixture == Fixture.ReducedMotion || fixture == Fixture.DeadHold) {
                    assertEquals(1, hashes.distinct().size, "${traits.id} $fixture changed while its pose was fixed")
                }
                if (fixture == Fixture.Walk || fixture == Fixture.Run || fixture == Fixture.FastTravel) {
                    assertTrue(hashes.distinct().size > 1, "${traits.id} $fixture has identical native frames")
                }
            }
            val file = File(directory, "${traits.id}-animations.png")
            file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sheet.recycle()
            println("ANIMATION_NATIVE_SHEET=${file.absolutePath}")
        }
        File(directory, "frames.tsv").writeText(manifest.toString())
        println("ANIMATION_EVIDENCE_DIR=${directory.absolutePath}")
    }

    private fun applicable(fixture: Fixture, traits: Traits): Boolean = when (fixture) {
        Fixture.Graze -> traits.plantSharePercent > 0 && traits.grazeSharePercent > 0
        Fixture.Browse -> traits.plantSharePercent > 0 && traits.browseSharePercent > 0
        Fixture.Feed, Fixture.Stalk -> traits.hunting != null
        Fixture.Flee -> traits.alertRadius > 0 && SpeciesCatalog.all.any { Hunt.everHunts(it, traits) }
        else -> true
    }

    private fun fixturePose(content: WorldSceneContent, world: World, animal: Animal, x: Int, z: Int,
        fixture: Fixture, time: Float): AnimalPose {
        val mapped = mappedPose(content, world, animal, x, z, fixture, time)
        if (fixture != Fixture.Death && fixture != Fixture.DeadHold) return mapped
        val progress = if (fixture == Fixture.DeadHold) Eco.FALLEN_TICKS / 2f else time * 2f
        world.tick = 1 + progress.toInt()
        val fallen = Fallen(animal.id, animal.species, animal.x, animal.z, 1000, Fate.OldAge, 0)
        return content.fallenPoseOf(world, fallen, progress - progress.toInt())
    }

    private fun mappedPose(content: WorldSceneContent, world: World, animal: Animal, x: Int, z: Int,
        fixture: Fixture, time: Float): AnimalPose {
        world.tick = 0
        animal.sprinted = false
        animal.activity = when (fixture) {
            Fixture.Graze -> Activity.Grazing
            Fixture.Browse -> Activity.Browsing
            Fixture.Drink -> Activity.Drinking
            Fixture.Feed -> Activity.Feeding
            Fixture.Stalk -> Activity.Stalking
            Fixture.Flee -> Activity.Fleeing
            Fixture.Run, Fixture.FastTravel, Fixture.Stopped ->
                if (animal.species.hunting != null) Activity.Charging else Activity.Fleeing
            Fixture.Rest -> Activity.Resting
            else -> Activity.Exploring
        }
        val speed = when (fixture) {
            Fixture.Walk, Fixture.Stalk -> 0.5f
            Fixture.Run, Fixture.Flee -> 1.3f
            Fixture.FastTravel -> 120f
            Fixture.Stopped -> 1.3f
            else -> 0f
        }
        val travelTime = if (fixture == Fixture.Stopped) time.coerceAtMost(0.5f) else time
        val distance = (travelTime * speed * 1000).toInt()
        animal.x = x + distance
        animal.z = z
        animal.prevX = if (speed > 0f) animal.x - 200 else animal.x
        animal.prevZ = animal.z
        val pose = content.poseOf(world, animal, 1f)
        if (fixture != Fixture.Turn) return pose
        val angle = time * PI.toFloat()
        return AnimalPose(pose.key, pose.model, pose.seed, pose.x, pose.y, pose.z,
            sin(angle), cos(angle), 0f, 0f, scale = pose.scale)
    }

    private fun hash(pixels: IntArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        pixels.forEach { digest.update((it ushr 24).toByte()); digest.update((it ushr 16).toByte())
            digest.update((it ushr 8).toByte()); digest.update(it.toByte()) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private class View(override val world: World) : WorldView {
        override val tickFraction = 1f
        override val selectedId: Int? = null
        override fun advance(seconds: Float) = Unit
        override fun select(id: Int?) = Unit
    }

    private enum class Fixture(val label: String) {
        Idle("Idle"), Walk("Walk"), Run("Run"), Graze("Graze"), Browse("Browse"), Drink("Drink"),
        Feed("Feed at kill"), Stalk("Stalk / hunt"), Flee("Flee"), Rest("Rest"), Turn("Turn in place"),
        Young("Young / spawn"), Death("Fall / fade"), DeadHold("Dead hold"), Stopped("Stopped run|idle permitted"),
        ReducedMotion("Reduced motion|fixed pose"), FastTravel("Fast travel|stress fixture")
    }

    private companion object {
        const val WIDTH = 190
        const val HEIGHT = 150
        const val LABEL = 145
        const val HEADER = 80
        const val BACKGROUND = -0x0c1020
    }
}
