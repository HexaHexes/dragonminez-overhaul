package org.bitwisemadness.dragonminezoverhaul.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Unit suite for the no-cap curve (overhaul#1 WP3): full base at zero,
 * the knee halves it (steepness-adjusted), decay is monotonic and
 * asymptotic - no cap anywhere.
 */
class NoCapCurveTest {

    private static final double EPSILON = 1.0E-9D;

    @Test
    void fullBaseAtZeroAndHalfAtTheKnee() {
        assertEquals(10.0D, NoCapCurve.apply(10.0D, 0.0D, 1.5D, 100.0D), EPSILON,
                "an untouched value must yield the full base");
        assertEquals(10.0D / Math.pow(2.0D, 1.5D),
                NoCapCurve.apply(10.0D, 100.0D, 1.5D, 100.0D), EPSILON,
                "at the knee the yield must be base / 2^exponent");
        assertEquals(10.0D, NoCapCurve.apply(10.0D, 50.0D, 0.0D, 100.0D), EPSILON,
                "exponent 0 means a flat, un-decayed yield");
    }

    @Test
    void decayIsMonotonicAndNeverCaps() {
        double previous = Double.MAX_VALUE;
        for (double value = 0.0D; value <= 10000.0D; value += 100.0D) {
            double yield = NoCapCurve.apply(10.0D, value, 1.5D, 100.0D);
            if (yield > previous) {
                throw new IllegalStateException("yield must never rise with the value");
            }
            if (yield <= 0.0D) {
                throw new IllegalStateException("yield must stay positive - no cap");
            }
            previous = yield;
        }
        double tiny = NoCapCurve.apply(10.0D, 1.0E9D, 1.5D, 100.0D);
        assertTrue(tiny > 0.0D && tiny < 0.001D,
                "a huge value must shrink the yield toward zero without reaching it");
    }

    @Test
    void guardsKeepTheCurveFinite() {
        assertEquals(0.0D, NoCapCurve.apply(0.0D, 0.0D, 1.5D, 100.0D), EPSILON,
                "a non-positive base disables the stream");
        assertEquals(0.0D, NoCapCurve.apply(-5.0D, 0.0D, 1.5D, 100.0D), EPSILON,
                "a negative base disables the stream");
        double floored = NoCapCurve.apply(10.0D, 10.0D, 1.5D, -3.0D);
        assertTrue(floored > 0.0D && !Double.isInfinite(floored)
                        && !Double.isNaN(floored),
                "a non-positive knee must floor instead of dividing by zero");
        double clamped = NoCapCurve.apply(10.0D, -7.0D, 1.5D, 100.0D);
        assertEquals(10.0D, clamped, EPSILON, "a negative value clamps to zero");
    }
}
