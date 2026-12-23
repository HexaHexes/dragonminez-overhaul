//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import com.dragonminez.common.init.entities.dragon.DragonWishEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * Tags a summoned dragon with the identity that summoned it, so the wish
 * guard consults that identity's timer rather than trusting the packet's
 * sender claim (charter issue #36 step 2; the character suffix rides along
 * from step 7, issue #53). The tag rides the entity's persistent data, so
 * it survives saves and chunk loads with the dragon.
 *
 * <p>DragonMineZ tracks ownership by display name, which outlives nothing:
 * the claim taken here is the name's account and character, captured while
 * that name can still be vouched for. A claim only lands on a resolved
 * identity - one that is pending (provider present, no character ready)
 * leaves the dragon unclaimed until an interaction resolves it.</p>
 */
public final class WishOwner {

    /**
     * The persistent-data key the claim is stored under. Public so the
     * gametest harness can write the same claim the summon path writes
     * once an identity resolves (its players never join the player list,
     * so the live claim path has nothing to vouch for).
     */
    public static final String TAG = "dragonminez_overhaul_wish_owner";

    /** The message key a stale claim answers with. */
    private static final String PENDING_KEY =
            "message.dragonminez_overhaul.dbcooldowns.pending";

    /**
     * Summon path: a fresh dragon claims its summoner by the owner name
     * DragonMineZ set before adding it to the level. Chunk reloads keep
     * whatever claim they carry; an unclaimed one is repaired on the first
     * owner interaction.
     *
     * @param event the join event DragonMineZ's summon passes through
     */
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()
                || !OverhaulConfig.dbCooldownsEnabled()) {
            return;
        }
        if (!(event.getEntity() instanceof DragonWishEntity dragon)) {
            return;
        }
        claimIfAbsent(dragon, currentIdentity(dragon));
    }

    /**
     * Repair and staleness path. An owner interacting with an unclaimed
     * dragon - one that predates this feature or outlived its claim -
     * claims it here, where DragonMineZ's own owner-name check already
     * vouched for the account. An owner whose identity moved off the claim
     * (a character switch) is told the dragon is not hearing anyone yet,
     * and the interaction does not open the wish.
     *
     * @param event the interaction with the dragon
     */
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || !OverhaulConfig.dbCooldownsEnabled()) {
            return;
        }
        if (!(event.getTarget() instanceof DragonWishEntity dragon)) {
            return;
        }
        CompoundTag tag = tagOf(dragon);
        String claimed = readIdentity(tag);
        if (claimed == null) {
            if (dragon.getOwnerName().equals(event.getEntity().getName().getString())) {
                String identity = currentIdentityFor(event.getEntity());
                if (identity != null) {
                    write(tag, identity);
                }
            }
            return;
        }
        if (dragon.getOwnerName().equals(event.getEntity().getName().getString())) {
            String current = currentIdentityFor(event.getEntity());
            if (current != null && !current.equals(claimed)) {
                event.setCanceled(true);
                if (OverhaulConfig.showCooldownMessage()) {
                    event.getEntity().sendSystemMessage(Component.translatable(PENDING_KEY));
                }
            }
        }
    }

    /**
     * The identity a summoned dragon's cooldown belongs to.
     *
     * @param dragon a dragon that may carry a claim
     * @return the claimed identity string (uuid, then any character
     *     suffix), or null when the dragon is unclaimed
     */
    public static String claimedIdentity(Entity dragon) {
        return readIdentity(tagOf(dragon));
    }

    /**
     * Writes the claim when the dragon has none; an existing claim always
     * wins, so a repair can never steal it.
     */
    private static void claimIfAbsent(DragonWishEntity dragon, String identity) {
        if (identity == null) {
            return;
        }
        CompoundTag tag = tagOf(dragon);
        if (readIdentity(tag) == null) {
            write(tag, identity);
        }
    }

    private static String currentIdentity(DragonWishEntity dragon) {
        MinecraftServer server = dragon.level().getServer();
        if (server == null) {
            return null;
        }
        ServerPlayer summoner = server.getPlayerList().getPlayerByName(dragon.getOwnerName());
        return summoner == null ? null : currentIdentityFor(summoner);
    }

    private static String currentIdentityFor(Player player) {
        String suffix = CharacterIdentity.SOURCE.suffix(
                Identity.parse(OverhaulConfig.personalCooldownScope()), player.getUUID());
        // A pending identity claims nothing: the dragon stays unclaimed
        // until the provider can name a character.
        return suffix == null ? null : player.getUUID() + suffix;
    }

    private static CompoundTag tagOf(Entity entity) {
        return entity.getPersistentData();
    }

    /**
     * Writes the claim onto persistent data.
     *
     * @param tag the persistent data to write into
     * @param identity the identity string, uuid first
     */
    static void write(CompoundTag tag, String identity) {
        tag.putString(TAG, identity);
    }

    /**
     * Reads the claim back.
     *
     * @param tag the persistent data to read from
     * @return the identity string, or null when absent or not a uuid-led
     *     value
     */
    static String readIdentity(CompoundTag tag) {
        String stored = tag.getString(TAG);
        if (CharacterIdentity.parse(stored).isEmpty()) {
            return null;
        }
        return stored;
    }

    /**
     * Whether the tag names exactly this identity.
     *
     * @param tag the persistent data holding the claim
     * @param identity the identity string in question
     * @return true when the claim is present and matches
     */
    static boolean matches(CompoundTag tag, String identity) {
        String claimed = readIdentity(tag);
        return claimed != null && claimed.equals(identity);
    }

    /**
     * Whether the tag names a different identity than this one - the state
     * a character switch or a renamed account runs into.
     *
     * @param tag the persistent data holding the claim
     * @param identity the identity string in question
     * @return true when the claim is present and does not match
     */
    static boolean isStale(CompoundTag tag, String identity) {
        String claimed = readIdentity(tag);
        return claimed != null && !claimed.equals(identity);
    }
}
//?}
