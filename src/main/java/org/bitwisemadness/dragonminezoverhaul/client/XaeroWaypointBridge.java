//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;

/**
 * The Xaero waypoint bridge (issue #33): each client tick it diffs what
 * the sources want - the marker, the route hops in the player's own
 * dimension, later the radar balls - against the ledger and lets the
 * ledger drive the Xaero surface. A dimension change forgets the ledger
 * (the old world's waypoints died with it), logout drops the whole set
 * when the knob says so, and a disabled switch removes whatever we
 * pinned before going quiet.
 */
@Mod.EventBusSubscriber(modid = DragonMineZOverhaul.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class XaeroWaypointBridge {

    private static final WaypointLedger LEDGER = new WaypointLedger();
    private static XaeroWaypoints backend;
    private static ResourceLocation seenDimension;
    private static Map<String, WaypointLedger.WaypointView> ballViews = Map.of();
    private static long ticks;

    private XaeroWaypointBridge() {
    }

    /**
     * Client tick (END phase): re-sync the waypoints.
     *
     * @param event the client tick
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().level == null) {
            return;
        }
        if (!OverhaulConfig.mapXaeroEnabled() || !XaeroWaypoints.installed()) {
            reset();
            return;
        }
        if (backend == null) {
            backend = new XaeroWaypoints();
        }
        ticks++;
        ResourceLocation dimension = player.level().dimension().location();
        if (!dimension.equals(seenDimension)) {
            LEDGER.forgetAll();
            backend.forgetAll();
            seenDimension = dimension;
        }
        LEDGER.sync(desired(player, dimension), backend);
    }

    /**
     * A logging-out client drops the set when the knob says so.
     *
     * @param event the logout
     */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (OverhaulConfig.mapClearOnLogout()) {
            reset();
        }
    }

    private static void reset() {
        if (backend != null) {
            LEDGER.clear(backend);
        } else {
            LEDGER.forgetAll();
        }
        seenDimension = null;
        ballViews = Map.of();
    }

    private static Map<String, WaypointLedger.WaypointView> desired(
            LocalPlayer player, ResourceLocation dimension) {
        Map<String, WaypointLedger.WaypointView> desired = new HashMap<>();
        String color = OverhaulConfig.mapWaypointColor();
        ClientMarkerStore store = ClientMarkerStore.getInstance();
        MarkerPacketS2C marker = store.marker();
        if (marker != null && dimension.equals(marker.dimension())) {
            desired.put("marker", new WaypointLedger.WaypointView(
                    (int) Math.floor(marker.x()), (int) Math.floor(marker.y()),
                    (int) Math.floor(marker.z()), trim(marker.label()), "Q",
                    color));
        }
        if (OverhaulConfig.mapHopsAsWaypoints()) {
            List<RouteHopS2C.Hop> hops = store.hops();
            for (int index = 0; index < hops.size(); index++) {
                RouteHopS2C.Hop hop = hops.get(index);
                if (!dimension.toString().equals(hop.dimension())) {
                    continue;
                }
                desired.put("hop-" + index, new WaypointLedger.WaypointView(
                        (int) Math.floor(hop.x()), (int) Math.floor(hop.y()),
                        (int) Math.floor(hop.z()), trim(hopLabel(hop)), "H",
                        color));
            }
        }
        desired.putAll(ballViews());
        return desired;
    }

    /**
     * The ball waypoints, re-read from DragonMine Z's radar state only on
     * the configured cadence and reused in between, so a slow refresh
     * never unpins the balls it already pinned.
     */
    private static Map<String, WaypointLedger.WaypointView> ballViews() {
        if (ticks % Math.max(1, OverhaulConfig.radarRefreshTicks()) == 0L) {
            ballViews = RadarBalls.plan(OverhaulConfig.radarWaypointsEnabled(),
                    () -> RadarBalls.heldDefinition(player()),
                    RadarBallReader::read,
                    OverhaulConfig.radarShowEarth(),
                    OverhaulConfig.radarShowNamek(),
                    OverhaulConfig.radarShowFused(),
                    OverhaulConfig.radarColor());
        }
        return ballViews;
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    private static String hopLabel(RouteHopS2C.Hop hop) {
        if (hop.name() == null || hop.name().isBlank()) {
            return hop.dimension();
        }
        return hop.translate() ? Component.translatable(hop.name()).getString()
                : hop.name();
    }

    private static String trim(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 64 ? text : text.substring(0, 64);
    }
}
//?}
