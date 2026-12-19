//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * Where the service gets the live store - the seam every write goes
 * through, so "the feature is off" is one null away from "nothing was
 * touched" (charter issue #36, acceptance: enabled=false writes nothing).
 */
public interface CooldownDataAccess {

    /**
     * Resolves the store, creating and migrating it on first use.
     *
     * @return the live store, or null while the feature is off or before a
     *     level is loaded
     */
    CooldownData get();

    /**
     * Writes the store to disk now.
     *
     * <p>Must be a no-op while the store is unresolved: a disabled feature
     * creates no file, so there is nothing to flush.</p>
     */
    void flush();
}
//?}
