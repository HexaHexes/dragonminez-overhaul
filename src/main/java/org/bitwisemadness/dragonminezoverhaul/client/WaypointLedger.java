//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

/**
 * The transient waypoint ledger (issue #33): it holds what we have pinned
 * on a map backend and diffs it against what the sources currently want,
 * turning the difference into exactly the add, update and remove calls
 * that keep the backend in step. Nothing here knows Xaero - the backend
 * is an interface, so the suite can pin the lifecycle against a fake and
 * prove a clear leaves no orphans.
 */
public final class WaypointLedger {

    /**
     * One waypoint we want pinned.
     *
     * @param x the waypoint's block x
     * @param y the waypoint's block y
     * @param z the waypoint's block z
     * @param name the waypoint's display name
     * @param symbol the waypoint's one-letter map symbol
     * @param color the waypoint's color name, as the map backend names it
     */
    public record WaypointView(int x, int y, int z, String name, String symbol,
                               String color) {
    }

    /**
     * The map surface the ledger keeps in step.
     */
    public interface Backend {

        /**
         * Pins a new waypoint under the key.
         *
         * @param key the source's key
         * @param view the waypoint to pin
         */
        void add(String key, WaypointView view);

        /**
         * Re-pins a waypoint whose view changed.
         *
         * @param key the source's key
         * @param view the waypoint to re-pin
         */
        void update(String key, WaypointView view);

        /**
         * Drops the waypoint for a source that is gone.
         *
         * @param key the source's key
         */
        void remove(String key);
    }

    private final Map<String, WaypointView> live = new HashMap<>();

    /**
     * Brings the backend in step with the sources.
     *
     * @param desired what the sources currently want pinned
     * @param backend the map surface
     */
    public void sync(Map<String, WaypointView> desired, Backend backend) {
        Iterator<Map.Entry<String, WaypointView>> liveEntries =
                live.entrySet().iterator();
        while (liveEntries.hasNext()) {
            Map.Entry<String, WaypointView> entry = liveEntries.next();
            if (!desired.containsKey(entry.getKey())) {
                backend.remove(entry.getKey());
                liveEntries.remove();
            }
        }
        for (Map.Entry<String, WaypointView> entry : desired.entrySet()) {
            WaypointView existing = live.get(entry.getKey());
            if (existing == null) {
                backend.add(entry.getKey(), entry.getValue());
                live.put(entry.getKey(), entry.getValue());
            } else if (!existing.equals(entry.getValue())) {
                backend.update(entry.getKey(), entry.getValue());
                live.put(entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * Drops every waypoint we ever pinned, so a clear leaves no orphans.
     *
     * @param backend the map surface
     */
    public void clear(Backend backend) {
        for (String key : live.keySet()) {
            backend.remove(key);
        }
        live.clear();
    }

    /**
     * Drops the ledger without touching the backend - for a surface whose
     * old waypoints died with the world they lived in.
     */
    public void forgetAll() {
        live.clear();
    }

    /** @return whether nothing is pinned */
    public boolean isEmpty() {
        return live.isEmpty();
    }

    /** @return whether the exact key and view are pinned */
    public boolean isPinned(String key, WaypointView view) {
        return Objects.equals(live.get(key), view);
    }
}
//?}
