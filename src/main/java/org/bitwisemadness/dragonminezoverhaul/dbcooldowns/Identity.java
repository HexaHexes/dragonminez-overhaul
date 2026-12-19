//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * Which account a {@link Scope#PERSONAL} timer is keyed to.
 *
 * <p>The pack ships neither Character Slots nor DMZ Ultra, so no
 * character-profile provider exists and every identity resolves to the
 * account path (charter issue #36 section 4). The seam that would swap in a
 * provider is {@link ProfileSource}; nothing here touches a class that may
 * be absent.</p>
 */
public enum Identity {

    /** Use a provider when one is installed, otherwise the account path. */
    AUTO,

    /** One timer per server account. */
    ACCOUNT,

    /** One timer per character slot, once a provider is wired in. */
    CHARACTER;

    /**
     * Reads an identity from its config spelling, falling back to
     * {@link #AUTO} rather than failing a world over a hand-edited file.
     *
     * @param name the configured name, may be null
     * @return the matching identity, or {@link #AUTO}
     */
    public static Identity parse(String name) {
        for (Identity identity : values()) {
            if (identity.name().equals(name)) {
                return identity;
            }
        }
        return AUTO;
    }
}
//?}
