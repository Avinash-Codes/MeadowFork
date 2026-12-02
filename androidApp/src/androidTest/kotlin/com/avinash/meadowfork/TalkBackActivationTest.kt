package com.avinash.meadowfork

import android.app.UiAutomation
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

@SdkSuppress(minSdkVersion = 30)
class TalkBackActivationTest {
    private val fixture = NativeAccessibilityTest()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val automation
        get() = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private val manager
        get() = instrumentation.targetContext.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    private var opened = false

    @Before
    fun openAReaderFixture() {
        val talkBack = manager.getEnabledAccessibilityServiceList(-1).any {
            it.resolveInfo.serviceInfo.packageName == "com.google.android.marvin.talkback"
        }
        assumeTrue(
            "Enable TalkBack and touch exploration for this reader workflow",
            talkBack && manager.isTouchExplorationEnabled,
        )
        fixture.openAnUnsavedFixtureWithoutChangingStoredWorlds()
        opened = true
        fixture.createPausedWorld()
    }

    @After
    fun preserveStoredWorlds() {
        if (opened) fixture.leaveTheSavedLibraryByteForByteUnchanged()
    }

    @Test
    fun theFocusedSceneSupportsNativeActivationWhileTalkBackIsEnabled() {
        val scene = awaitNode { node -> node.actionList.any { it.label?.toString() == "Inspect next animal" } }
        scene.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
        val focused = awaitNode {
            it.isAccessibilityFocused &&
                it.actionList.any { action -> action.label?.toString() == "Inspect next animal" }
        }
        assertTrue("Touch exploration stopped during the workflow", manager.isTouchExplorationEnabled)
        assertTrue(
            "Focused scene rejected its default activation",
            focused.performAction(AccessibilityNodeInfo.ACTION_CLICK),
        )
        awaitNode { it.contentDescription?.toString() == "Stop following" && it.isVisibleToUser }
        val selected = awaitNode {
            val state = it.stateDescription?.toString().orEmpty()
            state.contains("Energy") && state.contains("Water")
        }
        instrumentation.sendStatus(0, Bundle().apply {
            putString("stream", "TALKBACK_NATIVE_ACTIVATION ${selected.stateDescription}\n")
        })
    }

    private fun awaitNode(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 15_000
        do {
            if (android.os.Build.VERSION.SDK_INT >= 33) automation.clearCache()
            val root = automation.rootInActiveWindow
            if (root?.packageName?.toString() == instrumentation.targetContext.packageName) {
                fun find(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                    if (predicate(node)) return node
                    for (index in 0 until node.childCount) {
                        node.getChild(index)?.let { child -> find(child)?.let { return it } }
                    }
                    return null
                }
                find(root)?.let { return it }
            }
            SystemClock.sleep(100)
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError("Native TalkBack focus or activation state did not arrive")
    }
}
