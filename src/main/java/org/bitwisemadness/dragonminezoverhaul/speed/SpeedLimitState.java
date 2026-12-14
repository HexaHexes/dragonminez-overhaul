//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import net.minecraft.world.entity.player.Player;

/**
 * The self-imposed SPD movement limit (overhaul issue #1 WP4):
 * derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) - see
 * CREDITS.txt. The player caps the bonuses the speed surface grants
 * themselves - a governor for high-SPD builds - stored server-side in
 * the player's persistent data and mirrored on the client for the
 * radial UI, clamped to the 5..100 band in steps of five.
 */
public final class SpeedLimitState {

    /** The player-data key the limit is stored under. */
    private static final String NBT_KEY = "dragonminez_overhaul_speed_limit";

    /** The client's mirror (server values arrive through the sync packet). */
    private static volatile int clientValue = 100;

    private SpeedLimitState() {
    }

    /**
     * @param player the player to read (null reads as no limit)
     * @return the limit percent (5..100, steps of five)
     */
    public static int get(Player player) {
        if (player == null) {
            return 100;
        }
        if (player.level().isClientSide()) {
            return clamp(clientValue);
        }
        return clamp(player.getPersistentData().contains(NBT_KEY)
                ? player.getPersistentData().getInt(NBT_KEY) : 100);
    }

    /**
     * Stores the limit on the server side.
     *
     * @param player the player to write
     * @param value the wanted percent
     * @return the clamped value actually stored
     */
    public static int set(Player player, int value) {
        int clamped = clamp(value);
        player.getPersistentData().putInt(NBT_KEY, clamped);
        return clamped;
    }

    /**
     * Carries the limit across death and dimension changes (the clone
     * event) - the governor follows the player, not the body.
     *
     * @param from the original player
     * @param to the fresh body
     */
    public static void copy(Player from, Player to) {
        if (from.getPersistentData().contains(NBT_KEY)) {
            to.getPersistentData().putInt(NBT_KEY,
                    clamp(from.getPersistentData().getInt(NBT_KEY)));
        }
    }

    /**
     * @param value the server's value (sync packet)
     */
    public static void setClient(int value) {
        clientValue = clamp(value);
    }

    /**
     * @param value the raw percent
     * @return the value snapped into the 5..100 band, steps of five
     */
    private static int clamp(int value) {
        return Math.max(5, Math.min(100, (value / 5) * 5));
    }
}
//?}
