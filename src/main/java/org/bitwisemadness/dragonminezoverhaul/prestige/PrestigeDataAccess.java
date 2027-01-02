//? if forge {
package org.bitwisemadness.dragonminezoverhaul.prestige;

/**
 * The prestige counters DragonMine Z carries on {@code StatsData}
 * (design derived from DragonMineZ-Overhaul by lirou-coder, GPL-3.0 -
 * see CREDITS.txt): the count and the cached eligibility answer, both
 * written by the persistence mixin and read through
 * {@link PrestigeSystem}.
 */
public interface PrestigeDataAccess {

    int overhaul$getPrestigeCount();

    void overhaul$setPrestigeCount(int count);

    boolean overhaul$isPrestigeEligibilityKnown();

    boolean overhaul$isPrestigeEligible();

    void overhaul$setPrestigeEligibility(boolean known, boolean eligible);
}
//?}
