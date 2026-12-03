package com.avinash.meadowfork

import android.annotation.TargetApi
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.filters.SdkSuppress
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@TargetApi(30)
@SdkSuppress(minSdkVersion = 30)
class LessonAccessibilityTest {
    private val fixture = NativeAccessibilityTest()

    @Before
    fun openTheLesson() {
        fixture.openAnUnsavedFixtureWithoutChangingStoredWorlds()
        fixture.click("Guided")
        fixture.click("One meadow, two futures")
    }

    @After
    fun preserveSavedWorlds() = fixture.leaveTheSavedLibraryByteForByteUnchanged()

    @Test
    fun predictionChoicesForkBranchesAndTimelineRemainReachable() {
        fixture.click("Sheep: More")
        fixture.click("Ready grass: Less")
        fixture.checkpoint("lesson-predictions")
        fixture.click("Remove wolves in a copy")
        fixture.click("With wolves")
        fixture.click("Wolves removed")
        val slider = fixture.control("Simulation day") { it.rangeInfo != null }
        assertEquals(28f, slider.rangeInfo!!.min, 0.01f)
        assertEquals(98f, slider.rangeInfo!!.max, 0.01f)
        assertTrue(slider.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,
            Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, 63f) }))
        val deadline = SystemClock.uptimeMillis() + 10_000
        var changed = fixture.control("Simulation day") { it.rangeInfo != null }
        while (changed.rangeInfo!!.current != 63f && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(100)
            changed = fixture.control("Simulation day") { it.rangeInfo != null }
        }
        assertEquals(63f, changed.rangeInfo!!.current, 0.01f)
        assertEquals("Day 63 of 98", changed.stateDescription?.toString())
        fixture.checkpoint("lesson-comparison")
    }
}
