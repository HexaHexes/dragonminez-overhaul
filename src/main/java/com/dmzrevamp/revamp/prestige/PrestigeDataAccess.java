//? if forge {
package com.dmzrevamp.revamp.prestige;

/**
 * The prestige counters DragonMine Z carries on {@code StatsData}
 * (design derived from DragonMineZ-Overhaul by lirou-coder, GPL-3.0 -
 * see CREDITS.txt): the count and the cached eligibility answer, both
 * written by the persistence mixin and read through
 * {@link PrestigeSystem}.
 */
public interface PrestigeDataAccess {

    int dmzrevamp$getPrestigeCount();

    void dmzrevamp$setPrestigeCount(int count);

    boolean dmzrevamp$isPrestigeEligibilityKnown();

    boolean dmzrevamp$isPrestigeEligible();

    void dmzrevamp$setPrestigeEligibility(boolean known, boolean eligible);
}
//?}
