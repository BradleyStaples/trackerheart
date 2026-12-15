package com.trackerheart.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceIconsTest {

    @Test
    fun iconStateFillsUpToValueAndDisablesBeyondMax() {
        val states = (1..12).map { iconState(it, value = 3, max = 8) }
        assertEquals(List(3) { IconState.Filled }, states.take(3))
        assertEquals(List(5) { IconState.Empty }, states.subList(3, 8))
        assertEquals(List(4) { IconState.Disabled }, states.drop(8))
    }

    @Test
    fun iconStateDisablesEveryIconWhenMaxIsZero() {
        assertTrue((1..12).all { iconState(it, value = 0, max = 0) == IconState.Disabled })
    }

    @Test
    fun zeroIconIsFilledOnlyAtZero() {
        assertEquals(IconState.Filled, zeroIconState(0))
        assertEquals(IconState.Empty, zeroIconState(1))
    }

    @Test
    fun editableLinesPutSevenToTwelveOnTheSecondLine() {
        assertEquals(listOf((0..6).toList(), (7..12).toList()), editableLines(12))
        assertEquals(listOf((0..6).toList()), editableLines(6))
    }

    @Test
    fun readOnlyLinesWrapAfterTheSixthIconWithNoZero() {
        assertEquals(listOf((1..6).toList(), (7..12).toList()), readOnlyLines(12))
        assertEquals(listOf((1..6).toList()), readOnlyLines(6))
    }

    @Test
    fun sevenIconsFitOnA360dpPhoneWithPadding() {
        val available = 360.dp - 16.dp * 2
        val cell = editableCellSize(available)
        assertTrue(cell * EDITABLE_COLUMNS <= available)
        assertEquals(328f / 7, cell.value, 0.001f)
    }

    @Test
    fun cellsStopGrowingAt48dp() {
        assertEquals(48.dp, editableCellSize(412.dp - 32.dp))
        assertEquals(48.dp, editableCellSize(Dp.Infinity))
        assertEquals(28.dp, editableIconSize(48.dp))
    }

    @Test
    fun loweringMaxBelowTheValueLowersTheValue() {
        assertEquals(4, valueForMax(value = 6, max = 4))
        assertEquals(3, valueForMax(value = 3, max = 8))
        assertEquals(0, valueForMax(value = 5, max = 0))
    }
}
