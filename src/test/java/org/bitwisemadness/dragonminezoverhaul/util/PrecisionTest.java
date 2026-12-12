package org.bitwisemadness.dragonminezoverhaul.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Pins the rounding behaviour the resource precision mixin delegates to.
 *
 * <p>The stock-parity case (step 0.25) is load-bearing: the gametest asserts
 * the same numbers through the live mixin, so a drift between this suite and
 * DragonMineZ' original {@code round(v * 4) / 4} shows up in both places.</p>
 */
class PrecisionTest {

    @Test
    void stockQuarterStepMatchesDmzRounding() {
        assertEquals(12.25F, Precision.roundToStep(12.34F, 0.25D), 1.0E-6F);
        assertEquals(12.50F, Precision.roundToStep(12.38F, 0.25D), 1.0E-6F);
        assertEquals(0.00F, Precision.roundToStep(0.12F, 0.25D), 1.0E-6F);
        assertEquals(-1.25F, Precision.roundToStep(-1.30F, 0.25D), 1.0E-6F);
    }

    @Test
    void zeroStepPassesRawValuesThrough() {
        assertEquals(12.34F, Precision.roundToStep(12.34F, 0.0D), 0.0F);
        assertEquals(12.34F, Precision.roundToStep(12.34F, -1.0D), 0.0F);
    }

    @Test
    void finerStepsKeepMorePrecision() {
        assertEquals(12.35F, Precision.roundToStep(12.34F, 0.05D), 1.0E-6F);
        assertEquals(12.34F, Precision.roundToStep(12.34F, 0.01D), 1.0E-6F);
    }

    @Test
    void stepNeverReturnsNaNOrGrowsTheValue() {
        float rounded = Precision.roundToStep(0.001F, 0.25D);
        assertEquals(0.0F, rounded, 1.0E-6F);
        assertEquals(100.0F, Precision.roundToStep(100.0F, 0.25D), 1.0E-6F);
    }
}
