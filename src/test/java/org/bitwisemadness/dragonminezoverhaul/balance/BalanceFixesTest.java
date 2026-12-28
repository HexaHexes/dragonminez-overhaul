//? if forge {
package org.bitwisemadness.dragonminezoverhaul.balance;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.junit.jupiter.api.Test;

/**
 * Pins the four high-level balance fixes (charter issue #42 step 3)
 * against DragonMineZ's own maths: each formula at, below and above the
 * reference; every selector answering DragonMineZ byte-for-byte while
 * its switch is off; the two presets; the reference's read-only
 * contract; the boot line's format; and the three mixin shapes.
 *
 * <p>Every formula here is pure - the selectors take their switches and
 * their reference as arguments, so the off-path is proven without a
 * server and without touching DragonMineZ configuration.</p>
 */
class BalanceFixesTest {

    /** DragonMineZ's shipped TP-gain-relative-to-cost factor. */
    private static final double INCREASE = 1.25D;

    /** DragonMineZ's shipped cost curve inputs (general-server.json). */
    private static final int MIN_COST = 16;
    private static final double COST_MULT = 0.75D;
    private static final int MAX_DISCOUNT = 140;
    private static final double ATTR_MULT = 1.0D;

    /** The balance reference and DragonMineZ's own cap, as shipped. */
    private static final int REF_LEVEL = 10_000;
    private static final long REF_TOTAL = 60_000L;
    private static final int NATIVE_MAX = 1_000_000;
    private static final long NATIVE_TOTAL = 6_000_000L;

    private static int mustNotRunInt() {
        throw new AssertionError(
                "the reference must not be read while the fix is off");
    }

    private static double mustNotRunDouble() {
        throw new AssertionError(
                "the continued curve must not run while the fix is off");
    }

    /** Our continued curve priced at {@code total} against the reference. */
    private static double ourCost(long total) {
        return ProgressionCost.at(total, REF_TOTAL, MIN_COST, COST_MULT,
                MAX_DISCOUNT, ATTR_MULT);
    }

    /** DragonMineZ's own curve: the same arithmetic, its cap as knee. */
    private static double nativeCost(long total) {
        return ProgressionCost.at(total, NATIVE_TOTAL, MIN_COST, COST_MULT,
                MAX_DISCOUNT, ATTR_MULT);
    }

    /** DragonMineZ's multiplier: clamp the cost ratio, take its root. */
    private static double nativeProgression(double costNow,
            double costAtReference) {
        if (costAtReference <= 0.0D
                || costAtReference >= (double) Integer.MAX_VALUE) {
            return 1.0D;
        }
        double ratio = Math.max(0.0D,
                Math.min(1.0D, costNow / costAtReference));
        return 1.0D + INCREASE * Math.sqrt(ratio);
    }

    private static String readMain(String folder, String name)
            throws IOException {
        Path current = Path.of("").toAbsolutePath();
        Path leaf = Path.of("src", "main", "java", "org", "bitwisemadness",
                "dragonminezoverhaul", folder, name);
        for (int up = 0; up < 12 && current != null; up++) {
            if (Files.exists(current.resolve(leaf))) {
                return Files.readString(current.resolve(leaf));
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of("").toAbsolutePath());
    }

    private static boolean gravityShapeIsPinned(String source) {
        return source.contains("lambda$getResistance$0")
                && source.contains("lambda$getGravityRoomReliefFraction$1")
                && source.contains("require = 2");
    }

    @Test
    void progressionContinuesPastTheReference() {
        double atReference = BalanceFixesTest.ourCost(
                BalanceFixesTest.REF_TOTAL);
        double nativeAtReference = BalanceFixesTest.nativeCost(
                BalanceFixesTest.REF_TOTAL);

        double ours = BalanceReference.continuedProgression(
                BalanceFixesTest.INCREASE, true, atReference, atReference);
        double stock = BalanceFixesTest.nativeProgression(
                nativeAtReference, nativeAtReference);
        assertEquals(1.0D + BalanceFixesTest.INCREASE, ours, 0.0D,
                "the fix anchors exactly at the reference");
        assertEquals(stock, ours, 0.0D,
                "at the reference both formulas answer alike");

        double oursBelow = BalanceReference.continuedProgression(
                BalanceFixesTest.INCREASE, true, atReference,
                BalanceFixesTest.ourCost(BalanceFixesTest.REF_TOTAL / 2));
        double nativeBelow = BalanceFixesTest.nativeProgression(
                BalanceFixesTest.nativeCost(BalanceFixesTest.REF_TOTAL / 2),
                nativeAtReference);
        assertTrue(nativeBelow > oursBelow,
                "DragonMineZ's root sits above our line below the reference");

        double oursAbove = BalanceReference.continuedProgression(
                BalanceFixesTest.INCREASE, true, atReference,
                BalanceFixesTest.ourCost(2L * BalanceFixesTest.REF_TOTAL));
        double nativeAbove = BalanceFixesTest.nativeProgression(
                BalanceFixesTest.nativeCost(2L * BalanceFixesTest.REF_TOTAL),
                nativeAtReference);
        assertEquals(1.0D + BalanceFixesTest.INCREASE, nativeAbove, 0.0D,
                "DragonMineZ clamps its ratio at the reference");
        assertTrue(oursAbove > nativeAbove,
                "the fix keeps the ratio running past the reference");

        assertEquals(1.0D, BalanceReference.continuedProgression(0.0D, true,
                10.0D, 5.0D), 0.0D, "no increase, no continuation");
        assertEquals(1.0D, BalanceReference.continuedProgression(
                BalanceFixesTest.INCREASE, false, 10.0D, 5.0D), 0.0D,
                "stock DragonMineZ purchases answer one");
        assertEquals(1.0D, BalanceReference.continuedProgression(
                BalanceFixesTest.INCREASE, true, 0.0D, 5.0D), 0.0D,
                "no reference cost, no continuation");
    }

    @Test
    void tpCostKneeReadsTheReference() {
        assertEquals((int) BalanceFixesTest.REF_TOTAL,
                BalanceReference.kneeBase(true,
                        () -> (int) BalanceFixesTest.REF_TOTAL,
                        (int) BalanceFixesTest.NATIVE_TOTAL),
                "the fix takes the knee from the reference");
        assertEquals((int) BalanceFixesTest.NATIVE_TOTAL,
                BalanceReference.kneeBase(false,
                        BalanceFixesTest::mustNotRunInt,
                        (int) BalanceFixesTest.NATIVE_TOTAL),
                "off answers DragonMineZ's own total-stat cap");

        assertEquals(BalanceFixesTest.ourCost(2_000L),
                BalanceFixesTest.nativeCost(2_000L), 0.0D,
                "below the knee both curves are the same line");
        assertEquals(BalanceFixesTest.ourCost(3_000L),
                BalanceFixesTest.nativeCost(3_000L), 0.0D,
                "at the knee they still agree");
        assertTrue(BalanceFixesTest.ourCost(BalanceFixesTest.REF_TOTAL)
                < BalanceFixesTest.nativeCost(BalanceFixesTest.REF_TOTAL),
                "past the knee ours bends first");
        assertTrue(BalanceFixesTest.ourCost(2L * BalanceFixesTest.REF_TOTAL)
                < BalanceFixesTest.nativeCost(2L * BalanceFixesTest.REF_TOTAL),
                "the gap holds above the reference");
    }

    @Test
    void defenseDenominatorReadsTheReference() {
        assertEquals(BalanceFixesTest.REF_LEVEL,
                BalanceReference.defenseDenominator(true,
                        () -> BalanceFixesTest.REF_LEVEL,
                        BalanceFixesTest.NATIVE_MAX),
                "the fix divides by the reference");
        assertEquals(BalanceFixesTest.NATIVE_MAX,
                BalanceReference.defenseDenominator(false,
                        BalanceFixesTest::mustNotRunInt,
                        BalanceFixesTest.NATIVE_MAX),
                "off divides by DragonMineZ's own cap");

        // The reduction's input ratio is identical at, below and above
        // the anchor once the stat scales with the denominator: the fix
        // moves the anchor, never the curve.
        double scaling = 2.5D;
        for (long stat : new long[] {BalanceFixesTest.REF_LEVEL / 2,
                BalanceFixesTest.REF_LEVEL, 2L * BalanceFixesTest.REF_LEVEL}) {
            int denominator = BalanceReference.defenseDenominator(true,
                    () -> BalanceFixesTest.REF_LEVEL,
                    BalanceFixesTest.NATIVE_MAX);
            double ours = (double) stat / (denominator * scaling);
            double stock = (double) (stat * BalanceFixesTest.NATIVE_MAX
                    / BalanceFixesTest.REF_LEVEL)
                    / (BalanceFixesTest.NATIVE_MAX * scaling);
            assertEquals(stock, ours, 0.0D,
                    "re-anchored at stat " + stat);
        }
    }

    @Test
    void gravityLimitReadsTheReference() {
        assertEquals(Integer.valueOf(BalanceFixesTest.REF_LEVEL),
                BalanceReference.gravityLimit(true,
                        () -> BalanceFixesTest.REF_LEVEL,
                        Integer.valueOf(BalanceFixesTest.NATIVE_MAX)),
                "the fix divides by the reference");
        assertEquals(Integer.valueOf(BalanceFixesTest.NATIVE_MAX),
                BalanceReference.gravityLimit(false,
                        BalanceFixesTest::mustNotRunInt,
                        Integer.valueOf(BalanceFixesTest.NATIVE_MAX)),
                "off divides by DragonMineZ's configured maximum");

        for (long average : new long[] {BalanceFixesTest.REF_LEVEL / 2,
                BalanceFixesTest.REF_LEVEL,
                2L * BalanceFixesTest.REF_LEVEL}) {
            Integer limit = BalanceReference.gravityLimit(true,
                    () -> BalanceFixesTest.REF_LEVEL,
                    Integer.valueOf(BalanceFixesTest.NATIVE_MAX));
            double ours = Math.max(0.0D,
                    average / Math.max(1.0D, limit.doubleValue()));
            long scaled = average * BalanceFixesTest.NATIVE_MAX
                    / BalanceFixesTest.REF_LEVEL;
            double stock = Math.max(0.0D,
                    scaled / Math.max(1.0D,
                            (double) BalanceFixesTest.NATIVE_MAX));
            assertEquals(stock, ours, 0.0D,
                    "re-anchored at average " + average);
        }
    }

    @Test
    void toggleOffAnswersStockDragonMinez() {
        assertEquals((int) BalanceFixesTest.NATIVE_TOTAL,
                BalanceReference.kneeBase(false,
                        BalanceFixesTest::mustNotRunInt,
                        (int) BalanceFixesTest.NATIVE_TOTAL),
                "the knee falls back to DragonMineZ's cap");
        assertEquals(BalanceFixesTest.NATIVE_MAX,
                BalanceReference.defenseDenominator(false,
                        BalanceFixesTest::mustNotRunInt,
                        BalanceFixesTest.NATIVE_MAX),
                "the denominator falls back to DragonMineZ's cap");
        assertEquals(Integer.valueOf(BalanceFixesTest.NATIVE_MAX),
                BalanceReference.gravityLimit(false,
                        BalanceFixesTest::mustNotRunInt,
                        Integer.valueOf(BalanceFixesTest.NATIVE_MAX)),
                "the machine limit falls back to DragonMineZ's maximum");
        double nativeMultiplier = 2.75D;
        assertEquals(nativeMultiplier,
                BalanceReference.progressionMultiplier(false,
                        BalanceFixesTest::mustNotRunDouble, nativeMultiplier),
                0.0D, "the multiplier falls back to DragonMineZ's own");
    }

    @Test
    void theReferenceIsReadNeverWritten() throws IOException {
        List<String> helpers = List.of("BalanceReference.java",
                "BalanceStatus.java", "BalancePresets.java",
                "HighStatTotals.java", "ProgressionCost.java");
        for (String name : helpers) {
            String source = BalanceFixesTest.readMain("balance", name);
            assertFalse(source.contains("setProgressionReferenceLevel"),
                    name + " must not write DragonMineZ's reference");
            assertFalse(source.contains("setMaxValue"),
                    name + " must not write DragonMineZ's cap");
            assertFalse(source.contains("getGameplay().set"),
                    name + " must not write gameplay configuration");
        }
        List<String> mixins = List.of("BalanceProgressionMixin.java",
                "BalanceGravityMixin.java", "BalanceHighStatMixin.java");
        for (String name : mixins) {
            String source = BalanceFixesTest.readMain("mixin", name);
            assertFalse(source.contains("setProgressionReferenceLevel"),
                    name + " must not write DragonMineZ's reference");
            assertFalse(source.contains("setMaxValue"),
                    name + " must not write DragonMineZ's cap");
        }
        String reference = BalanceFixesTest.readMain("balance",
                "BalanceReference.java");
        assertTrue(reference.contains("getProgressionReferenceLevel"),
                "the reference is read live from DragonMineZ");
    }

    @Test
    void presetMappingWritesFiveToggles() {
        assertArrayEquals(
                new boolean[] {false, false, false, false, false},
                BalancePresets.mapping("native"),
                "native turns all five off");
        assertArrayEquals(new boolean[] {true, true, true, true, true},
                BalancePresets.mapping("extended"),
                "extended turns all five on");
        assertEquals(5, BalancePresets.TOGGLE_COUNT,
                "master, gravity, progression, defense, TP cost");
        assertThrows(IllegalArgumentException.class,
                () -> BalancePresets.mapping("stock"),
                "only the source's two presets exist");
    }

    @Test
    void statusLineMatchesTheSourceAtDefaults() {
        assertEquals("Balance enabled=true, reference=10000, "
                + "DMZ max=1000000, effective overrides: gravity=true, "
                + "progression=true, defense=true, TP cost=true. "
                + "dragonminez 2.2.1",
                BalanceStatus.balanceLine(true, BalanceFixesTest.REF_LEVEL,
                        BalanceFixesTest.NATIVE_MAX, true, true, "true", true,
                        "dragonminez 2.2.1"),
                "the boot line is the source's status line");
        assertTrue(BalanceStatus.balanceLine(true, BalanceFixesTest.REF_LEVEL,
                BalanceFixesTest.NATIVE_MAX, true, true, "Revamp", true,
                "dragonminez 2.2.1").contains("defense=Revamp"),
                "dmzrevamp carries the defense fix, as the source reports");
        assertEquals("Gravity: machine=1.5, configured machine limit=100, "
                + "net=2.0, training bonus G=0.5, hard stop at=10.0, "
                + "TP factor=1.25",
                BalanceStatus.gravityLine(1.5D, 100, 2.0D, 0.5D, 10.0D,
                        1.25D),
                "the gravity line matches the source's recipe");
    }

    @Test
    void theDefaultsShipTheSuiteOn() {
        assertTrue(OverhaulConfig.balanceFixesEnabled(),
                "the suite ships enabled");
        assertEquals(-1, OverhaulConfig.balanceReferenceLevelOverride(),
                "-1 defers to DragonMineZ's own reference");
        assertTrue(OverhaulConfig.balanceFixGravity()
                        && OverhaulConfig.balanceFixProgression()
                        && OverhaulConfig.balanceFixDefense()
                        && OverhaulConfig.balanceFixTpCost(),
                "all four fixes ship on");
    }

    @Test
    void theThreeMixinsCarryThePinnedShapes() throws IOException {
        String progression = BalanceFixesTest.readMain("mixin",
                "BalanceProgressionMixin.java");
        assertTrue(progression.contains("getProgressionTpGainMultiplier()D"),
                "the progression hook is pinned");
        assertTrue(progression.contains("at = @At(\"RETURN\")"),
                "the hook sits on the return so the off-switch is provable");
        assertFalse(progression.contains(
                        "@Redirect(method = \"getProgressionTpGainMultiplier"),
                "the progression hook must not redirect");
        assertTrue(progression.contains("statCostVariableComponent(I)D"),
                "the cost knee is redirected");
        assertTrue(progression.contains("getConfiguredMaxTotalStats()I"),
                "the knee target is DragonMineZ's total-stat cap");
        assertTrue(progression.contains("getBaseDamageReduction(D)D"),
                "the defense denominator is redirected");
        assertTrue(progression.contains("getConfiguredMaxValue()I"),
                "the defense target is DragonMineZ's per-stat cap");

        String gravity = BalanceFixesTest.readMain("mixin",
                "BalanceGravityMixin.java");
        assertTrue(BalanceFixesTest.gravityShapeIsPinned(gravity),
                "both gravity call sites are pinned");

        String highStat = BalanceFixesTest.readMain("mixin",
                "BalanceHighStatMixin.java");
        assertTrue(highStat.contains("method = \"getLevel()I\""),
                "the long level is injected");
        assertTrue(highStat.contains(
                        "method = \"getRemainingAssignableStats()I\""),
                "the long remainder is injected");
        assertTrue(highStat.contains("method = \"calculateStatIncrease(IFI)I\""),
                "the long purchase count is injected");
        assertTrue(highStat.contains("method = \"calculateRecursiveCost(II)I\""),
                "the long price is injected");
        assertTrue(highStat.contains("index = 2"),
                "the cost numerator reads the published long total");
        assertTrue(highStat.contains("getInitialTotalStats"),
                "the level curve reaches the race's starting total");
    }

    @Test
    void theShapeScanWouldCatchADivergence() throws IOException {
        String gravity = BalanceFixesTest.readMain("mixin",
                "BalanceGravityMixin.java");
        assertTrue(BalanceFixesTest.gravityShapeIsPinned(gravity),
                "the shipped gravity mixin passes");
        assertFalse(BalanceFixesTest.gravityShapeIsPinned(
                        gravity.replace("require = 2", "")),
                "the scan fails when the second call site is unpinned");
        assertFalse(BalanceFixesTest.gravityShapeIsPinned(gravity.replace(
                        "lambda$getResistance$0", "lambda$renamed$0")),
                "the scan fails when a lambda is renamed");
    }

    @Test
    void theLongCapsStayStockBelowTheIntCeiling() {
        assertFalse(HighStatTotals.needed(
                        HighStatTotals.cap(BalanceFixesTest.NATIVE_MAX)),
                "six million fits an int - the shipped cap is inert");
        assertTrue(HighStatTotals.needed(HighStatTotals.cap(357_913_942)),
                "six times a per-stat cap past the int ceiling overflows");
        assertEquals(6_000_000L,
                HighStatTotals.cap(BalanceFixesTest.NATIVE_MAX),
                "six times the per-stat cap");
        assertEquals(0, HighStatTotals.bounded(-5L),
                "the remainder never goes negative");
        assertEquals(Integer.MAX_VALUE,
                HighStatTotals.bounded((long) Integer.MAX_VALUE + 7L),
                "the remainder saturates at the int ceiling");
        assertEquals(500L, HighStatTotals.room(500, 0, 6_000_000L),
                "the cap is far away");
        assertEquals(0L, HighStatTotals.room(500, 6_000_000L, 6_000_000L),
                "the cap is reached");
        assertEquals(300,
                HighStatTotals.recursiveCost(3, 0, 6_000_000L, t -> 100),
                "three stats at 100 each");
        assertEquals(Integer.MAX_VALUE,
                HighStatTotals.recursiveCost(3, 0, Long.MAX_VALUE,
                        t -> Integer.MAX_VALUE / 2),
                "the price saturates where DragonMineZ saturates it");
        assertEquals(2,
                HighStatTotals.affordable(5, 0, 6_000_000L, t -> 100, 250.0F),
                "the budget stops the count");
        assertEquals(5,
                HighStatTotals.affordable(5, 0, 6_000_000L, t -> 100,
                        1_000.0F),
                "the budget covers all five");
        assertEquals(42.0D, HighStatTotals.costTotal(42.0D), 0.0D,
                "no long price is in flight");
    }

    @Test
    void aPastIntPricePublishesTheRealTotal() {
        double[] seen = new double[1];
        int price = HighStatTotals.cost((long) Integer.MAX_VALUE + 5L,
                total -> {
                    seen[0] = HighStatTotals.costTotal(-1.0D);
                    return 7;
                });
        assertEquals(7, price,
                "the saturated total still asks DragonMineZ for a price");
        assertEquals(2_147_483_652.0D, seen[0], 0.0D,
                "the real total reaches the cost curve");
        assertEquals(-1.0D, HighStatTotals.costTotal(-1.0D), 0.0D,
                "the pending total is restored after the call");
    }
}
//?}