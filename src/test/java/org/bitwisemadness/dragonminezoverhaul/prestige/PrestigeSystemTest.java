//? if forge {
package org.bitwisemadness.dragonminezoverhaul.prestige;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dmzrevamp.revamp.prestige.PrestigeSystem;
import org.junit.jupiter.api.Test;

/**
 * Prestige's pure math (issue #1 WP5): the multiplier fold, the level
 * rule with its {@code maxValue > 1} guard and the knob override, the
 * attribute-point conversion clamps, and DragonMineZ's own award
 * truncation. Every method under test takes plain inputs, so the suite
 * runs on a bare classpath without touching the config or the loader.
 */
class PrestigeSystemTest {

    private static final double EPSILON = 1.0E-9;

    @Test
    void theMultiplierFoldIsOnePlusCountTimesBonus() {
        assertEquals(1.0D, PrestigeSystem.fromCount(0, 1.0D), EPSILON,
                "no prestiges is neutral");
        assertEquals(2.0D, PrestigeSystem.fromCount(1, 1.0D), EPSILON,
                "the default TP knob doubles per prestige");
        assertEquals(1.3D, PrestigeSystem.fromCount(3, 0.1D), EPSILON,
                "the default scale knob compounds linearly");
        assertEquals(1.0D, PrestigeSystem.fromCount(-5, 1.0D), EPSILON,
                "a negative count floors at zero");
        assertEquals(1.0D, PrestigeSystem.fromCount(2, -0.5D), EPSILON,
                "a negative knob floors at zero");
    }

    @Test
    void theLevelRuleFollowsTheCapWithItsGuard() {
        assertTrue(PrestigeSystem.eligible(100, 0, 100),
                "the capped level passes the cap");
        assertFalse(PrestigeSystem.eligible(99, 0, 100),
                "one level short fails");
        assertFalse(PrestigeSystem.eligible(1, 0, 1),
                "maxValue <= 1 is never a real cap (the guard)");
        assertFalse(PrestigeSystem.eligible(1, 0, 0),
                "a missing cap is never a real cap");
        assertTrue(PrestigeSystem.eligible(5, 5, 999),
                "the knob overrides the cap");
        assertFalse(PrestigeSystem.eligible(4, 5, 999),
                "the knob threshold is inclusive from above");
        assertTrue(PrestigeSystem.eligible(10, 10, 1),
                "an explicit knob survives a broken DMZ cap");
    }

    @Test
    void theAttributeConversionFloorsAndClamps() {
        assertEquals(5, PrestigeSystem.convertedAttributePoints(100, 0.05D),
                "the default share of 100 distributed stats");
        assertEquals(0, PrestigeSystem.convertedAttributePoints(10, 0.05D),
                "the floor keeps sub-point shares at zero");
        assertEquals(0, PrestigeSystem.convertedAttributePoints(0, 0.5D),
                "nothing distributed converts nothing");
        assertEquals(100, PrestigeSystem.convertedAttributePoints(100, 2.0D),
                "the share clamps to the whole distribution");
        assertEquals(0, PrestigeSystem.convertedAttributePoints(100, -1.0D),
                "a negative share clamps to zero");
        assertEquals(0, PrestigeSystem.convertedAttributePoints(-5, 0.5D),
                "a negative distribution floors at zero");
        assertEquals(Integer.MAX_VALUE,
                PrestigeSystem.convertedAttributePoints(Long.MAX_VALUE, 1.0D),
                "the result saturates instead of wrapping");
    }

    @Test
    void theAwardFoldTruncatesLikeDragonMineZ() {
        assertEquals(100, PrestigeSystem.foldAward(100, 1.0D),
                "a neutral multiplier passes through byte-identical");
        assertEquals(200, PrestigeSystem.foldAward(100, 2.0D),
                "the default TP knob doubles the award");
        assertEquals(151, PrestigeSystem.foldAward(101, 1.5D),
                "the d2i narrowing truncates toward zero");
        assertEquals(0, PrestigeSystem.foldAward(0, 2.0D),
                "nothing awarded stays nothing");
        assertEquals(-5, PrestigeSystem.foldAward(-5, 2.0D),
                "a non-positive award is left alone");
        assertEquals(Integer.MAX_VALUE,
                PrestigeSystem.foldAward(Integer.MAX_VALUE, 2.0D),
                "the result saturates instead of wrapping");
    }

    @Test
    void theDifficultyDisplayRoundsLikeDragonMineZ() {
        assertEquals(1.23D, PrestigeSystem.roundedDifficultyValue(1.23456D),
                "two decimals, rounded");
        assertEquals(2.0D, PrestigeSystem.roundedDifficultyValue(2.0D),
                "an exact value survives");
        assertEquals(1.0D, PrestigeSystem.roundedDifficultyValue(Double.NaN),
                "not-finite reads as neutral");
        assertEquals(1.0D,
                PrestigeSystem.roundedDifficultyValue(Double.POSITIVE_INFINITY),
                "infinity reads as neutral too");
    }

    @Test
    void theNeutralFoldIsTheIdentityEverywhere() {
        for (int gain = 0; gain < 50; gain++) {
            assertEquals(gain, PrestigeSystem.foldAward(gain, 1.0D),
                    "every cell of the neutral column passes through ("
                            + gain + ")");
        }
        assertFalse(PrestigeSystem.eligible(1, 0, 1),
                "the guard answer is stable for the gametest premise");
    }
}
//?}
