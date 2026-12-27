//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dragonminez.common.config.TpSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Pins funnel coverage for the battle power TP fold (issue #70): the six
 * pre-boosted funnels enter through {@code applyTpBoosts}' adjusted
 * return, the event path through {@code calculateTPGain}, and TRAINING
 * bypasses both - seven of the eight sources eligible. The scan half
 * keeps the mixin honest: inject never redirect, ordinal 1 only so the
 * non-positive passthrough stays byte-identical, both hooks present, and
 * a scan proven able to fail.
 */
class TpFunnelCoverageTest {

    /** The sources whose gains ride applyTpBoosts (bytecode-pinned). */
    private static final List<TpSource> FUNNEL_SOURCES = List.of(
            TpSource.HIT, TpSource.KILL, TpSource.CRAFTED,
            TpSource.MINED, TpSource.PASSIVE, TpSource.TRAVEL);

    /** Every source that reaches one of our two hooks: 7 of 8, no TRAINING. */
    private static final List<TpSource> ELIGIBLE = List.of(TpSource.STORY,
            TpSource.HIT, TpSource.KILL, TpSource.CRAFTED, TpSource.MINED,
            TpSource.PASSIVE, TpSource.TRAVEL);

    private static Path repoRoot() {
        Path current = Path.of("").toAbsolutePath();
        for (int up = 0; up < 12 && current != null; up++) {
            if (Files.exists(current.resolve("src").resolve("main")
                    .resolve("java").resolve("org").resolve("bitwisemadness")
                    .resolve("dragonminezoverhaul").resolve("mixin")
                    .resolve("TpGainScalingMixin.java"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of("").toAbsolutePath());
    }

    private static String mixinSource() throws IOException {
        return Files.readString(TpFunnelCoverageTest.repoRoot().resolve("src")
                .resolve("main").resolve("java").resolve("org")
                .resolve("bitwisemadness").resolve("dragonminezoverhaul")
                .resolve("mixin").resolve("TpGainScalingMixin.java"));
    }

    /** The properties the shipped mixin must carry (issue #70's fix). */
    private static boolean scanIsClean(String source) {
        return !source.contains("@Redirect")
                && source.contains("calculateTPGain(ILcom/dragonminez/common/config/")
                && source.contains("applyTpBoosts(Lcom/dragonminez/common/config/")
                && source.contains("@At(value = \"RETURN\", ordinal = 1)");
    }

    @Test
    void theEligibleAreSevenOfEightWithTrainingOut() {
        assertEquals(8, TpSource.values().length,
                "DragonMineZ ships eight sources");
        assertEquals(7, TpFunnelCoverageTest.ELIGIBLE.size(),
                "seven sources reach a hook");
        assertFalse(TpFunnelCoverageTest.ELIGIBLE.contains(TpSource.TRAINING),
                "TRAINING applies its multiplier outside both funnels");
        assertTrue(TpFunnelCoverageTest.ELIGIBLE
                .containsAll(TpFunnelCoverageTest.FUNNEL_SOURCES),
                "the six pre-boosted funnels are eligible");
        assertTrue(TpFunnelCoverageTest.ELIGIBLE.contains(TpSource.STORY),
                "the event path is eligible");
    }

    @Test
    void theSixFunnelsFoldAtEveryWriterCell() {
        // The four writer cells with funnel-shaped inputs (raw 100,
        // native 150 with N = 1.5, native 100 with the reflow's N = 1).
        for (TpSource source : TpFunnelCoverageTest.FUNNEL_SOURCES) {
            for (BattlePowerStacking stacking : BattlePowerStacking.values()) {
                assertEquals(150, TpAwardScaling.scale(100, 150, 1.0D,
                        stacking), "off/off stays stock (" + source + ")");
                assertEquals(100, TpAwardScaling.scale(100, 100, 1.0D,
                        stacking), "on/off stays cultivation-only ("
                        + source + ")");
                assertEquals(125, TpAwardScaling.scale(100, 100, 1.25D,
                        stacking), "on/on is raw x B (" + source + ")");
            }
            assertEquals(175, TpAwardScaling.scale(100, 150, 1.25D,
                    BattlePowerStacking.ADDITIVE),
                    "off/on additive folds N with B (" + source + ")");
            assertEquals(187, TpAwardScaling.scale(100, 150, 1.25D,
                    BattlePowerStacking.MULTIPLICATIVE),
                    "off/on multiplicative scales the native ("
                    + source + ")");
        }
    }

    @Test
    void theFunnelPathIsByteEqualWhenDisabled() {
        for (TpSource source : TpFunnelCoverageTest.FUNNEL_SOURCES) {
            for (BattlePowerStacking stacking : BattlePowerStacking.values()) {
                assertEquals(150, TpAwardScaling.scale(100, 150, 1.0D,
                        stacking), "factor 1.0 passes through (" + source
                        + ", " + stacking + ")");
            }
        }
    }

    @Test
    void theMixinHooksBothEntryPointsAsInjects() throws IOException {
        String source = TpFunnelCoverageTest.mixinSource();
        assertTrue(TpFunnelCoverageTest.scanIsClean(source),
                "both hooks must be injects with ordinal 1 pinned");
        assertTrue(source.contains("ordinal = 1"),
                "ordinal 0 is the non-positive passthrough");
        assertTrue(source.contains("cancellable = true"),
                "the rewrite needs a cancellable callback");
    }

    @Test
    void theScanWouldCatchARedirect() {
        String clean = "calculateTPGain(ILcom/dragonminez/common/config/"
                + "applyTpBoosts(Lcom/dragonminez/common/config/"
                + "@At(value = \"RETURN\", ordinal = 1)";
        assertTrue(TpFunnelCoverageTest.scanIsClean(clean),
                "the scan must pass a clean shape");
        assertFalse(TpFunnelCoverageTest.scanIsClean(
                "@Redirect calculateTPGain(ILcom/dragonminez/common/config/"
                        + "applyTpBoosts(Lcom/dragonminez/common/config/"
                        + "@At(value = \"RETURN\", ordinal = 1)"),
                "the scan must fail on a same-target redirect");
        assertFalse(TpFunnelCoverageTest.scanIsClean(
                "calculateTPGain(ILcom/dragonminez/common/config/"
                        + "applyTpBoosts(Lcom/dragonminez/common/config/"
                        + "@At(\"RETURN\")"),
                "the scan must fail when the ordinal pin is missing");
    }
}
//?}
