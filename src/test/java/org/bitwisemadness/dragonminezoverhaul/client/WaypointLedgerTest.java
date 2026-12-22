//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bitwisemadness.dragonminezoverhaul.client.WaypointLedger.Backend;
import org.bitwisemadness.dragonminezoverhaul.client.WaypointLedger.WaypointView;
import org.junit.jupiter.api.Test;

/**
 * Pins the waypoint ledger's bookkeeping (issue #33) against a fake map
 * backend: new sources add, unchanged sources stay quiet, moved sources
 * update in place, vanished sources are removed, and a clear removes
 * everything we ever pinned - no orphans left on the map. No Xaero and
 * no client anywhere in sight.
 */
class WaypointLedgerTest {

    /** A fake map surface recording every operation it is asked for. */
    private static final class FakeBackend implements Backend {

        private final List<String> ops = new ArrayList<>();
        private final Map<String, WaypointView> pinned = new HashMap<>();

        @Override
        public void add(String key, WaypointView view) {
            ops.add("add:" + key);
            pinned.put(key, view);
        }

        @Override
        public void update(String key, WaypointView view) {
            ops.add("update:" + key);
            pinned.put(key, view);
        }

        @Override
        public void remove(String key) {
            ops.add("remove:" + key);
            pinned.remove(key);
        }
    }

    private static WaypointView view(int x) {
        return new WaypointView(x, 64, 0, "Waypoint " + x, "Q", "gold");
    }

    @Test
    void aNewSourceAddsItsWaypoint() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100)), backend);
        assertEquals(List.of("add:marker"), backend.ops, "the source pins once");
        assertTrue(ledger.isPinned("marker", WaypointLedgerTest.view(100)),
                "the ledger remembers what it pinned");
    }

    @Test
    void anUnchangedSourceAddsNothingMore() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        Map<String, WaypointView> desired = Map.of("marker",
                WaypointLedgerTest.view(100));
        ledger.sync(desired, backend);
        ledger.sync(desired, backend);
        assertEquals(List.of("add:marker"), backend.ops,
                "the second sync finds nothing to do");
    }

    @Test
    void aMovedSourceUpdatesItsWaypointInPlace() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100)), backend);
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(140)), backend);
        assertEquals(List.of("add:marker", "update:marker"), backend.ops,
                "a changed view updates instead of removing and re-adding");
        assertTrue(ledger.isPinned("marker", WaypointLedgerTest.view(140)),
                "the ledger holds the new view");
    }

    @Test
    void aVanishedSourceRemovesItsWaypoint() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100)), backend);
        ledger.sync(Map.of(), backend);
        assertEquals(List.of("add:marker", "remove:marker"), backend.ops,
                "a source that is gone unpins exactly its waypoint");
        assertTrue(ledger.isEmpty(), "nothing is pinned after the source vanished");
    }

    @Test
    void everySourceIsTrackedSeparately() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100),
                "hop-1", WaypointLedgerTest.view(200)), backend);
        assertEquals(2, backend.ops.size(),
                "each source pins under its own key");
        assertTrue(backend.ops.contains("add:marker")
                && backend.ops.contains("add:hop-1"),
                "both sources pinned");

        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100)), backend);
        assertEquals(3, backend.ops.size(), "only one operation follows");
        assertEquals("remove:hop-1", backend.ops.get(2),
                "only the vanished hop is unpinned");
    }

    @Test
    void aClearRemovesEveryWaypointWithoutOrphans() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100),
                "hop-1", WaypointLedgerTest.view(200)), backend);
        assertTrue(!backend.pinned.isEmpty(), "the map holds waypoints before the clear");

        ledger.clear(backend);
        assertTrue(backend.pinned.isEmpty(),
                "the clear removed every waypoint from the map");
        assertTrue(ledger.isEmpty(), "the ledger forgot everything");
        assertTrue(ledger.isEmpty() && backend.pinned.isEmpty(),
                "no orphans survive the clear");
    }

    @Test
    void forgettingDropsTheLedgerWithoutTouchingTheMap() {
        WaypointLedger ledger = new WaypointLedger();
        FakeBackend backend = new FakeBackend();
        ledger.sync(Map.of("marker", WaypointLedgerTest.view(100)), backend);
        int opsAfterAdd = backend.ops.size();
        ledger.forgetAll();
        assertEquals(opsAfterAdd, backend.ops.size(),
                "a forget issues no backend calls - the old world is gone anyway");
        assertTrue(ledger.isEmpty(), "the ledger no longer claims the waypoint");
    }
}
//?}
