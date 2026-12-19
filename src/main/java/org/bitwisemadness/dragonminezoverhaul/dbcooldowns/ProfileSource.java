//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.UUID;

/**
 * Where the profile half of a personal cooldown key comes from.
 *
 * <p>Charter issue #36 section 4: the pack runs neither Character Slots nor
 * DMZ Ultra, so the only source that ships is the account path and every
 * {@link Identity} lands there. A later step replaces {@link #ACCOUNT} with
 * a {@code ModList}-probed provider; the seam exists so that change never
 * needs a mixin into an absent class.</p>
 */
@FunctionalInterface
public interface ProfileSource {

    /** The account path: keys carry no profile suffix at all. */
    ProfileSource ACCOUNT = (identity, player) -> "";

    /**
     * Resolves the profile suffix appended to a personal key.
     *
     * @param identity the configured personal-cooldown identity
     * @param player the account the timer belongs to
     * @return the suffix with its separator already included, or an empty
     *     string when the account path applies; null means "profile wanted
     *     but not ready yet"
     */
    String suffix(Identity identity, UUID player);
}
//?}
