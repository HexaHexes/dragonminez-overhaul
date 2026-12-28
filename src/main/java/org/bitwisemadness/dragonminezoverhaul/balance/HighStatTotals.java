//? if forge {
package org.bitwisemadness.dragonminezoverhaul.balance;

import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Stats;

/**
 * The six-stat totals DragonMineZ's int arithmetic cannot hold (charter
 * issue #42 step 3), reimplemented clean-room from the absorbed mod's
 * {@code HighStatTotals} bytecode. Once six times the configured cap
 * stops fitting an int, the level, the assignable remainder, the purchase
 * count and the recursive price all need longs; below that cap every
 * answer here is DragonMineZ's own.
 *
 * <p>The long accumulator is a {@link ThreadLocal} for the same reason the
 * source keeps one: the price of a total past {@link Integer#MAX_VALUE}
 * has to reach the cost curve without widening that curve's signature.</p>
 */
public final class HighStatTotals {

    /** The long total published while a past-int price is being taken. */
    private static final ThreadLocal<Long> COST_TOTAL = new ThreadLocal<>();

    private HighStatTotals() {
    }

    /**
     * DragonMineZ's own per-stat price for a running total.
     */
    @FunctionalInterface
    public interface StatCost {

        /**
         * @param totalStats the stats the price is asked for
         * @return what one more stat costs at that total
         */
        int at(int totalStats);
    }

    /** @return the six raw stats of {@code self}, summed as a long */
    public static long sum(StatsData self) {
        Stats stats = self.getStats();
        return (long) stats.getStrength() + stats.getStrikePower()
                + stats.getResistance() + stats.getVitality()
                + stats.getKiPower() + stats.getEnergy();
    }

    /** @return the six-stat cap for a per-stat cap of {@code maxValue} */
    public static long cap(int maxValue) {
        return 6L * maxValue;
    }

    /** @return the six-stat cap DragonMineZ configures for {@code self} */
    public static long cap(StatsData self) {
        return cap(self.getConfiguredMaxValue());
    }

    /** @return whether a six-stat cap of {@code cap} overflows an int */
    public static boolean needed(long cap) {
        return cap > Integer.MAX_VALUE;
    }

    /** @return whether {@code self} needs the long path at all */
    public static boolean needed(StatsData self) {
        return needed(cap(self));
    }

    /** @return {@code value} clamped into the int range */
    public static int bounded(long value) {
        return (int) Math.max(0L, Math.min((long) Integer.MAX_VALUE, value));
    }

    /**
     * The long total published by {@link #cost(long, StatCost)}, or the
     * caller's own value when no long price is in flight.
     *
     * @param fallback the value the cost curve already computed
     * @return the real total when one is pending, else {@code fallback}
     */
    public static double costTotal(double fallback) {
        Long pending = COST_TOTAL.get();
        return pending == null ? fallback : pending.doubleValue();
    }

    /**
     * @param requested how many stats are wanted
     * @param sum the stats already spent
     * @param cap the six-stat cap
     * @return how many stats still fit under the cap
     */
    public static long room(long requested, long sum, long cap) {
        return Math.min(Math.max(0L, requested),
                Math.max(0L, cap - sum));
    }

    /**
     * The price of the next {@code requested} stats, saturated at
     * {@link Integer#MAX_VALUE} the way DragonMineZ saturates it.
     *
     * @param requested how many stats to price
     * @param sum the stats already spent
     * @param cap the six-stat cap
     * @param cost the per-total stat cost
     * @return the total price, or the int saturation value
     */
    public static int recursiveCost(long requested, long sum, long cap,
            StatCost cost) {
        long wanted = room(requested, sum, cap);
        long total = 0L;
        int bought = 0;
        while (bought < wanted) {
            total += HighStatTotals.cost(sum + bought, cost);
            if (total >= Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
            bought++;
        }
        return bounded(total);
    }

    /**
     * How many of the next stats the budget still buys. The budget is
     * compared as a float because that is how DragonMineZ compares it.
     *
     * @param requested how many stats are wanted
     * @param sum the stats already spent
     * @param cap the six-stat cap
     * @param cost the per-total stat cost
     * @param budget the TP left to spend
     * @return how many stats fit in the budget
     */
    public static int affordable(long requested, long sum, long cap,
            StatCost cost, float budget) {
        long wanted = room(requested, sum, cap);
        long total = 0L;
        int bought = 0;
        while (bought < wanted) {
            long next = total + HighStatTotals.cost(sum + bought, cost);
            if (next > Integer.MAX_VALUE || (float) next > budget) {
                break;
            }
            total = next;
            bought++;
        }
        return bought;
    }

    /**
     * The single-stat price of a total. Past an int the real total is
     * published for the duration of the call so the cost curve can read
     * it, and restored however the call ends.
     *
     * @param total the stats the price is asked for
     * @param cost the per-total stat cost
     * @return what DragonMineZ would answer
     */
    public static int cost(long total, StatCost cost) {
        if (total <= Integer.MAX_VALUE) {
            return cost.at(bounded(total));
        }
        Long previous = COST_TOTAL.get();
        COST_TOTAL.set(total);
        try {
            return cost.at(Integer.MAX_VALUE);
        } finally {
            if (previous == null) {
                COST_TOTAL.remove();
            } else {
                COST_TOTAL.set(previous);
            }
        }
    }

    /**
     * The level DragonMineZ's int level cannot reach: the same curve, run
     * off the real six-stat total instead of an int-widened one.
     *
     * @param self the stats being levelled
     * @param initialTotal the race's starting stat total
     * @return the level, at least 1 and at most the configured cap
     */
    public static int level(StatsData self, int initialTotal) {
        int maxValue = self.getConfiguredMaxValue();
        double spread = Math.max(1.0D, (double) (cap(self) - initialTotal));
        double ratio = Math.max(0.0D, Math.min(1.0D,
                (double) (sum(self) - initialTotal) / spread));
        int level = 1 + (int) Math.floor(ratio * (maxValue - 1));
        return Math.max(1, Math.min(maxValue, level));
    }

    /** @return {@code self}'s assignable remainder, as a long would give */
    public static int remaining(StatsData self) {
        return bounded(cap(self) - sum(self));
    }

    /**
     * @param self the stats being bought into
     * @param amount how many stats are wanted
     * @param budget the TP left to spend
     * @return how many stats the budget still buys
     */
    public static int affordable(StatsData self, int amount, float budget) {
        if (!manualPurchases()) {
            return 0;
        }
        long spent = sum(self);
        return affordable(amount, spent, cap(self),
                total -> cost(total, self::getSingleStatCost), budget);
    }

    /**
     * @param self the stats being bought into
     * @param amount how many stats are wanted
     * @return the recursive price, or the int saturation value
     */
    public static int recursiveCost(StatsData self, int amount) {
        if (!manualPurchases()) {
            return amount > 0 ? Integer.MAX_VALUE : 0;
        }
        long spent = sum(self);
        return recursiveCost(amount, spent, cap(self),
                total -> cost(total, self::getSingleStatCost));
    }

    private static boolean manualPurchases() {
        return ConfigManager.getServerConfig().getDynamicGrowth()
                .isManualTpPurchasesEnabled().booleanValue();
    }
}
//?}