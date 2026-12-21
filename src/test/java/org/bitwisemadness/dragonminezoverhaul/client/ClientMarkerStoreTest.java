//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;
import org.junit.jupiter.api.Test;

/**
 * Pins the client marker store (issue #32): the latest marker and route
 * stay until the server clears them, a clear packet empties its side, a
 * player who changed dimension drops both sides until the server
 * re-syncs, and logout forgets everything.
 */
class ClientMarkerStoreTest {

    private static final ResourceLocation OVERWORLD =
            new ResourceLocation("minecraft:overworld");
    private static final ResourceLocation OTHER =
            new ResourceLocation("test:other");

    private static MarkerPacketS2C marker(String label) {
        return new MarkerPacketS2C(label, OTHER, 1.0D, 64.0D, 2.0D, "STRUCTURE");
    }

    private static MarkerPacketS2C clear() {
        return new MarkerPacketS2C("", OTHER, 0.0D, 0.0D, 0.0D, "");
    }

    private static RouteHopS2C.Hop hop(String dimension) {
        return new RouteHopS2C.Hop(dimension, 0.0D, 64.0D, 0.0D, "Hop", false);
    }

    /** The shared store, emptied so each test starts from a clean slate. */
    private static ClientMarkerStore store() {
        ClientMarkerStore store = ClientMarkerStore.getInstance();
        store.clear();
        return store;
    }

    @Test
    void aMarkerStaysUntilTheServerClearsIt() {
        ClientMarkerStore store = ClientMarkerStoreTest.store();
        MarkerPacketS2C packet = ClientMarkerStoreTest.marker("Quest step");
        store.updateMarker(OVERWORLD, packet);
        assertSame(packet, store.marker(), "the latest marker is held");

        store.updateMarker(OVERWORLD, ClientMarkerStoreTest.clear());
        assertNull(store.marker(), "the server's clear packet empties the marker");
    }

    @Test
    void theLatestRouteStaysUntilAnEmptyOneClearsIt() {
        ClientMarkerStore store = ClientMarkerStoreTest.store();
        RouteHopS2C.Hop hop = ClientMarkerStoreTest.hop("test:one");
        store.updateRoute(new RouteHopS2C(List.of(hop)));
        assertSame(hop, store.hops().get(0), "the latest chain is held");

        store.updateRoute(new RouteHopS2C(List.of()));
        assertTrue(store.hops().isEmpty(), "an empty chain is the server's clear");
    }

    @Test
    void aPlayerChangingDimensionDropsBothSides() {
        ClientMarkerStore store = ClientMarkerStoreTest.store();
        MarkerPacketS2C packet = ClientMarkerStoreTest.marker("Quest step");
        store.updateMarker(OVERWORLD, packet);
        store.updateRoute(new RouteHopS2C(List.of(ClientMarkerStoreTest.hop("test:one"))));

        store.keepFresh(OVERWORLD);
        assertSame(packet, store.marker(), "same dimension keeps the marker");
        assertTrue(!store.hops().isEmpty(), "same dimension keeps the route");

        store.keepFresh(OTHER);
        assertNull(store.marker(), "a dimension change drops the marker");
        assertTrue(store.hops().isEmpty(), "a dimension change drops the route");
    }

    @Test
    void logoutForgetsTheWholeStore() {
        ClientMarkerStore store = ClientMarkerStoreTest.store();
        store.updateMarker(OVERWORLD, ClientMarkerStoreTest.marker("Quest step"));
        store.updateRoute(new RouteHopS2C(List.of(ClientMarkerStoreTest.hop("test:one"))));
        store.clear();
        assertNull(store.marker(), "logout drops the marker");
        assertTrue(store.hops().isEmpty(), "logout drops the route");
    }
}
//?}
