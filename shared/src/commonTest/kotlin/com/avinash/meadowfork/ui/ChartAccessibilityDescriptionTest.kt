package com.avinash.meadowfork.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class ChartAccessibilityDescriptionTest {
    @Test
    fun comparisonNamesItsUnitsAndSummarizesTheActualBranchSamples() {
        assertEquals(
            "Grass in tonnes, days 13 to 15. Original: 9 to 6, range 2 to 9. Changed: 4 to 1, range 1 to 7.",
            comparisonChartDescription("Grass in tonnes", 13, 15, listOf(9, 2, 6), listOf(4, 7, 1)),
        )
    }

    @Test
    fun missingDailySamplesAreNotReportedAsZeroAnimals() {
        assertEquals(
            "Lions. No daily samples yet.",
            comparisonChartDescription("Lions", 4, 4, emptyList(), emptyList()),
        )
        assertEquals(
            "Lions, days 4 to 5. Original: no daily samples. Changed: 2 to 5, range 2 to 5.",
            comparisonChartDescription("Lions", 4, 5, emptyList(), listOf(2, 5)),
        )
    }
}
