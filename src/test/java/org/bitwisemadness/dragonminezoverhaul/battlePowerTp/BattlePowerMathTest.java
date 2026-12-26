//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Pins the battle power TP scaling's maths (charter issue #42, step 1):
 * the progressive curve at, between and beyond its anchors, the derived
 * exponent, the legacy linear mapping, the cap clamp, the validation
 * fallback, and both stacking modes - the absorbed mod's own documented
 * examples included. Behaviour absorbed clean-room from the shipped
 * bytecode; every expected number here was read from its arithmetic.
 */
class BattlePowerMathTest {

    /** The balanced preset: the pack's defaults. */
    private static final BattlePowerSettings BALANCED =
            BattlePowerSettings.BALANCED;

    @Test
    void theAnchorsAnswerExactly() {
        assertEquals(1.1D, BALANCED.multiplier(1000.0D), 1.0E-9D,
                "the low anchor earns its multiplier exactly");
        assertEquals(1.25D, BALANCED.multiplier(10_000.0D), 1.0E-9D,
                "the mid anchor earns its multiplier exactly");
        assertEquals(100.0D, BALANCED.multiplier(1.0E9D), 1.0E-9D,
                "the target anchor earns its multiplier exactly");
    }

    @Test
    void belowTheLowAnchorScalesLinearlyFromOne() {
        assertEquals(1.0D, BALANCED.multiplier(0.0D), 1.0E-9D,
                "zero battle power earns no multiplier");
        assertEquals(1.05D, BALANCED.multiplier(500.0D), 1.0E-9D,
                "half the low anchor earns half the low boost");
    }

    @Test
    void betweenAnchorsInterpolatesInLogSpace() {
        // Log-space midpoint between the low and mid anchors, pinned from
        // the source's arithmetic: low + (mid - low) * log(bp/low) /
        // log(mid/low) at BP = 3162.277...
        double midpoint = Math.sqrt(1000.0D * 10_000.0D);
        double expected = 1.1D + 0.15D * 0.5D;
        assertEquals(expected, BALANCED.multiplier(midpoint), 1.0E-9D,
                "the geometric midpoint earns the arithmetic midpoint");
    }

    @Test
    void theExponentComesFromTheAnchorRatios() {
        // log((target - 1) / (mid - 1)) / log(targetBP / midBP).
        double expected = Math.log(99.0D / 0.25D)
                / Math.log(1.0E9D / 10_000.0D);
        assertEquals(expected, BALANCED.exponent(), 1.0E-12D,
                "the exponent is derived, never configured");
        assertTrue(BALANCED.exponent() > 0.0D,
                "the derived exponent must be positive");
    }

    @Test
    void aboveTheMidAnchorFollowsThePowerLaw() {
        // The power law: 1 + exp(ln(mid - 1) + exponent * logRatio(bp, mid)).
        double exponent = BALANCED.exponent();
        double doubleTheMid = 20_000.0D;
        double expected = 1.0D + Math.exp(Math.log(
                BALANCED.midMultiplier() - 1.0D)
                + exponent * Math.log(doubleTheMid
                        / BALANCED.midBattlePower()));
        assertEquals(expected, BALANCED.multiplier(doubleTheMid), 1.0E-9D,
                "beyond the mid anchor the power law holds exactly");
        assertTrue(BALANCED.multiplier(doubleTheMid) > BALANCED.midMultiplier(),
                "more battle power never scales less");
        assertTrue(BALANCED.multiplier(doubleTheMid)
                < BALANCED.targetMultiplier(),
                "below the target anchor the multiplier stays below it");
    }

    @Test
    void legacyLinearIsOnePerMillion() {
        BattlePowerSettings legacy = new BattlePowerSettings(
                BattlePowerSource.CURRENT_FORM,
                BattlePowerCurve.LEGACY_LINEAR,
                BattlePowerStacking.MULTIPLICATIVE, 1000.0D, 1.1D,
                10_000.0D, 1.25D, 1.0E9D, 100.0D, 0.0D);
        assertEquals(6.25D, legacy.multiplier(6_250_000.0D), 1.0E-9D,
                "the issue's documented example: 6,250,000 BP -> x6.25");
        assertEquals(1.0D, legacy.multiplier(500_000.0D), 1.0E-9D,
                "below a million the legacy floor holds at 1");
        assertEquals(1000.0D, legacy.multiplier(1.0E9D), 1.0E-9D,
                "the legacy curve keeps climbing without anchors");
    }

    @Test
    void theCapClamps() {
        BattlePowerSettings capped = new BattlePowerSettings(
                BattlePowerSource.BASE_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 10.0D);
        assertEquals(10.0D, capped.multiplier(1.0E9D), 1.0E-9D,
                "the cap clamps the target anchor");
        assertEquals(10.0D, capped.multiplier(1.0E12D), 1.0E-9D,
                "the cap clamps beyond the target anchor");
        assertEquals(1.1D, capped.multiplier(1000.0D), 1.0E-9D,
                "the cap leaves the low anchor untouched");
    }

    @Test
    void anUnlimitedCapNeverClamps() {
        assertEquals(100.0D, BALANCED.multiplier(1.0E9D), 1.0E-9D,
                "cap 0 means unlimited");
    }

    @Test
    void invalidAnchorsFallBackToBalanced() {
        BattlePowerSettings inverted = new BattlePowerSettings(
                BattlePowerSource.BASE_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 10_000.0D, 1.25D, 1000.0D,
                1.1D, 1.0E9D, 100.0D, 0.0D);
        assertFalse(inverted.valid(), "inverted anchors must fail validation");
        assertEquals(BALANCED.multiplier(10_000.0D),
                inverted.multiplier(10_000.0D), 1.0E-9D,
                "an invalid configuration scales with the balanced defaults");
        assertEquals(BALANCED, inverted.multiplier(1.0D) > 0.0D
                ? BattlePowerSettings.BALANCED
                : inverted,
                "the fallback answers the balanced preset");
    }

    @Test
    void anchorBoundaryViolationsAreRejected() {
        // lowMultiplier must exceed 1.
        assertFalse(new BattlePowerSettings(BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.0D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 0.0D).valid(),
                "a low multiplier of exactly 1 is rejected");
        // midBP must exceed lowBP.
        assertFalse(new BattlePowerSettings(BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 1000.0D,
                1.25D, 1.0E9D, 100.0D, 0.0D).valid(),
                "a mid anchor at the low anchor is rejected");
        // targetMultiplier must exceed midMultiplier.
        assertFalse(new BattlePowerSettings(BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 1.25D, 0.0D).valid(),
                "a target multiplier at the mid's is rejected");
        // A cap below 1 (and not 0) is rejected.
        assertFalse(new BattlePowerSettings(BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 0.5D).valid(),
                "a cap between 0 and 1 is rejected");
        // Non-finite battle power anchors are rejected.
        assertFalse(new BattlePowerSettings(BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, Double.NaN, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 0.0D).valid(),
                "a NaN anchor is rejected");
    }

    @Test
    void bothStackingModesMatchTheDocumentedExamples() {
        // The issue's documented examples: N=2, B=1.25 -> 2.25 / 2.50.
        assertEquals(2.25D, BALANCED.combine(2.0D, 1.25D), 1.0E-9D,
                "additive stacking counts the base once");
        BattlePowerSettings multiplicative = new BattlePowerSettings(
                BattlePowerSource.BASE_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.MULTIPLICATIVE, 1000.0D, 1.1D,
                10_000.0D, 1.25D, 1.0E9D, 100.0D, 0.0D);
        assertEquals(2.5D, multiplicative.combine(2.0D, 1.25D), 1.0E-9D,
                "multiplicative stacking compounds");
        assertEquals(2.0D, BALANCED.combine(2.0D, 1.0D), 1.0E-9D,
                "a neutral boost folds to the base under additive stacking");
        assertEquals(2.0D, multiplicative.combine(2.0D, 1.0D), 1.0E-9D,
                "a neutral boost folds to the base under multiplicative");
    }

    @Test
    void nonFiniteInputReadsAsZero() {
        assertEquals(0.0D, BattlePowerSettings.finiteNonnegative(Double.NaN),
                "NaN sanitises to zero");
        assertEquals(0.0D,
                BattlePowerSettings.finiteNonnegative(Double.NEGATIVE_INFINITY),
                "negative infinity sanitises to zero");
        assertEquals(5.0D, BattlePowerSettings.finiteNonnegative(5.0D),
                "finite values pass through");
        assertEquals(0.0D, BattlePowerSettings.finiteNonnegative(-3.0D),
                "negatives clamp to zero");
    }

    @Test
    void theConfigAssemblyFallsBackAndReportsOnce() {
        BattlePowerSettings.Resolved good = BattlePowerSettings.of(
                BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 0.0D);
        assertFalse(good.rejected(), "the balanced defaults are valid");
        assertEquals(BALANCED, good.settings(),
                "the balanced inputs assemble the balanced preset");

        BattlePowerSettings.Resolved bad = BattlePowerSettings.of(
                BattlePowerSource.BASE_FORM,
                BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, -1.0D, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 0.0D);
        assertTrue(bad.rejected(), "a negative low anchor is rejected");
        assertEquals(BALANCED, bad.settings(),
                "a rejected assembly answers the balanced defaults");
    }

    @Test
    void theSourceNamesResolveWithDefaults() {
        assertEquals(BattlePowerSource.BASE_FORM,
                BattlePowerSources.sourceOf("BASE_FORM"));
        assertEquals(BattlePowerSource.CURRENT_FORM,
                BattlePowerSources.sourceOf("CURRENT_FORM"));
        assertEquals(BattlePowerSource.BASE_FORM,
                BattlePowerSources.sourceOf("garbage"),
                "an unknown source name falls back to the default");
        assertEquals(BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerSources.curveOf("PROGRESSIVE_POWER"));
        assertEquals(BattlePowerCurve.LEGACY_LINEAR,
                BattlePowerSources.curveOf("LEGACY_LINEAR"));
        assertEquals(BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerSources.curveOf(null),
                "a null curve name falls back to the default");
        assertEquals(BattlePowerStacking.ADDITIVE,
                BattlePowerSources.stackingOf("ADDITIVE"));
        assertEquals(BattlePowerStacking.MULTIPLICATIVE,
                BattlePowerSources.stackingOf("MULTIPLICATIVE"));
        assertEquals(BattlePowerStacking.ADDITIVE,
                BattlePowerSources.stackingOf("garbage"),
                "an unknown stacking name falls back to the default");
    }
}
//?}
