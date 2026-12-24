package dev.hyperkit.motion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenceGroupTest {
    private val keys = listOf(10, 20, 30)

    @Test fun membershipAloneUsesOnlyTheReveal() {
        assertFalse(retainedOrderChanged(emptyList(), keys))
        assertFalse(retainedOrderChanged(keys, keys.toList()))
        assertFalse(retainedOrderChanged(keys, listOf(5, 10, 30, 40)))
        assertFalse(retainedOrderChanged(keys, listOf(1, 2, 3)))
        assertFalse(retainedOrderChanged(keys, emptyList()))
    }

    @Test fun reorderSurvivesSimultaneousInsertionAndRemoval() {
        assertTrue(retainedOrderChanged(keys, keys.reversed()))
        assertTrue(retainedOrderChanged(keys, listOf(30, 15, 10)))
    }
}
