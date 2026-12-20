//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * The character-aware {@link ProfileSource}: a player's timer is keyed to
 * the character slot they are playing, shared across the account, or
 * resolved provider-first with an account fallback - the
 * {@code personalCooldownScope} knob's three answers (charter issue #36
 * step 7, issue #53).
 *
 * <p>Verdicts per identity: {@code ACCOUNT} always returns the account
 * path. {@code AUTO} and {@code CHARACTER} consult the provider when it is
 * installed - a resolved character appends the identity suffix, an
 * unresolved one returns null ("wanted but not ready", which the guard
 * reads as pending) and an absent provider degrades to the account path.
 * The suffix shape is the absorbed mod's: {@code @<provider>@<characterId>},
 * appended after the account key.</p>
 */
public final class CharacterIdentity implements ProfileSource {

    /** The provider id the suffix names, matching the mod's own id. */
    public static final String PROVIDER_ID = CharacterSlots.MOD_ID;

    /** The separator that frames the provider id inside a suffix. */
    private static final char SEPARATOR = '@';

    /** The production source: the real provider probe and API. */
    public static final CharacterIdentity SOURCE = new CharacterIdentity(
            CharacterSlots::present, CharacterIdentity::activeCharacterId);

    private final BooleanSupplier present;
    private final Function<UUID, Optional<String>> activeCharacterId;

    /**
     * @param present whether the provider mod is installed
     * @param activeCharacterId the player's active character id, empty when
     *     none is active
     */
    CharacterIdentity(BooleanSupplier present,
            Function<UUID, Optional<String>> activeCharacterId) {
        this.present = present;
        this.activeCharacterId = activeCharacterId;
    }

    @Override
    public String suffix(Identity identity, UUID player) {
        if (identity == Identity.ACCOUNT) {
            return "";
        }
        if (!this.present.getAsBoolean()) {
            return "";
        }
        return this.activeCharacterId.apply(player)
                .map(id -> SEPARATOR + PROVIDER_ID + SEPARATOR + id)
                .orElse(null);
    }

    private static Optional<String> activeCharacterId(UUID player) {
        net.minecraft.server.MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        return CharacterSlots.activeCharacterId(player, server);
    }

    /**
     * Splits a stored identity string (the ownership tag's shape) into its
     * account uuid and suffix parts.
     *
     * @param identity an identity string, uuid first
     * @return the uuid and the suffix that followed it, empty when absent
     */
    public static Optional<UuidSuffix> parse(String identity) {
        if (identity == null || identity.length() < 36) {
            return Optional.empty();
        }
        try {
            UUID uuid = UUID.fromString(identity.substring(0, 36));
            return Optional.of(new UuidSuffix(uuid, identity.substring(36)));
        } catch (IllegalArgumentException corrupt) {
            return Optional.empty();
        }
    }

    /**
     * An account uuid with the identity suffix that followed it in a stored
     * string.
     *
     * @param uuid the account
     * @param suffix the character suffix, empty on the account path
     */
    public record UuidSuffix(UUID uuid, String suffix) {
    }
}
//?}
