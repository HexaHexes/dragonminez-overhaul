//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * Whether one cooldown key serves every player or one key per account.
 *
 * <p>The value is persisted with the timers, so a world that was running the
 * source mod's shared mode keeps it after the jar swap (charter issue #36
 * step 1).</p>
 */
public enum Scope {

    /** One timer per server account: players do not share each other's wait. */
    PERSONAL,

    /** One timer for the whole server: the first wish locks everyone out. */
    SHARED
}
//?}
