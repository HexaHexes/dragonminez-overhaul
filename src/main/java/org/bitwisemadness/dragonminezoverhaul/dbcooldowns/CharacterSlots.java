//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.Optional;
import java.util.UUID;

import com.inmopx.dmzcharacterslots.api.CharacterSlotApi;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bitwisemadness.dragonminezoverhaul.LoaderAccess;

/**
 * The DMZ Characters Plus seam: the one place that touches the character
 * slots API, gated on the loader-presence check so a class that is never
 * loaded never resolves the foreign types (charter issue #36, step 7 -
 * issue #53). Everything upstream reads identities, not the API.
 *
 * <p>The integration uses only the public {@code CharacterSlotService}, so
 * unlike the absorbed mod's exact-version gate it tolerates newer provider
 * builds whose API has not moved.</p>
 */
public final class CharacterSlots {

    /** The provider mod's id, as its mods.toml declares it. */
    public static final String MOD_ID = "dmzcharacterslots";

    private CharacterSlots() {
    }

    /**
     * Whether the provider mod is installed. When false, every identity
     * degrades to the account path and nothing here is ever called.
     *
     * @return true when DMZ Characters Plus is loaded
     */
    public static boolean present() {
        return LoaderAccess.isLoaded(MOD_ID);
    }

    /**
     * The id of the character the player is currently playing.
     *
     * <p>The provider answers empty before a player's first character exists
     * and mid-switch it still names the outgoing character; callers that
     * need to pause during the swap handle that themselves. Never call
     * before {@link #present()} answered true - the API class would not
     * have loaded.</p>
     *
     * @param player the online player to ask about
     * @return the active character's id, or empty when none is active
     */
    public static Optional<String> activeCharacterId(ServerPlayer player) {
        return CharacterSlotApi.get().getActiveCharacter(player)
                .map(profile -> profile.characterId.toString());
    }

    /**
     * The id of the character an account was last playing - the offline
     * form of {@link #activeCharacterId(ServerPlayer)}.
     *
     * @param playerId the account to ask about
     * @param server the running server
     * @return the active character's id, or empty when none is active
     */
    public static Optional<String> activeCharacterId(UUID playerId, MinecraftServer server) {
        return CharacterSlotApi.get().getActiveCharacter(playerId, server)
                .map(profile -> profile.characterId.toString());
    }
}
//?}
