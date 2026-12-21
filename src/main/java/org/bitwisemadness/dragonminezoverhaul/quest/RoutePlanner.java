//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.spacepod.SpacePodDestinationDefinition;
import com.dragonminez.common.spacepod.SpacePodDestinationRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;

/**
 * The DragonMine Z backed route planner (issue #30): reads the live pod
 * destination registry, keeps the stops this player has unlocked, orders
 * them by unlock progression and converts the slice into wire hops at the
 * landing positions DragonMine Z itself resolves. Every dimension string
 * comes from the registry's data - this class names no dimension.
 */
public final class RoutePlanner {

    private RoutePlanner() {
    }

    /**
     * The fingerprint of what this player may currently pod to: the
     * unlocked destination ids in load order. The service re-keys its
     * cache on it, so an unlock change recomputes the route at the next
     * refresh.
     *
     * @param player the tracked player
     * @return the unlocked ids, joined
     */
    public static String unlockState(ServerPlayer player) {
        if (player == null) {
            return "";
        }
        StringBuilder state = new StringBuilder();
        for (SpacePodDestinationDefinition destination : destinations()) {
            if (unlocks(destination, player)) {
                state.append(destination.id()).append('|');
            }
        }
        return state.toString();
    }

    /**
     * The pod stops carrying this player from their dimension to the
     * marker's target dimension, or an empty list when no route exists.
     *
     * @param player the tracked player
     * @param target the marker's anchor
     * @return the hops in travel order
     */
    public static List<RouteHopS2C.Hop> hopsFor(ServerPlayer player,
            MarkerTarget target) {
        if (player == null || target == null) {
            return List.of();
        }
        String from = player.level().dimension().location().toString();
        String to = target.dimension().toString();
        boolean showLocked = OverhaulConfig.routeGuideShowLockedDestinations();
        List<SpacePodDestinationDefinition> route = RouteGuide.route(destinations(),
                destination -> UnlockRanks.rank(destination.unlockRules(),
                        QuestProgression::depth),
                destination -> showLocked || unlocks(destination, player),
                from, to, OverhaulConfig.routeGuideMaxHops());
        Vec3 landing = player.position();
        List<RouteHopS2C.Hop> hops = new ArrayList<>(route.size());
        for (SpacePodDestinationDefinition destination : route) {
            Vec3 position = destination.resolvePosition(landing);
            hops.add(new RouteHopS2C.Hop(destination.dimension(),
                    position.x, position.y, position.z,
                    destination.name(), destination.translate()));
        }
        return hops;
    }

    /** DragonMine Z's live destination list, empty before its load. */
    private static List<SpacePodDestinationDefinition> destinations() {
        List<SpacePodDestinationDefinition> destinations =
                SpacePodDestinationRegistry.getServerDestinations();
        return destinations == null ? List.of() : destinations;
    }

    /** One destination's unlock verdict; a failing test reads as locked. */
    private static boolean unlocks(SpacePodDestinationDefinition destination,
            ServerPlayer player) {
        try {
            return destination.unlockRules().test(player);
        } catch (RuntimeException | LinkageError broken) {
            return false;
        }
    }
}
//?}
