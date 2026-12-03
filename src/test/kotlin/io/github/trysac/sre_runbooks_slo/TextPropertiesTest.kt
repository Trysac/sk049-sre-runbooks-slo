package io.github.trysac.sre_runbooks_slo

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.DoubleRange
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for burn-rate math and text normalization invariants.
 */
class TextPropertiesTest {
    @Property
    fun normalizedTextHasNoSurroundingWhitespace(
        @ForAll sample: String,
    ) {
        if (sample.isBlank()) return
        val result = Text.normalize(sample)
        assertEquals(result.trim(), result)
        assertEquals(result.lowercase(), result)
    }

    @Property
    fun burnRateThresholdScalesMonotonicallyWithFactor(
        @ForAll @DoubleRange(min = 0.9, max = 0.99999) objective: Double,
    ) {
        val tTicket = BurnRateGenerator.thresholdFor(objective, 1.0)
        val tSlow = BurnRateGenerator.thresholdFor(objective, 6.0)
        val tFast = BurnRateGenerator.thresholdFor(objective, 14.4)
        assertTrue(tTicket > 0.0)
        assertTrue(tSlow > tTicket)
        assertTrue(tFast > tSlow)
    }
}
