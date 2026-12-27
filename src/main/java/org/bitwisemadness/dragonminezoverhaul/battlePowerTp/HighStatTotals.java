//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.stats.StatsData;

/**
 * The high-stat-total helpers (charter issue #42, step 3; behaviour
 * absorbed clean-room from the Battle Power TP Multiplier's shipped
 * bytecode). They exist because DragonMineZ's stat surface is int-based
 * while six maxed stats overflow an int: the sum is long, the cost curves
 * work in long/derived doubles, and {@link #needed} reports when the
 * int-based upstream paths can no longer hold the truth.
 */
public final class HighStatTotals {

    /** The six stats the total spans. */
    private static final int STATS = 6;

    private HighStatTotals() {
    }

    /**
     * The six raw stats summed in long space.
     *
     * @param statsData the player's stats
     * @return STR + SKP + DEF + VIT + PWR + ENE
     */
    public static long sum(StatsData statsData) {
        var stats = statsData.getStats();
        return stats.getStrength()
                + stats.getStrikePower()
                + stats.getResistance()
                + stats.getVitality()
                + stats.getKiPower()
                + stats.getEnergy();
    }

    /**
     * The six-stat cap at DragonMineZ's configured per-stat maximum.
     *
     * @param statsData the player's stats
     * @return {@code 6 x configuredMaxValue} in long space
     */
    public static long cap(StatsData statsData) {
        return (long) STATS * statsData.getConfiguredMaxValue();
    }

    /**
     * Whether the six-stat total can overflow DragonMineZ's int-based
     * paths - the guard every long rewrite consults.
     *
     * @param statsData the player's stats
     * @return true when the cap itself exceeds the int range
     */
    public static boolean needed(StatsData statsData) {
        return cap(statsData) > Integer.MAX_VALUE;
    }

    /**
     * Clamps a long stat total back into int range.
     *
     * @param value the long total
     * @return the int-safe value
     */
    public static int bounded(long value) {
        return (int) Math.max(0L, Math.min((long) Integer.MAX_VALUE, value));
    }
}
//?}
