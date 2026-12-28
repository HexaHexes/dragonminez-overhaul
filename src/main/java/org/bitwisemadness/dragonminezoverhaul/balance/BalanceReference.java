//? if forge {
package org.bitwisemadness.dragonminezoverhaul.balance;

import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.config.GeneralServerConfig;
import com.dragonminez.common.stats.StatsData;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The balance reference the four high-level fixes read instead of
 * DragonMineZ's actual maxValue (charter issue #42 step 3), plus the
 * continued-progression curve, both reimplemented clean-room from the
 * absorbed mod's bytecode.
 *
 * <p>The reference is a <em>read</em> of DragonMineZ's own
 * {@code progressionReferenceLevel} - an override knob wins when it is
 * pinned - and nothing here ever writes to DragonMineZ configuration, so
 * the real level and stat caps are untouched by construction.</p>
 */
public final class BalanceReference {

    /** DragonMineZ's own lower bound for a reference level. */
    public static final int MIN_REFERENCE = 1000;

    /** DragonMineZ's own upper bound: six times it still fits an int. */
    public static final int MAX_REFERENCE = 357_913_941;

    private BalanceReference() {
    }

    /**
     * Picks the reference: a pinned override wins, otherwise the level
     * DragonMineZ itself is configured with.
     *
     * @param override the configured override, -1 to defer
     * @param dmzReference DragonMineZ's {@code progressionReferenceLevel}
     * @return the effective reference level
     */
    public static int resolveReference(int override, int dmzReference) {
        return override >= MIN_REFERENCE ? override : dmzReference;
    }

    /**
     * @return the effective reference level, never DragonMineZ's real cap
     */
    public static int referenceLevel() {
        int dmz = ConfigManager.getServerConfig().getGameplay()
                .getProgressionReferenceLevel().intValue();
        return resolveReference(OverhaulConfig.balanceReferenceLevelOverride(),
                dmz);
    }

    /**
     * @param reference the effective reference level
     * @return the six-stat total that reference stands for, int-bounded
     */
    public static int totalReference(int reference) {
        long six = (long) reference * 6L;
        return (int) Math.min(six, (long) MAX_REFERENCE * 6L);
    }

    /** @return the six-stat total of the effective reference */
    public static int totalReference() {
        return totalReference(referenceLevel());
    }

    /**
     * The knee base the TP-cost fix substitutes for DragonMineZ's own
     * total-stat cap. The reference is only read when the fix is on.
     *
     * @param fix whether the fix is active
     * @param reference supplies the reference total lazily
     * @param nativeMaxTotal DragonMineZ's own total-stat cap
     * @return the base the 5% knee is taken from
     */
    public static int kneeBase(boolean fix, IntSupplier reference,
            int nativeMaxTotal) {
        return fix ? reference.getAsInt() : nativeMaxTotal;
    }

    /**
     * The denominator the defense fix substitutes for DragonMineZ's own
     * per-stat cap.
     *
     * @param fix whether the fix is active
     * @param reference supplies the reference lazily
     * @param nativeMaxValue DragonMineZ's own per-stat cap
     * @return the denominator the reduction is taken against
     */
    public static int defenseDenominator(boolean fix, IntSupplier reference,
            int nativeMaxValue) {
        return fix ? reference.getAsInt() : nativeMaxValue;
    }

    /**
     * The machine limit the gravity fix substitutes for DragonMineZ's
     * own configured maximum.
     *
     * @param fix whether the fix is active
     * @param reference supplies the reference lazily
     * @param nativeMaxValue DragonMineZ's own configured maximum
     * @return the limit the gravity maths divides by
     */
    public static Integer gravityLimit(boolean fix, IntSupplier reference,
            Integer nativeMaxValue) {
        return fix ? Integer.valueOf(reference.getAsInt()) : nativeMaxValue;
    }

    /**
     * The progression multiplier: DragonMineZ clamps its cost ratio at
     * the reference and takes its square root; the fix keeps the ratio
     * running past the reference with no clamp and no root.
     *
     * @param fix whether the fix is active
     * @param continued supplies the continued curve lazily
     * @param nativeValue DragonMineZ's own multiplier
     * @return the multiplier DragonMineZ would answer when the fix is off
     */
    public static double progressionMultiplier(boolean fix,
            DoubleSupplier continued, double nativeValue) {
        return fix ? continued.getAsDouble() : nativeValue;
    }

    /**
     * The continued progression multiplier over already-resolved costs,
     * so the curve itself stays server-free and testable.
     *
     * @param increase the configured TP-gain-relative-to-TP-cost factor
     * @param manualPurchases whether manual TP purchases are enabled
     * @param costAtReference the reference's own TP cost
     * @param costAtNow the TP cost of the stats actually spent
     * @return the multiplier, 1 whenever the ratio cannot be taken
     */
    public static double continuedProgression(double increase,
            boolean manualPurchases, double costAtReference,
            double costAtNow) {
        if (increase <= 0.0D || !manualPurchases) {
            return 1.0D;
        }
        if (costAtReference <= 0.0D) {
            return 1.0D;
        }
        return 1.0D + increase * Math.max(0.0D,
                costAtNow / costAtReference);
    }

    /**
     * The continued progression multiplier over a live {@link StatsData}:
     * the same two costs DragonMineZ would price, taken against the
     * reference instead of its own cap.
     *
     * @param self the stats earning the TP
     * @return the multiplier the progression fix awards
     */
    public static double continuedProgression(StatsData self) {
        GeneralServerConfig cfg = ConfigManager.getServerConfig();
        GeneralServerConfig.GameplayConfig gameplay = cfg.getGameplay();
        double increase = gameplay.getIncreaseTPGainRelativeToTPCost()
                .doubleValue();
        boolean manual = cfg.getDynamicGrowth()
                .isManualTpPurchasesEnabled().booleanValue();
        if (increase <= 0.0D || !manual) {
            return 1.0D;
        }
        double costMult = gameplay.getGlobalTpCostMultiplier().doubleValue()
                * self.getRaceTpCostMultiplier();
        double attrMult = cfg.getDynamicGrowth()
                .getAttributeTpCostMultiplier().doubleValue();
        int minCost = gameplay.getMinTPCost().intValue();
        int maxDiscount = gameplay.getMaxTPDiscount().intValue();
        int reference = totalReference();
        double atReference = ProgressionCost.at(reference, reference,
                minCost, costMult, maxDiscount, attrMult);
        if (atReference <= 0.0D) {
            return 1.0D;
        }
        double atNow = ProgressionCost.at(HighStatTotals.sum(self),
                reference, minCost, costMult, maxDiscount, attrMult);
        return continuedProgression(increase, manual, atReference, atNow);
    }
}
//?}