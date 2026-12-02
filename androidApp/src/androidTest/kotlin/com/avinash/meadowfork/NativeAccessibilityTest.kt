package com.avinash.meadowfork

import android.annotation.TargetApi
import android.app.Activity
import android.app.UiAutomation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Xml
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import java.io.File
import java.io.StringWriter
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 30)
@TargetApi(30)
class NativeAccessibilityTest {
    @get:Rule
    val testName = TestName()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val automation: UiAutomation
        get() = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private var activity: Activity? = null
    private var saveFile: File? = null
    private var saveExisted = false
    private var savedBytes: ByteArray? = null

    @Before
    fun openAnUnsavedFixtureWithoutChangingStoredWorlds() {
        assertEquals("com.avinash.meadowfork", instrumentation.targetContext.packageName)
        saveFile = File(instrumentation.targetContext.filesDir, "ecosystems.txt").also {
            saveExisted = it.exists()
            savedBytes = if (saveExisted) it.readBytes() else null
        }
        instrumentation.targetContext.startActivity(
            Intent(instrumentation.targetContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (activity == null && SystemClock.uptimeMillis() < deadline) {
            instrumentation.runOnMainSync {
                activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<MainActivity>().firstOrNull()
            }
            if (activity == null) SystemClock.sleep(100)
        }
        assertNotNull("MainActivity did not resume", activity)
        awaitNode("Home create action") { matches(it, "Create an ecosystem") && it.isClickable }
    }

    @After
    fun leaveTheSavedLibraryByteForByteUnchanged() {
        try {
            saveFile?.let {
                assertEquals("Test changed whether the saved library exists", saveExisted, it.exists())
                if (saveExisted) assertArrayEquals("Test changed saved ecosystems", savedBytes, it.readBytes())
            }
        } finally {
            activity?.let { current -> instrumentation.runOnMainSync { current.finish() } }
        }
    }

    @Test
    fun builderPublishesRadioSelectionContextualCountsAndAdjustablePercentages() {
        click("Create an ecosystem")
        assertTrue("Default savanna is not advertised as selected", isSelected(radio("African savanna")))
        checkpoint("builder-environment-default")
        val forest = radio("Temperate", forward = true)
        assertFalse("Both environments are advertised as selected", isSelected(forest))
        clickNode(forest, "Temperate environment")
        awaitNode("Selected temperate environment") { isRadio(it, "Temperate") && isSelected(it) }
        checkpoint("builder-environment-forest")
        clickNode(radio("African savanna", forward = false), "African savanna environment")
        awaitNode("Selected savanna environment") { isRadio(it, "African savanna") && isSelected(it) }
        click("Next")
        val more = control("More lions") { it.isClickable }
        assertEquals("3 selected", more.stateDescription?.toString())
        assertTrue(more.isClickable)
        clickNode(more, "More lions")
        awaitNode("Incremented lion count") {
            matches(it, "More lions") && it.stateDescription?.toString() == "4 selected"
        }
        click("Fewer lions")
        awaitNode("Restored lion count") {
            matches(it, "Fewer lions") && it.stateDescription?.toString() == "3 selected"
        }
        checkpoint("builder-wildlife")
        click("Next")
        verifyRangeAndSetValue("Vegetation", 50f, 150f, 125f, "125 percent")
        verifyRangeAndSetValue("Water", 25f, 150f, 75f, "75 percent")
        checkpoint("builder-conditions")
    }

    @Test
    fun sceneNativeActionsOpenAnInspectorAndAllowSelectionToBeCleared() {
        createPausedWorld()
        val scene = scene()
        val labels = scene.actionList.mapNotNull { it.label?.toString() }
        for (label in listOf("Inspect next animal", "Inspect previous animal", "Zoom in", "Zoom out", "Reset view")) {
            assertTrue("Missing native scene action $label: $labels", label in labels)
        }
        performSceneAction("Inspect next animal")
        awaitNode("Animal inspector close action") {
            matches(it, "Stop following") && it.isClickable && it.isVisibleToUser
        }
        awaitNode("Animal field-guide action") {
            it.contentDescription?.startsWith("Field guide:") == true && it.isVisibleToUser
        }
        val inspected = scene().stateDescription?.toString().orEmpty()
        assertTrue("Selected animal lacks energy metadata: $inspected", inspected.contains("Energy"))
        assertTrue("Selected animal lacks water metadata: $inspected", inspected.contains("Water"))
        record("inspected animal", scene())
        checkpoint("scene-after-inspect")
        verifyMotionPreferenceWhenRequested()
        performSceneAction("Inspect previous animal")
        awaitNode("Previous animal has native selected-state metadata") {
            hasAction(it, "Inspect next animal") && it.stateDescription?.toString().orEmpty() != inspected
        }
        performSceneAction("Stop inspecting animal")
        awaitNode("Selection cleared") {
            hasAction(it, "Inspect next animal") && it.stateDescription?.toString() == "No animal selected"
        }
        awaitAbsent("Inspector after native stop action") { matches(it, "Stop following") }
        scene().performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        awaitNode("Keyboard focus on the scene") { it.isFocused && hasAction(it, "Inspect next animal") }
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_SPACE)
        awaitNode("Keyboard activation opened the inspector") { matches(it, "Stop following") && it.isVisibleToUser }
        checkpoint("scene-after-keyboard")
    }

    @Test
    fun menuAndClimatePublishNamedSwitchesAndResourceChoiceState() {
        createPausedWorld()
        click("World menu")
        checkpoint("menu-open")
        val alerts = control("Wildlife alerts") { it.isCheckable }
        val originalAlerts = alerts.isChecked
        clickNode(alerts, "Wildlife alerts")
        awaitNode("Changed wildlife-alert state") {
            matches(it, "Wildlife alerts") && it.isCheckable && it.isChecked != originalAlerts
        }
        click("Wildlife alerts")
        awaitNode("Restored wildlife-alert state") {
            matches(it, "Wildlife alerts") && it.isChecked == originalAlerts
        }
        checkpoint("menu-alerts")
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        click("Climate")
        val drought = control("Drought") { it.isCheckable }
        assertFalse("Fixture unexpectedly starts in drought", drought.isChecked)
        clickNode(drought, "Drought")
        awaitNode("Enabled drought state") { matches(it, "Drought") && it.isChecked }
        click("Drought")
        awaitNode("Disabled drought state") { matches(it, "Drought") && !it.isChecked }
        val hundred = control("Water supply, 100 percent")
        assertTrue("Current resource choice has no selected state", isSelected(hundred))
        click("Water supply, 50 percent")
        awaitNode("Selected 50-percent water supply") {
            matches(it, "Water supply, 50 percent") && isSelected(it)
        }
        awaitNode("Unselected 100-percent water supply") {
            matches(it, "Water supply, 100 percent") && !isSelected(it)
        }
        checkpoint("climate")
    }

    internal fun createPausedWorld() {
        click("Create an ecosystem")
        awaitNode("Environment stage") { isRadio(it, "African savanna") }
        click("Next")
        awaitNode("Wildlife stage") { it.text?.toString() == "Wildlife" }
        click("Next")
        awaitNode("Conditions stage") { it.text?.toString() == "Conditions" }
        click("Create world")
        click("Pause")
        awaitNode("Paused world") { matches(it, "Play") && it.isClickable }
        checkpoint("scene-before-inspect")
    }

    private fun verifyRangeAndSetValue(label: String, min: Float, max: Float, value: Float, state: String) {
        val slider = control(label) { it.rangeInfo != null }
        val range = slider.rangeInfo
        assertNotNull("$label has no native RangeInfo", range)
        assertEquals("$label minimum", min, range!!.min, 0.01f)
        assertEquals("$label maximum", max, range.max, 0.01f)
        assertTrue("$label cannot be adjusted through accessibility", slider.actionList.any {
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id
        })
        val arguments = Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value) }
        assertTrue("$label rejected native SetProgress", slider.performAction(
            AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, arguments,
        ))
        val changed = awaitNode("$label value and units updated") {
            matches(it, label) && it.stateDescription?.toString() == state && it.rangeInfo?.current == value
        }
        record("adjusted $label", changed)
    }

    private fun radio(name: String, forward: Boolean = true): AccessibilityNodeInfo {
        repeat(8) {
            nodes().firstOrNull { isRadio(it, name) && it.isVisibleToUser }?.let { return it }
            nodes().firstOrNull { isRadio(it, name) }?.performAction(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id,
            )
            val direction = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            val container = nodes()
                .firstOrNull { node -> node.isScrollable && node.actionList.any { it.id == direction } }
                ?: return awaitNode("Radio choice $name") { isRadio(it, name) }
            container.performAction(direction)
            SystemClock.sleep(150)
        }
        return awaitNode("Visible radio choice $name") { isRadio(it, name) && it.isVisibleToUser }
    }

    private fun isRadio(node: AccessibilityNodeInfo, name: String): Boolean =
        (node.isCheckable || node.stateDescription?.toString() in listOf("Selected", "Not selected")) &&
            hasRadioRole(node) && subtreeText(node).contains(name, ignoreCase = true)

    private fun hasRadioRole(node: AccessibilityNodeInfo): Boolean =
        node.className?.toString()?.contains("RadioButton") == true ||
            (0 until node.childCount).any { index -> node.getChild(index)?.let(::hasRadioRole) == true }

    private fun isSelected(node: AccessibilityNodeInfo): Boolean =
        node.isSelected || (node.isCheckable && node.isChecked)

    private fun scene(): AccessibilityNodeInfo =
        awaitNode("Accessible world scene") { hasAction(it, "Inspect next animal") }

    private fun performSceneAction(label: String) {
        val node = scene()
        val action = node.actionList
            .firstOrNull { it.label?.toString() == label && it.id != AccessibilityNodeInfo.ACTION_CLICK }
        assertNotNull("Missing custom native action $label", action)
        assertTrue("Native action $label returned false", node.performAction(action!!.id))
    }

    private fun hasAction(node: AccessibilityNodeInfo, label: String): Boolean =
        node.actionList.any { it.label?.toString() == label }

    internal fun click(label: String) = clickNode(control(label) { it.isClickable && it.isEnabled }, label)

    internal fun control(
        label: String,
        predicate: (AccessibilityNodeInfo) -> Boolean = { true },
    ): AccessibilityNodeInfo {
        repeat(10) {
            val visible = nodes().firstOrNull { matches(it, label) && predicate(it) && it.isVisibleToUser }
            if (visible != null) return visible
            val candidate = nodes().firstOrNull { matches(it, label) && predicate(it) }
            val show = AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id
            val shown = candidate?.performAction(show) == true
            if (!shown) {
                nodes().firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            }
            SystemClock.sleep(150)
        }
        return awaitNode("Visible $label") { matches(it, label) && predicate(it) && it.isVisibleToUser }
    }

    private fun clickNode(node: AccessibilityNodeInfo, label: String) {
        record("click $label", node)
        assertTrue("Native click failed for $label", node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun matches(node: AccessibilityNodeInfo, label: String): Boolean =
        node.contentDescription?.toString() == label || node.text?.toString() == label ||
            ((node.isClickable || node.isCheckable || node.rangeInfo != null) &&
                (0 until node.childCount).any { index -> node.getChild(index)?.let { matches(it, label) } == true })

    private fun awaitNode(description: String, predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 15_000
        do {
            nodes().firstOrNull(predicate)?.let { return it }
            SystemClock.sleep(100)
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError("Timed out waiting for $description\n" + nodes().joinToString("\n") { describe(it) })
    }

    private fun awaitAbsent(description: String, predicate: (AccessibilityNodeInfo) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        do {
            if (nodes().none(predicate)) return
            SystemClock.sleep(100)
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError(
            "Timed out waiting for absence of $description\n" + nodes().joinToString("\n") { describe(it) },
        )
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
        val root = automation.rootInActiveWindow ?: return emptyList()
        if (root.packageName?.toString() != instrumentation.targetContext.packageName) return emptyList()
        val result = ArrayList<AccessibilityNodeInfo>()
        fun collect(node: AccessibilityNodeInfo) {
            result += node
            for (index in 0 until node.childCount) node.getChild(index)?.let(::collect)
        }
        collect(root)
        return result
    }

    private fun subtreeText(node: AccessibilityNodeInfo): String = buildString {
        append(node.text?.toString().orEmpty())
        append(' ')
        append(node.contentDescription?.toString().orEmpty())
        for (index in 0 until node.childCount) node.getChild(index)?.let { append(' '); append(subtreeText(it)) }
    }

    private fun record(checkpoint: String, node: AccessibilityNodeInfo) {
        instrumentation.sendStatus(0, Bundle().apply { putString("stream", "AX $checkpoint: ${describe(node)}\n") })
    }

    private fun verifyMotionPreferenceWhenRequested() {
        val mode = InstrumentationRegistry.getArguments().getString("motionMode") ?: return
        require(mode == "normal" || mode == "reduced")
        val preference = android.provider.Settings.Global.getFloat(
            instrumentation.targetContext.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        assertEquals("Unexpected runtime motion setting", mode == "reduced", preference == 0f)
        SystemClock.sleep(5000)
        var top = 0
        instrumentation.runOnMainSync {
            top = activity?.window?.decorView?.rootWindowInsets
                ?.getInsets(android.view.WindowInsets.Type.statusBars())?.top ?: 0
        }
        val first = checkNotNull(automation.takeScreenshot())
        SystemClock.sleep(1200)
        val second = checkNotNull(automation.takeScreenshot())
        try {
            assertEquals(first.width, second.width)
            assertEquals(first.height, second.height)
            val width = first.width
            val height = first.height - top
            val before = IntArray(width * height)
            val after = IntArray(width * height)
            first.getPixels(before, 0, width, 0, top, width, height)
            second.getPixels(after, 0, width, 0, top, width, height)
            val changed = before.indices.count { before[it] != after[it] }
            instrumentation.sendStatus(0, Bundle().apply {
                putString("stream", "NATIVE_MOTION mode=$mode preference=$preference changed_pixels=$changed\n")
            })
            if (mode == "reduced") assertEquals("Paused reduced-motion scene still animates", 0, changed)
            else assertTrue("Normal motion positive control did not animate", changed > 0)
        } finally {
            first.recycle()
            second.recycle()
        }
    }

    internal fun checkpoint(name: String) {
        val root = awaitNode("App-owned native window for $name") {
            it.parent == null && it.packageName?.toString() == instrumentation.targetContext.packageName
        }
        val scale = instrumentation.targetContext.resources.configuration.fontScale
        val base = instrumentation.targetContext.getExternalFilesDir("native-ax") ?: File(
            instrumentation.targetContext.filesDir, "native-ax",
        )
        val directory = File(base, "font-$scale")
        check(directory.exists() || directory.mkdirs())
        val prefix = "${testName.methodName ?: "native-workflow"}-$name"
        val bitmap = checkNotNull(automation.takeScreenshot()) { "Native screenshot unavailable for $name" }
        try {
            File(directory, "$prefix.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
        val writer = StringWriter()
        val xml = Xml.newSerializer()
        xml.setOutput(writer)
        xml.startDocument("UTF-8", true)
        xml.startTag(null, "hierarchy")
        fun append(node: AccessibilityNodeInfo) {
            xml.startTag(null, "node")
            xml.attribute(null, "package", node.packageName?.toString().orEmpty())
            xml.attribute(null, "class", node.className?.toString().orEmpty())
            xml.attribute(null, "text", node.text?.toString().orEmpty())
            xml.attribute(null, "content-desc", node.contentDescription?.toString().orEmpty())
            xml.attribute(null, "state-description", node.stateDescription?.toString().orEmpty())
            xml.attribute(null, "checked", node.isChecked.toString())
            xml.attribute(null, "checkable", node.isCheckable.toString())
            xml.attribute(null, "selected", node.isSelected.toString())
            xml.attribute(null, "clickable", node.isClickable.toString())
            xml.attribute(null, "visible", node.isVisibleToUser.toString())
            xml.attribute(null, "bounds", Rect().also(node::getBoundsInScreen).toShortString())
            node.rangeInfo?.let {
                xml.attribute(null, "range", "${it.min}..${it.max}")
                xml.attribute(null, "value", it.current.toString())
            }
            for (action in node.actionList) {
                xml.startTag(null, "action")
                xml.attribute(null, "id", action.id.toString())
                xml.attribute(null, "label", action.label?.toString().orEmpty())
                xml.endTag(null, "action")
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(::append)
            xml.endTag(null, "node")
        }
        append(root)
        xml.endTag(null, "hierarchy")
        xml.endDocument()
        File(directory, "$prefix.xml").writeText(writer.toString())
        instrumentation.sendStatus(0, Bundle().apply {
            putString("stream", "AX checkpoint ${directory.absolutePath}/$prefix\n")
        })
    }

    private fun describe(node: AccessibilityNodeInfo): String {
        val bounds = Rect().also(node::getBoundsInScreen)
        val range = node.rangeInfo?.let { "${it.min}..${it.max},current=${it.current}" }.orEmpty()
        return "class=${node.className} text=${node.text} label=${node.contentDescription} " +
            "state=${node.stateDescription} checkable=${node.isCheckable} checked=${node.isChecked} " +
            "selected=${node.isSelected} " +
            "enabled=${node.isEnabled} visible=${node.isVisibleToUser} bounds=$bounds range=$range " +
            "actions=${node.actionList.map { it.id to it.label }}"
    }
}
