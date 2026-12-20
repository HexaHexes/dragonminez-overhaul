//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * The wish-flow lang keys in one place, so the mixins and the ownership
 * path answer with the same strings (charter issue #36 step 2; the pending
 * key is step 7's, issue #53).
 */
public final class CooldownKeys {

    private static final String PREFIX = "message.dragonminez_overhaul.dbcooldowns";

    /** Tells the player their character is not ready to wish yet. */
    public static final String PENDING = PREFIX + ".pending";

    private CooldownKeys() {
    }

    /**
     * The blocked message key for one ball set - the set's dragon is named
     * in the key's text, the remaining time is the placeholder.
     *
     * @param set the timed ball set
     * @return the per-set blocked key
     */
    public static String blocked(BallSet set) {
        return PREFIX + ".blocked." + set.key;
    }
}
//?}
