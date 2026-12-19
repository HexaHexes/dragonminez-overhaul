//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.UUID;

import com.dragonminez.common.init.entities.dragon.DragonWishEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * Tags a summoned dragon with the account that summoned it, so the wish
 * guard consults that account's timer rather than trusting the packet's
 * sender claim (charter issue #36 step 2). The tag rides the entity's
 * persistent data, so it survives saves and chunk loads with the dragon.
 *
 * <p>DragonMineZ tracks ownership by display name, which outlives nothing:
 * the claim taken here is the name's account, captured while that name can
 * still be vouched for.</p>
 */
public final class WishOwner {

    /** The persistent-data key the claim is stored under. */
    static final String TAG = "dragonminez_overhaul_wish_owner";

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
        claimIfAbsent(dragon, summonerUuid(dragon));
    }

    /**
     * Repair path: an owner interacting with an unclaimed dragon - one that
     * predates this feature or outlived its claim - claims it here, where
     * DragonMineZ's own owner-name check already vouched for the account.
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
        if (dragon.getOwnerName().equals(event.getEntity().getName().getString())) {
            claimIfAbsent(dragon, event.getEntity().getUUID());
        }
    }

    /**
     * The account a summoned dragon's cooldown belongs to.
     *
     * @param dragon a dragon that may carry a claim
     * @return the claimed account, or null when the dragon is unclaimed
     */
    public static UUID claimedUuid(Entity dragon) {
        return readUuid(tagOf(dragon));
    }

    /**
     * Writes the claim when the dragon has none; an existing claim always
     * wins, so a repair can never steal it.
     */
    private static void claimIfAbsent(DragonWishEntity dragon, UUID uuid) {
        if (uuid == null) {
            return;
        }
        CompoundTag tag = tagOf(dragon);
        if (readUuid(tag) == null) {
            write(tag, uuid);
        }
    }

    private static UUID summonerUuid(DragonWishEntity dragon) {
        MinecraftServer server = dragon.level().getServer();
        if (server == null) {
            return null;
        }
        ServerPlayer summoner = server.getPlayerList().getPlayerByName(dragon.getOwnerName());
        return summoner == null ? null : summoner.getUUID();
    }

    private static CompoundTag tagOf(Entity entity) {
        return entity.getPersistentData();
    }

    /**
     * Writes the claim onto persistent data.
     *
     * @param tag the persistent data to write into
     * @param uuid the owning account
     */
    static void write(CompoundTag tag, UUID uuid) {
        tag.putString(TAG, uuid.toString());
    }

    /**
     * Reads the claim back.
     *
     * @param tag the persistent data to read from
     * @return the claimed account, or null when absent or unreadable
     */
    static UUID readUuid(CompoundTag tag) {
        String stored = tag.getString(TAG);
        if (stored.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(stored);
        } catch (IllegalArgumentException corrupt) {
            return null;
        }
    }

    /**
     * Whether the tag names exactly this account.
     *
     * @param tag the persistent data holding the claim
     * @param uuid the account in question
     * @return true when the claim is present and matches
     */
    static boolean matches(CompoundTag tag, UUID uuid) {
        UUID claimed = readUuid(tag);
        return claimed != null && claimed.equals(uuid);
    }

    /**
     * Whether the tag names a different account than this one - the state
     * an account whose old name was taken runs into.
     *
     * @param tag the persistent data holding the claim
     * @param uuid the account in question
     * @return true when the claim is present and does not match
     */
    static boolean isStale(CompoundTag tag, UUID uuid) {
        UUID claimed = readUuid(tag);
        return claimed != null && !claimed.equals(uuid);
    }
}
//?}
