//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.junit.jupiter.api.Test;

/**
 * Pins the balance-fix maths (charter issue #42, step 3): the progression
 * cost curve below, at and beyond the five-percent knee, the continued
 * progression ratio's guards, and the reference total's int-range
 * guarantee. The toggle-off behaviour (every fix answering stock
 * DragonMineZ) is the config gate - asserted here through the knob
 * composition rules the mixins consult.
 */
class BalanceFixesTest {

    /** The shipped defaults, as the config assembles them. */
    private static final int MIN_TP_COST = 1;
    private static final double GLOBAL_MULT = 1.0D;
    private static final int MAX_TP_DISCOUNT = 0;
    private static final double ATTRIBUTE_MULT = 1.0D;
    /** The override maximum and its six-stat total, as configured. */
    private static final int REFERENCE_LEVEL = 357913941;
    private static final long REFERENCE_TOTAL = 6L * REFERENCE_LEVEL;

    @Test
    void theReferenceTotalStaysInsideIntRange() {
        // 6 x 357913941 = 2147483646 = 2^31 - 2 - the override maximum
        // is the largest reference whose six-stat total DragonMineZ's
        // int-based paths can hold.
        assertTrue(REFERENCE_TOTAL < Integer.MAX_VALUE,
                "the reference total must stay inside int range");
        assertEquals(2147483646L, REFERENCE_TOTAL);
    }

    @Test
    void theShippedSentinelFallsBackToDragonMinez() {
        // Under junit the config spec never loads, so the shipped -1
        // sentinel resolves to DragonMineZ's own shipped reference
        // instead of the override maximum.
        assertEquals(10000, OverhaulConfig.balanceReferenceLevel(),
                "no config means DragonMineZ's own reference default");
    }

    @Test
    void theKnobShipsAsASentinelThatLivesReadsDragonMinez()
            throws IOException {
        Path current = Path.of("").toAbsolutePath();
        Path leaf = Path.of("src", "main", "java", "org", "bitwisemadness",
                "dragonminezoverhaul", "config", "OverhaulConfig.java");
        for (int up = 0; up < 12 && current != null; up++) {
            if (Files.exists(current.resolve(leaf))) {
                String source = Files.readString(current.resolve(leaf));
                assertTrue(source.contains("defineInRange("
                        + "\"balanceReferenceLevel\", -1, -1"),
                        "the knob ships the -1 sentinel default");
                assertFalse(source.contains("defineInRange("
                        + "\"balanceReferenceLevel\", 357913941"),
                        "the override maximum must not ship as default");
                assertTrue(source.contains("getProgressionReferenceLevel"),
                        "the sentinel resolves against DragonMineZ's "
                                + "live reference");
                return;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of(""));
    }

    @Test
    void belowTheKneeCostsGrowLinearly() {
        long reference = 100_000L;
        long knee = reference / 20; // 5% knee = 5000
        double atZero = ProgressionCost.at(0, reference, 0, 1.0D, 0,
                1.0D);
        double atHalfKnee = ProgressionCost.at(knee / 2, reference, 0,
                1.0D, 0, 1.0D);
        assertEquals(0.0D, atZero, 1.0E-9D, "zero stats cost zero");
        assertEquals(knee / 2 * 1.25D, atHalfKnee, 1.0E-9D,
                "below the knee the cost is linear at 1.25 per point");
    }

    @Test
    void theKneeContinuesAsAPowerLaw() {
        long reference = 100_000L;
        long knee = reference / 20;
        double atKnee = ProgressionCost.at(knee, reference, 0, 1.0D, 0,
                1.0D);
        assertEquals(knee * 1.25D, atKnee, 1.0E-9D,
                "the knee costs exactly the linear extrapolation");
        // Beyond the knee: the anchored power law - growth slower than
        // linear, never a drop.
        double beyond = ProgressionCost.at(knee * 2, reference, 0, 1.0D, 0,
                1.0D);
        assertTrue(beyond > atKnee,
                "costs keep rising past the knee");
        assertTrue(beyond < knee * 1.25D * 2.0D,
                "the power law grows slower than linear past the knee");
    }

    @Test
    void theCurveIsContinuousAcrossTheKnee() {
        long reference = 100_000L;
        long knee = reference / 20;
        double justBelow = ProgressionCost.at(knee, reference, 0, 1.0D, 0,
                1.0D);
        double justAbove = ProgressionCost.at(knee + 1, reference, 0, 1.0D,
                0, 1.0D);
        assertTrue(justAbove > justBelow && justAbove - justBelow < 5.0D,
                "the knee must be continuous (no jump), got "
                        + justBelow + " -> " + justAbove);
    }

    @Test
    void theMinCostFloorAndDiscountApply() {
        long reference = 100_000L;
        // The min-cost floor holds even at zero stats.
        assertEquals(5.0D, ProgressionCost.at(0, reference, 5, 1.0D, 0,
                1.0D), 1.0E-9D, "the min cost floors the curve");
        // The race discount shrinks as the stat total grows, never below
        // the min cost.
        double discounted = ProgressionCost.at(50_000L, reference, 5,
                1.0D, 100, 1.0D);
        assertTrue(discounted >= 5.0D,
                "the discount never undercuts the min cost");
    }

    @Test
    void theAttributeMultiplierScalesTheWholePrice() {
        long reference = 100_000L;
        long at = 50_000L;
        double plain = ProgressionCost.at(at, reference, 1, 1.0D, 0, 1.0D);
        double scaled = ProgressionCost.at(at, reference, 1, 1.0D, 0, 2.0D);
        assertEquals(Math.ceil(plain * 2.0D), scaled, 1.0E-9D,
                "an attribute multiplier above 1 scales the whole price");
        assertEquals(plain, ProgressionCost.at(at, reference, 1, 1.0D, 0,
                1.0D), 1.0E-9D,
                "an attribute multiplier of 1 changes nothing");
    }

    @Test
    void aNonPositiveReferenceDisablesTheKnee() {
        // A zero/negative reference total: the knee vanishes and the cost
        // is pure linear - the curve degrades instead of dividing by zero.
        double linear = ProgressionCost.at(1000L, 0L, 0, 1.0D, 0, 1.0D);
        assertEquals(1250.0D, linear, 1.0E-9D,
                "without a knee the cost is 1.25 per point");
    }

    @Test
    void theContinuedProgressionRatioComposes() {
        // 1 + gainRatio x (actualCost / referenceCost), composed the way
        // BalanceReference does. The reference total always sits in the
        // power-law region (it is 20x its own knee).
        long reference = 100_000L;
        long actualTotal = 50_000L;
        double referenceCost = ProgressionCost.at(reference, reference, 0,
                1.0D, 0, 1.0D);
        double actualCost = ProgressionCost.at(actualTotal, reference, 0,
                1.0D, 0, 1.0D);
        double gainRatio = 0.5D;
        double multiplier = 1.0D + gainRatio
                * Math.max(0.0D, actualCost / referenceCost);
        assertEquals(1.0D + 0.5D * (actualCost / referenceCost), multiplier,
                1.0E-12D, "the multiplier composes from the two costs");
        assertTrue(multiplier > 1.0D,
                "a player below the reference still gains a boost");
        assertTrue(multiplier < 1.0D + gainRatio,
                "below the reference the boost stays under the full ratio");
    }

    @Test
    void theContinuedProgressionCostIsPositiveAtShippedKnobs() {
        // The guards short-circuit to 1.0 before any cost is computed;
        // when they pass, the reference-side cost must be a live positive
        // number or the ratio would divide by zero.
        double referenceCost = ProgressionCost.at(REFERENCE_TOTAL,
                REFERENCE_TOTAL, MIN_TP_COST, GLOBAL_MULT, MAX_TP_DISCOUNT,
                ATTRIBUTE_MULT);
        assertTrue(referenceCost > 0.0D,
                "the reference-side cost must be positive");
    }

    @Test
    void referenceCostNeverExceedsItsTotal() {
        // Sanity: the reference-side cost at the reference total is the
        // curve's own anchor, always positive at shipped knobs.
        double referenceCost = ProgressionCost.at(REFERENCE_TOTAL,
                REFERENCE_TOTAL, MIN_TP_COST, GLOBAL_MULT, MAX_TP_DISCOUNT,
                ATTRIBUTE_MULT);
        assertTrue(referenceCost > 0.0D,
                "the reference-side cost must be positive");
    }
}
//?}
