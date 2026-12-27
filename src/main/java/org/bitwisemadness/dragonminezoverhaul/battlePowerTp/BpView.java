//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.BpSnapshotS2C;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;

/**
 * The battle-power view's two halves (charter issue #42, step 4): the
 * server computes a player's {@link BpSnapshot} - settings plus the two
 * battle powers - and pushes it on login, every tenth tick and after
 * every config change; the client stores the latest snapshot and the
 * display surfaces read only it.
 *
 * <p>{@link #view} is dual-sided like the absorbed mod's: the synced
 * snapshot when one has arrived, a fresh server-side computation
 * otherwise. On a dedicated client the pre-sync fallback computes from
 * the local defaults - a tiny window the ten-tick heartbeat closes; the
 * absorbed mod covered it by shipping balance-config bytes, which we
 * deliberately drop (the settings ride the snapshot - smaller payload,
 * same information).</p>
 */
public final class BpView {

    private static volatile BpSnapshot client;

    private BpView() {
    }

    /**
     * The player's battle-power view: the synced snapshot when the client
     * has one, a fresh computation otherwise.
     *
     * @param statsData the player's stats
     * @return the view
     */
    public static BpSnapshot view(StatsData statsData) {
        BpSnapshot synced = client;
        if (synced != null) {
            return synced;
        }
        BattlePowerSettings settings = BattlePowerTp.settings();
        return new BpSnapshot(settings,
                BattlePowerSources.base(statsData),
                BattlePowerSources.current(statsData));
    }

    /**
     * Stores the synced snapshot (client side).
     *
     * @param snapshot the server's view
     */
    public static void applyClient(BpSnapshot snapshot) {
        client = snapshot;
    }

    /** Clears the synced snapshot (client logout). */
    public static void clearClient() {
        client = null;
    }

    /**
     * Computes and pushes one player's view.
     *
     * @param player the viewer to sync
     */
    public static void send(ServerPlayer player) {
        if (!OverhaulConfig.battlePowerTpEnabled()) {
            return;
        }
        StatsData statsData = statsOf(player);
        if (statsData == null) {
            return;
        }
        OverhaulNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new BpSnapshotS2C(snapshot(statsData)));
    }

    /**
     * Pushes every online player's view - the config-change hook.
     *
     * @param server the server whose players to sync
     */
    public static void syncAll(MinecraftServer server) {
        if (!OverhaulConfig.battlePowerTpEnabled()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            send(player);
        }
    }

    /**
     * The ten-tick heartbeat (server side): keeps the client's clocks and
     * factors fresh between event-driven syncs.
     *
     * @param event the player tick
     */
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % 10 != 0) {
            return;
        }
        send(player);
    }

    /**
     * Computes one player's view server-side.
     *
     * @param statsData the player's stats
     * @return the fresh view
     */
    public static BpSnapshot snapshot(StatsData statsData) {
        BattlePowerSettings settings = BattlePowerTp.settings();
        return new BpSnapshot(settings,
                BattlePowerSources.base(statsData),
                BattlePowerSources.current(statsData));
    }

    private static StatsData statsOf(ServerPlayer player) {
        return StatsProvider.get(StatsCapability.INSTANCE, player)
                .resolve()
                .orElse(null);
    }

    /**
     * The server the fixes' config-change hooks sync against.
     *
     * @return the running server, or null before it exists
     */
    public static MinecraftServer server() {
        return ServerLifecycleHooks.getCurrentServer();
    }
}
//?}
