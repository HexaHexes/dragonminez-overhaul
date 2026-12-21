//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

/**
 * The bounded slice of work one player's marker search may spend in a
 * refresh cycle (issue #29, async search discipline). The service hands a
 * fresh budget to every search; a resolver that runs out answers empty and
 * marks the budget deferred, so the next refresh picks the search up where
 * it stopped instead of the server thread paying for it all at once.
 */
public final class SearchBudget {

    private int remaining;
    private boolean deferred;

    private SearchBudget(int remaining) {
        this.remaining = remaining;
    }

    /**
     * @param ticks the ticks one search may spend (floored at one)
     * @return a full budget
     */
    public static SearchBudget ticks(int ticks) {
        return new SearchBudget(Math.max(1, ticks));
    }

    /**
     * Spends one unit of work.
     *
     * @return true when the work may proceed, false when the slice is spent
     */
    public boolean spend() {
        if (remaining <= 0) {
            return false;
        }
        remaining--;
        return true;
    }

    /**
     * Marks the search as cut short by the budget rather than answered.
     * The service retries a deferred search on the next refresh instead of
     * waiting out the cache TTL.
     */
    public void defer() {
        deferred = true;
    }

    /** @return whether the search stopped on its budget */
    public boolean deferred() {
        return deferred;
    }

    /** @return how much work is left */
    public int remaining() {
        return remaining;
    }
}
//?}
