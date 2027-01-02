//? if forge {
package org.bitwisemadness.dragonminezoverhaul.compat;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.bitwisemadness.dragonminezoverhaul.LoaderAccess;

/**
 * The foreign prestige-mod check (design derived from
 * DragonMineZ-Overhaul by lirou-coder, GPL-3.0 - see CREDITS.txt): when
 * another prestige mod owns the feature, this layer stands down -
 * {@link #isPresent()} gates {@code PrestigeSystem.enabled()} - and the
 * login notice says so once, so a silently disabled button never
 * confuses the player.
 */
public final class DmzPrestigeCompat {

    /** The other prestige mod's id. */
    private static final String PRESTIGE_MOD_ID = "dmzprestige";

    private DmzPrestigeCompat() {
    }

    /**
     * Whether the foreign prestige mod is installed.
     *
     * @return true only when that mod is present
     */
    public static boolean isPresent() {
        return LoaderAccess.isLoaded(PRESTIGE_MOD_ID);
    }

    /**
     * The one-time login notice while the foreign mod owns prestige.
     *
     * @param event the login event
     */
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (isPresent() && event.getEntity() instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.translatable(
                    "message.dragonminez_overhaul.prestige.compat"));
        }
    }
}
//?}
