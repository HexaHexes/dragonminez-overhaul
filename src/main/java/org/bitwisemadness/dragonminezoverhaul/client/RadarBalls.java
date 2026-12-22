//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.common.dragonball.DragonRadarDefinition;
import com.dragonminez.common.init.item.DragonRadarItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.bitwisemadness.dragonminezoverhaul.client.WaypointLedger.WaypointView;

/**
 * The radar ball planner (issue #34): turns DragonMine Z's client radar
 * state into the transient waypoints we want pinned. The state is
 * already scoped to whatever radar the player holds - DMZ's own server
 * scan decides which ball sets it carries, so the Earth/Namek/Fused
 * parity is DragonMine Z's data, not a table of ours - and this planner
 * only gates it per held-radar kind, keys each ball by its position (the
 * only identity DMZ exposes), and labels them generically. Both reads
 * are injected suppliers, so the suite can count them: a disabled bridge
 * or a radar-less player reads nothing at all.
 */
public final class RadarBalls {

    /** The generic label for a tracked ball; DMZ names no per-ball identity. */
    private static final String BALL_LABEL = "Dragon Ball";

    private RadarBalls() {
    }

    /** The radar kinds the config gates. */
    public enum Kind {
        /** The plain Earth radar. */
        EARTH,
        /** The Namek radar. */
        NAMEK,
        /** The fused radar. */
        FUSED
    }

    /**
     * @param definition the held radar's definition
     * @return which config gate covers it - the fused radar is told apart
     *     by its own definition id, the others by their ball set
     */
    public static Kind kindOf(DragonRadarDefinition definition) {
        String id = definition.getId();
        if (id != null && id.contains("fused")) {
            return Kind.FUSED;
        }
        String ballSet = definition.getBallSetId();
        return "namek".equals(ballSet) ? Kind.NAMEK : Kind.EARTH;
    }

    /**
     * The radar definition the player carries, or empty without one.
     *
     * @param player the local player
     * @return the first radar's definition found in the inventory
     */
    public static Optional<DragonRadarDefinition> heldDefinition(Player player) {
        if (player == null) {
            return Optional.empty();
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).getItem()
                    instanceof DragonRadarItem radar) {
                return Optional.ofNullable(
                        com.dragonminez.common.dragonball.DragonBallDefinitions
                                .getRadar(radar.getRadarDefinitionId()));
            }
        }
        return Optional.empty();
    }

    /**
     * The ball waypoints to pin, or empty when nothing should show.
     *
     * @param enabled radarWaypoints.enabled
     * @param radar supplies the held radar's definition
     * @param state supplies DragonMine Z's tracked balls per ball set
     * @param showEarth the Earth radar's gate
     * @param showNamek the Namek radar's gate
     * @param showFused the fused radar's gate
     * @param color the waypoint color name
     * @return one waypoint per tracked ball, keyed by its position
     */
    public static Map<String, WaypointView> plan(boolean enabled,
            Supplier<Optional<DragonRadarDefinition>> radar,
            Supplier<Map<String, List<BlockPos>>> state, boolean showEarth,
            boolean showNamek, boolean showFused, String color) {
        if (!enabled) {
            return Map.of();
        }
        Optional<DragonRadarDefinition> held = radar.get();
        if (held.isEmpty()) {
            return Map.of();
        }
        boolean show = switch (RadarBalls.kindOf(held.get())) {
            case EARTH -> showEarth;
            case NAMEK -> showNamek;
            case FUSED -> showFused;
        };
        if (!show) {
            return Map.of();
        }
        Map<String, List<BlockPos>> tracked = state.get();
        if (tracked == null || tracked.isEmpty()) {
            return Map.of();
        }
        Map<String, WaypointView> desired = new HashMap<>();
        for (Map.Entry<String, List<BlockPos>> entry : tracked.entrySet()) {
            for (BlockPos position : entry.getValue()) {
                String key = "ball-" + position.getX() + ":" + position.getY()
                        + ":" + position.getZ();
                desired.put(key, new WaypointView(position.getX(), position.getY(),
                        position.getZ(), BALL_LABEL, "B", color));
            }
        }
        return desired;
    }
}
//?}
