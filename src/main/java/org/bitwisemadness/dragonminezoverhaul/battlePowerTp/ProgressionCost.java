//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

/**
 * The TP-cost progression curve (charter issue #42, step 3; behaviour
 * absorbed clean-room from the Battle Power TP Multiplier's shipped
 * bytecode).
 *
 * <p>The cost grows linearly (1.25 per stat point) up to the knee - five
 * percent of the reference total - and then keeps rising as a sublinear
 * power law anchored at the knee, so late-game costs grow slower than
 * linear while never dropping. The min-cost floor and the race discount
 * apply after the curve, and the attribute multiplier scales the whole
 * price when DragonMineZ's own is above 1.</p>
 */
public final class ProgressionCost {

    /** The linear growth per stat point. */
    private static final double LINEAR_GROWTH = 1.25D;

    /** The knee's share of the reference total. */
    private static final double KNEE_SHARE = 0.05D;

    /** The power law's exponent above the knee. */
    private static final double POWER_EXPONENT = 0.7D;

    private ProgressionCost() {
    }

    /**
     * The TP cost of one stat point at a given stat total.
     *
     * @param totalStats the stat total being costed
     * @param referenceTotal the balance reference's total (the knee's basis)
     * @param minTpCost DragonMineZ's configured minimum cost
     * @param globalTpCostMultiplier DragonMineZ's global cost multiplier
     * @param maxTpDiscount DragonMineZ's configured race discount ceiling
     * @param attributeTpCostMultiplier DragonMineZ's attribute cost multiplier
     * @return the cost of the next stat point
     */
    public static double at(long totalStats, long referenceTotal, int minTpCost,
            double globalTpCostMultiplier, int maxTpDiscount,
            double attributeTpCostMultiplier) {
        double actual = Math.max(0L, totalStats);
        double knee = referenceTotal * KNEE_SHARE;
        double base;
        if (knee <= 0.0D || actual <= knee) {
            base = actual * LINEAR_GROWTH;
        } else {
            double kneeCost = knee * LINEAR_GROWTH;
            base = kneeCost + (kneeCost / 0.7D)
                    * (Math.pow(actual / knee, POWER_EXPONENT) - 1.0D);
        }
        double cost = (minTpCost + base) * globalTpCostMultiplier;
        double rounded = cost >= 0.0D ? Math.floor(cost) : Math.ceil(cost);
        double discount = Math.max(0.0D, maxTpDiscount - actual);
        double total = Math.max(minTpCost, rounded - discount);
        if (attributeTpCostMultiplier > 1.0D) {
            return Math.ceil(total * attributeTpCostMultiplier);
        }
        return total;
    }
}
//?}
