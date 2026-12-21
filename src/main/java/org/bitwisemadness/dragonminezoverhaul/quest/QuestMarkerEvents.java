//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;

/**
 * The marker and route services' forge wiring (issues #29, #30 and #31):
 * one refresh per player per interval on the server tick, an immediate
 * cache drop when a player changes dimension, a full forget on logout and
 * a clear on server stop. Teleports need no event here - both services
 * read a jump no walk could produce out of the positions they are handed
 * every tick. Every hook reads DragonMine Z's own quest and pod state
 * through {@link ObjectivePlan#forPlayer} and {@link RoutePlanner}, and
 * DMZ Sparking's story target through {@link StoryBridge}, so the sync
 * tracks whatever the pack's quests, datapack destinations and story
 * beats say without a table of ours.
 */
public final class QuestMarkerEvents {

    /** The lookups every production plan resolves through. */
    private static final ObjectiveTargets TARGETS = new DmzObjectiveTargets();

    private static final QuestMarkerService SERVICE = new QuestMarkerService(
            OverhaulConfig::markersEnabled, System::currentTimeMillis);

    private static final QuestRouteService ROUTE = new QuestRouteService(
            OverhaulConfig::routeGuideEnabled, System::currentTimeMillis);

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
        ROUTE.onTick();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Optional<MarkerTarget> anchor = SERVICE.sync(player.getUUID(),
                    player.level().dimension().location(), player.blockPosition(),
                    () -> planFor(player),
                    packet -> send(player, packet));
            syncRoute(player, anchor.orElse(null));
        }
    }

    /**
     * The marker plan for one refresh: DMZ Sparking's story target leads
     * when the bridge is on and the story wins, the tracked quest
     * otherwise.
     *
     * @param player the tracked player
     * @return the plan to sync
     */
    private static Optional<ObjectivePlan> planFor(ServerPlayer player) {
        Optional<ObjectivePlan> story = StoryBridge.read(
                OverhaulConfig.storyBridgeEnabled(),
                () -> ModList.get().isLoaded("dmzsparking"),
                () -> StoryBridge.plan(player));
        return StoryBridge.choose(story,
                () -> ObjectivePlan.forPlayer(player, TARGETS,
                        OverhaulConfig.markersShowNonLocationObjectives()),
                OverhaulConfig.storyBridgePreferStory());
    }

    /** A dimension change can move every anchor, so the answers drop. */
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SERVICE.invalidate(player.getUUID());
            ROUTE.invalidate(player.getUUID());
        }
    }

    /** A leaving player's marker and route state is not carried into the next join. */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SERVICE.forget(player.getUUID());
            ROUTE.forget(player.getUUID());
        }
    }

    /** The next world starts from empty marker and route state. */
    public static void onServerStopping(ServerStoppingEvent event) {
        SERVICE.clear();
        ROUTE.clear();
    }

    private static void syncRoute(ServerPlayer player, MarkerTarget target) {
        ROUTE.sync(player.getUUID(), player.level().dimension().location(),
                player.blockPosition(), target,
                () -> RoutePlanner.unlockState(player),
                () -> RoutePlanner.hopsFor(player, target),
                packet -> OverhaulNetwork.CHANNEL.send(
                        PacketDistributor.PLAYER.with(() -> player), packet));
    }

    private static void send(ServerPlayer player, MarkerPacketS2C packet) {
        OverhaulNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
//?}
