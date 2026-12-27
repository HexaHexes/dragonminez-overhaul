//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dragonminez.common.config.TpSource;
import org.junit.jupiter.api.Test;

/**
 * Pins the TP award's writer-ownership matrix (charter issue #42, step
 * 2): every cell of the cultivation x BPTP table, in both stacking
 * modes, plus the eight-source eligibility and the neutral-factor
 * byte-equality. The fold under test is the exact arithmetic the
 * calculateTPGain rewrite applies - raw input in, adjusted gain out.
 */
class TpAwardMatrixTest {

    private static final BattlePowerStacking[] STACKING = {
            BattlePowerStacking.ADDITIVE, BattlePowerStacking.MULTIPLICATIVE};

    @Test
    void cellCultivationOffBptpOffIsStock() {
        // The feature off: the factor is neutral, the native gain passes
        // through byte-equal - DragonMineZ's stock TP, both stackings.
        for (BattlePowerStacking stacking : TpAwardMatrixTest.STACKING) {
            assertEquals(150, TpAwardScaling.scale(100, 150, 1.0D, stacking),
                    "off/off: stock native gain, " + stacking);
        }
    }

    @Test
    void cellCultivationOffBptpOnCombinesNativeWithFactor() {
        // Native N = 1.5 (DragonMineZ's multiplier), raw 100 -> native 150;
        // B = 1.25 via stacking. ADDITIVE folds to raw x (N + B - 1) = 175;
        // MULTIPLICATIVE to floor(native x B) = 187.
        assertEquals(175, TpAwardScaling.scale(100, 150, 1.25D,
                BattlePowerStacking.ADDITIVE),
                "off/on additive: raw x combine(N, B)");
        assertEquals(187, TpAwardScaling.scale(100, 150, 1.25D,
                BattlePowerStacking.MULTIPLICATIVE),
                "off/on multiplicative: native x B");
    }

    @Test
    void cellCultivationOnBptpOffIsCultivationOnly() {
        // Cultivation's reflow neutralises the native multiplier, so the
        // native gain is the raw input; the factor stays 1.0 (our knob
        // off) and the pass-through is byte-equal.
        for (BattlePowerStacking stacking : TpAwardMatrixTest.STACKING) {
            assertEquals(100, TpAwardScaling.scale(100, 100, 1.0D, stacking),
                    "on/off: cultivation-only outcome, " + stacking);
        }
    }

    @Test
    void cellCultivationOnBptpOnIsRawTimesCombine() {
        // The reflow reads N as 1.0, so the native gain IS the raw input
        // and both stackings collapse to raw x B.
        for (BattlePowerStacking stacking : TpAwardMatrixTest.STACKING) {
            assertEquals(125, TpAwardScaling.scale(100, 100, 1.25D, stacking),
                    "on/on: raw x combine(1, B) = raw x B, " + stacking);
        }
    }

    @Test
    void theEightSourcesScaleAlike() {
        // The scaling is source-agnostic: it rides the one grant point all
        // eight sources share, so every source folds the same way.
        for (TpSource source : TpSource.values()) {
            assertEquals(8, TpSource.values().length,
                    "the source set is DragonMineZ's eight");
            assertEquals(175, TpAwardScaling.scale(100, 150, 1.25D,
                    BattlePowerStacking.ADDITIVE),
                    "the fold ignores the source (" + source + ")");
        }
    }

    @Test
    void theNeutralFactorIsByteEqual() {
        // enabled=false answers 1.0 everywhere: the fold must return the
        // native gain untouched for every input shape.
        for (BattlePowerStacking stacking : TpAwardMatrixTest.STACKING) {
            assertEquals(0, TpAwardScaling.scale(0, 0, 1.0D, stacking));
            assertEquals(1, TpAwardScaling.scale(1, 1, 1.0D, stacking));
            assertEquals(150, TpAwardScaling.scale(100, 150, 1.0D, stacking));
            assertEquals(Integer.MAX_VALUE,
                    TpAwardScaling.scale(Integer.MAX_VALUE, Integer.MAX_VALUE,
                            1.0D, stacking),
                    "the neutral factor must not perturb huge gains");
        }
    }

    @Test
    void hugeGainsClampInsteadOfOverflowing() {
        // A 100x factor on a maxed gain must clamp, never wrap negative.
        int scaled = TpAwardScaling.scale(Integer.MAX_VALUE / 2,
                Integer.MAX_VALUE / 2, 100.0D,
                BattlePowerStacking.MULTIPLICATIVE);
        assertTrue(scaled > 0, "the clamp must keep the gain positive");
        assertEquals(Integer.MAX_VALUE, scaled,
                "the clamp caps at the integer maximum");
        int additive = TpAwardScaling.scale(Integer.MAX_VALUE / 2,
                Integer.MAX_VALUE / 2, 100.0D,
                BattlePowerStacking.ADDITIVE);
        assertEquals(Integer.MAX_VALUE, additive,
                "the additive boost clamps at the integer maximum too");
    }

    @Test
    void zeroAndNegativeNativeGainStayClamped() {
        // DragonMineZ clamps non-positive raws to 0 before the multiplier;
        // the fold keeps that floor whatever the factor says.
        assertEquals(0, TpAwardScaling.scale(0, 0, 100.0D,
                BattlePowerStacking.MULTIPLICATIVE));
        assertEquals(0, TpAwardScaling.scale(0, 0, 100.0D,
                BattlePowerStacking.ADDITIVE));
    }
}
//?}
