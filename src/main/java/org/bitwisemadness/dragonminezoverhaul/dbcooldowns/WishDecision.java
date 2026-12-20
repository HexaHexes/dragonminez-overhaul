//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * The wish guard's verdict for one wish: blocked for the given time, ready
 * to spend the carried ticket, or untimed because this mod does not time
 * the wish at all (charter issue #36 step 2).
 *
 * @param state which of the three verdicts this is
 * @param remainingMillis time left before the set is available again,
 *     only meaningful when blocked
 * @param ticket the pending spend to commit on a successful grant, only
 *     meaningful when ready
 */
public record WishDecision(State state, long remainingMillis, WishTicket ticket) {

    /** The four verdicts a wish can receive. */
    public enum State {
        /** The wish is not timed by this mod: feature off, set unknown. */
        UNTIMED,
        /** The identity wanted a character and none is ready; the wish is refused. */
        PENDING,
        /** The wish runs into a live cooldown. */
        BLOCKED,
        /** The wish may proceed; its ticket commits the cooldown on success. */
        READY
    }

    /**
     * Builds the untimed verdict.
     *
     * @return a verdict that neither blocks nor spends
     */
    public static WishDecision untimed() {
        return new WishDecision(State.UNTIMED, 0L, null);
    }

    /**
     * Builds the pending verdict - the identity wanted a character and the
     * provider has none ready. Nothing is spent, and the wish is refused
     * with the pending message rather than a time.
     *
     * @return a verdict that refuses the wish without naming a time
     */
    public static WishDecision pendingVerdict() {
        return new WishDecision(State.PENDING, 0L, null);
    }

    /**
     * Builds the blocked verdict.
     *
     * @param remainingMillis time left before the set is available again
     * @return a verdict that blocks for the given time
     */
    public static WishDecision blocked(long remainingMillis) {
        return new WishDecision(State.BLOCKED, remainingMillis, null);
    }

    /**
     * Builds the ready verdict.
     *
     * @param ticket the pending spend to commit on a successful grant
     * @return a verdict that lets the wish through
     */
    public static WishDecision ready(WishTicket ticket) {
        return new WishDecision(State.READY, 0L, ticket);
    }

    /**
     * @return true when the wish runs into a live cooldown
     */
    public boolean blocked() {
        return state == State.BLOCKED;
    }

    /**
     * @return true when the identity wanted a character and none is ready
     */
    public boolean pending() {
        return state == State.PENDING;
    }

    /**
     * @return true when the wish may proceed and carries a ticket
     */
    public boolean ready() {
        return state == State.READY;
    }
}
//?}
