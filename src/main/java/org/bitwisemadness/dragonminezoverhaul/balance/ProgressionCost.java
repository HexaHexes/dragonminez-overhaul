//? if forge {
package org.bitwisemadness.dragonminezoverhaul.balance;

/**
 * The continued-progression cost curve (charter issue #42 step 3),
 * reimplemented clean-room from the absorbed mod's {@code ProgressionCost}
 * bytecode: a knee at 5% of the reference total, a 0.7 power curve past it,
 * a cost-multiplier pass, a discount floor and an attribute multiplier.
 *
 * <p>Pure arithmetic - every configured number arrives as an argument, so
 * the shape is unit-testable without a server and never reads DragonMineZ
 * configuration itself.</p>
 */
public final class ProgressionCost {

    private ProgressionCost() {
    }

    /**
     * The TP cost of having spent {@code total} stats against a reference
     * of {@code refTotal}. At or below the knee the curve is linear; past
     * it the 0.7 power bends the growth down.
     *
     * @param total stats spent so far, floored at zero
     * @param refTotal the reference total that places the knee
     * @param minCost the configured floor before multipliers
     * @param costMult the global times race TP cost multiplier
     * @param maxDiscount discount that only reaches the stats above zero
     * @param attrMult attribute multiplier, applied only when above 1
     * @return the cost, never below {@code minCost}
     */
    public static double at(long total, long refTotal, int minCost,
            double costMult, int maxDiscount, double attrMult) {
        double spent = Math.max(0.0D, (double) total);
        double knee = (double) refTotal * 0.05D;
        double shape;
        if (knee <= 0.0D || spent <= knee) {
            shape = spent * 1.25D;
        } else {
            double base = knee * 1.25D;
            shape = base + (base / 0.7D)
                    * (Math.pow(spent / knee, 0.7D) - 1.0D);
        }
        double raw = ((double) minCost + shape) * costMult;
        double rounded = raw < 0.0D ? Math.ceil(raw) : Math.floor(raw);
        double discount = Math.max(0.0D, (double) maxDiscount - spent);
        double floored = Math.max((double) minCost, rounded - discount);
        return attrMult > 1.0D ? Math.ceil(floored * attrMult) : floored;
    }
}
//?}