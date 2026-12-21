//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;

/**
 * The marker service's forge wiring (issue #29): one refresh per player
 * per interval on the server tick, an immediate cache drop when a player
 * changes dimension, a full forget on logout and a clear on server stop.
 * Teleports need no event here - the service reads a jump no walk could
 * produce out of the positions it is handed every tick. Every hook reads
 * DragonMine Z's own quest state through {@link ObjectivePlan#forPlayer},
 * so the sync tracks whatever the pack's quests say without a table of
 * ours.
 */
public final class QuestMarkerEvents {

    /** The lookups every production plan resolves through. */
    private static final ObjectiveTargets TARGETS = new DmzObjectiveTargets();

    private static final QuestMarkerService SERVICE = new QuestMarkerService(
            OverhaulConfig::markersEnabled, System::currentTimeMillis);

    private QuestMarkerEvents() {
    }

    /** Refreshes every online player once their interval is due. */
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        SERVICE.onTick();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SERVICE.sync(player.getUUID(), player.level().dimension().location(),
                    player.blockPosition(),
                    () -> ObjectivePlan.forPlayer(player, TARGETS,
                            OverhaulConfig.markersShowNonLocationObjectives()),
                    packet -> send(player, packet));
        }
    }

    /** A dimension change can move every anchor, so the answers drop. */
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SERVICE.invalidate(player.getUUID());
        }
    }

    /** A leaving player's marker state is not carried into the next join. */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SERVICE.forget(player.getUUID());
        }
    }

    /** The next world starts from an empty marker state. */
    public static void onServerStopping(ServerStoppingEvent event) {
        SERVICE.clear();
    }

    private static void send(ServerPlayer player, MarkerPacketS2C packet) {
        OverhaulNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
//?}
