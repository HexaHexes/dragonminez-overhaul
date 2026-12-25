//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.CooldownSyncS2C;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;

/**
 * The dormant visual's server half (issue #49): pushes the wish cooldown
 * clocks to viewers as {@link CooldownSyncS2C} - on login, after every
 * timer write, and on the periodic heartbeat while anything runs. Gated
 * on the {@code dormantVisual} knob: off means not one packet leaves the
 * server, and the client's render branch answers false on its own.
 */
public final class DormantSync {

    private DormantSync() {
    }

    /**
     * Pushes one viewer's clocks. A pending identity pends no timer and
     * answers inactive, like the guard does.
     *
     * @param player the viewer to sync
     */
    public static void sync(ServerPlayer player) {
        if (!OverhaulConfig.dormantVisual()
                || !OverhaulConfig.dbCooldownsEnabled()) {
            return;
        }
        DbCooldowns service = DbCooldowns.getInstance();
        if (service == null) {
            return;
        }
        CooldownSyncS2C packet = new CooldownSyncS2C(
                seconds(service, BallSet.EARTH, player) > 0,
                seconds(service, BallSet.EARTH, player),
                seconds(service, BallSet.NAMEK, player) > 0,
                seconds(service, BallSet.NAMEK, player),
                seconds(service, BallSet.SUPER, player) > 0,
                seconds(service, BallSet.SUPER, player));
        OverhaulNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player), packet);
    }

    /**
     * Pushes every online viewer's clocks - the timer-write hook.
     */
    public static void syncAll() {
        if (!OverhaulConfig.dormantVisual()
                || !OverhaulConfig.dbCooldownsEnabled()) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sync(player);
        }
    }

    private static int seconds(DbCooldowns service, BallSet set,
            ServerPlayer player) {
        WishDecision decision = service.checkWish(set, player.getUUID());
        if (!decision.blocked()) {
            return 0;
        }
        long seconds = decision.remainingMillis() / 1000L;
        return (int) Math.min(Integer.MAX_VALUE, seconds);
    }
}
//?}
