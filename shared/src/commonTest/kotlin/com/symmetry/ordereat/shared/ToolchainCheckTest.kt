package com.symmetry.ordereat.shared

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ToolchainCheckTest {
    @Test
    fun countsInOrder() = runTest {
        assertEquals(listOf(1, 2, 3), ToolchainCheck().countTo(3).toList())
    }
}
