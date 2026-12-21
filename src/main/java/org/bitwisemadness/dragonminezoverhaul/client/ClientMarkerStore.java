//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;

/**
 * The client's holder for the latest synced marker and route hops (issue
 * #32): the packet handlers write here, the HUD reads here. A clear
 * packet empties its side, a player who changes dimension drops both
 * sides - the server re-syncs from the new one - and logout clears the
 * whole store.
 */
public final class ClientMarkerStore {

    private static final ClientMarkerStore INSTANCE = new ClientMarkerStore();

    private MarkerPacketS2C marker;
    private List<RouteHopS2C.Hop> hops = List.of();
    private ResourceLocation playerDimension;

    private ClientMarkerStore() {
    }

    /** @return the one client-side store */
    public static ClientMarkerStore getInstance() {
        return INSTANCE;
    }

    /**
     * Stores the latest marker, or drops it when the packet is the
     * server's clear.
     *
     * @param playerDimension the dimension the player stood in when the
     *     packet arrived, may be null
     * @param packet the marker packet
     */
    public void updateMarker(ResourceLocation playerDimension,
            MarkerPacketS2C packet) {
        this.playerDimension = playerDimension;
        boolean cleared = packet.label().isEmpty() && packet.hint().isEmpty();
        marker = cleared ? null : packet;
    }

    /**
     * Stores the latest route; an empty hop list is the server's clear.
     *
     * @param packet the route packet
     */
    public void updateRoute(RouteHopS2C packet) {
        hops = List.copyOf(packet.hops());
    }

    /**
     * Drops everything when the player has moved to another dimension
     * since the last packet arrived; the server re-syncs from there.
     *
     * @param currentDimension the dimension the player stands in now
     */
    public void keepFresh(ResourceLocation currentDimension) {
        if (playerDimension == null || currentDimension == null
                || playerDimension.equals(currentDimension)) {
            return;
        }
        marker = null;
        hops = List.of();
        playerDimension = currentDimension;
    }

    /** @return the latest marker, or null when none is showing */
    public MarkerPacketS2C marker() {
        return marker;
    }

    /** @return the latest route hops, empty when none is showing */
    public List<RouteHopS2C.Hop> hops() {
        return hops;
    }

    /** Forgets everything (logout). */
    public void clear() {
        marker = null;
        hops = List.of();
        playerDimension = null;
    }
}
//?}
