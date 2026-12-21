//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;
import org.slf4j.Logger;

/**
 * The server half of the cross-dimension route guide (issue #30): once
 * per refresh interval per player it fingerprints what the player may
 * pod to, resolves the hop chain for the marker's target dimension
 * through a cache keyed by (player, from, to, unlock state) and sends one
 * {@link RouteHopS2C} - only when the chain changed.
 *
 * <p>The discipline mirrors the marker service: a disabled switch answers
 * before anything is read; an unlock change re-keys the cache, so the
 * next refresh resolves the route again; a teleport or a dimension change
 * drops it; a failed lookup keeps the last route instead of flashing it
 * away. The marker's refresh interval paces the route as well, so the
 * two stay in step without a second cadence knob.</p>
 *
 * <p>Both lookups are injected, so the suite drives this class against
 * synthetic chains with no world and no loader in sight.</p>
 */
public final class QuestRouteService {

    /** Where a synced route leaves the service (the network in production). */
    @FunctionalInterface
    public interface Sink {

        /**
         * @param packet the route to hand to the client; an empty hop
         *     list clears the previous one
         */
        void send(RouteHopS2C packet);
    }

    private static final Logger LOG = LogUtils.getLogger();

    /** Chains kept before the cache is swept as a hard stop. */
    private static final int CACHE_LIMIT = 512;

    /**
     * Blocks a player must cross within one tick to read as a teleport,
     * matching the marker service's bound.
     */
    private static final double TELEPORT_DISPLACEMENT_BLOCKS = 16.0D;

    /** One cached chain: the hops and when they may be asked again. */
    private static final class CacheEntry {

        private final List<RouteHopS2C.Hop> hops;
        private final long retryAtMs;

        private CacheEntry(List<RouteHopS2C.Hop> hops, long retryAtMs) {
            this.hops = hops;
            this.retryAtMs = retryAtMs;
        }
    }

    /** One player's route bookkeeping: what was sent and when to refresh. */
    private static final class PlayerState {

        private RouteHopS2C sent;
        private long nextRefreshTick;
        private BlockPos lastPosition;
    }

    private final BooleanSupplier enabled;
    private final LongSupplier nowMs;
    private final Map<UUID, PlayerState> players = new HashMap<>();
    private final Map<String, CacheEntry> cache = new HashMap<>();
    private long tick;

    /**
     * @param enabled the master switch, consulted before any work
     * @param nowMs the clock, injected so the suite can age the cache
     */
    public QuestRouteService(BooleanSupplier enabled, LongSupplier nowMs) {
        this.enabled = enabled;
        this.nowMs = nowMs;
    }

    /** Advances the refresh clock; call once per server tick. */
    public void onTick() {
        tick++;
    }

    /**
     * One player's route refresh. Both suppliers are only consulted when
     * a refresh is actually due and the marker points elsewhere, so a
     * disabled switch, a quiet interval or a same-dimension marker reads
     * nothing at all.
     *
     * @param playerId the tracked player's id
     * @param dimension the dimension the player is in, for a clear packet
     * @param position the player's current block position
     * @param target the marker's anchor, or null when none is showing
     * @param unlockState fingerprints what this player may pod to
     * @param hops resolves the chain when the cache has no fresh answer
     * @param sink where the packet goes for this player
     */
    public void sync(UUID playerId, ResourceLocation dimension, BlockPos position,
            MarkerTarget target, Supplier<String> unlockState,
            Supplier<List<RouteHopS2C.Hop>> hops, Sink sink) {
        if (playerId == null || !enabled.getAsBoolean()) {
            return;
        }
        PlayerState state = players.computeIfAbsent(playerId, id -> new PlayerState());
        trackPosition(playerId, state, position);
        if (tick < state.nextRefreshTick) {
            return;
        }
        state.nextRefreshTick = tick + refreshTicks();
        if (target == null || dimension == null
                || target.dimension().equals(dimension)) {
            publish(state, null, sink);
            return;
        }
        List<RouteHopS2C.Hop> chain;
        try {
            chain = chainFor(playerId, dimension, target, unlockState, hops);
        } catch (RuntimeException | LinkageError broken) {
            LOG.debug("quest route failed for {}", playerId, broken);
            return;
        }
        publish(state, chain, sink);
    }

    /**
     * Drops a player's cached chains - a teleport or a dimension change
     * can reorder the line - so the next refresh resolves them again. The
     * refresh interval still gates when that happens.
     *
     * @param playerId the tracked player's id
     */
    public void invalidate(UUID playerId) {
        if (playerId == null) {
            return;
        }
        dropPlayerAnswers(playerId);
    }

    /**
     * Forgets a player entirely: their last route stops being tracked, so
     * the next session starts from a clean slate.
     *
     * @param playerId the tracked player's id
     */
    public void forget(UUID playerId) {
        if (playerId == null) {
            return;
        }
        players.remove(playerId);
        dropPlayerAnswers(playerId);
    }

    /** Drops every tracked player and cached chain (server stopping). */
    public void clear() {
        players.clear();
        cache.clear();
    }

    /** The cached chain, or a fresh resolve when the cache has lapsed. */
    private List<RouteHopS2C.Hop> chainFor(UUID playerId, ResourceLocation dimension,
            MarkerTarget target, Supplier<String> unlockState,
            Supplier<List<RouteHopS2C.Hop>> hops) {
        String key = playerId + "|" + dimension + "|" + target.dimension() + "|"
                + unlockState.get();
        long now = nowMs.getAsLong();
        CacheEntry entry = cache.get(key);
        if (entry != null && now < entry.retryAtMs) {
            return entry.hops;
        }
        List<RouteHopS2C.Hop> chain = hops.get();
        long ttl = Math.max(1L, OverhaulConfig.routeGuideCacheTtlMs());
        cache.put(key, new CacheEntry(chain, now + ttl));
        sweep(key, now);
        return chain;
    }

    /**
     * Keeps the cache honest: another chain for this player belongs to a
     * dimension pair or unlock state they no longer sit in, and a chain
     * past its retry time is only taking up space.
     *
     * @param current the key just written
     * @param now the clock
     */
    private void sweep(String current, long now) {
        String playerPrefix = current.substring(0, current.indexOf('|') + 1);
        Iterator<Map.Entry<String, CacheEntry>> entries = cache.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<String, CacheEntry> entry = entries.next();
            boolean samePlayerElsewhere = !entry.getKey().equals(current)
                    && entry.getKey().startsWith(playerPrefix);
            if (samePlayerElsewhere || entry.getValue().retryAtMs <= now) {
                entries.remove();
            }
        }
        if (cache.size() > CACHE_LIMIT) {
            cache.clear();
        }
    }

    /**
     * Reads the player's new position: a jump no walk could produce is a
     * teleport, and every cached chain for that player drops so the next
     * refresh resolves one from where they now stand.
     *
     * @param playerId the tracked player's id
     * @param state the player's route bookkeeping
     * @param position the player's current block position, may be null
     */
    private void trackPosition(UUID playerId, PlayerState state, BlockPos position) {
        if (position == null) {
            return;
        }
        BlockPos previous = state.lastPosition;
        state.lastPosition = position;
        if (previous != null
                && previous.distSqr(position) > TELEPORT_DISPLACEMENT_BLOCKS
                        * TELEPORT_DISPLACEMENT_BLOCKS) {
            dropPlayerAnswers(playerId);
        }
    }

    private void dropPlayerAnswers(UUID playerId) {
        String prefix = playerId + "|";
        Iterator<String> keys = cache.keySet().iterator();
        while (keys.hasNext()) {
            if (keys.next().startsWith(prefix)) {
                keys.remove();
            }
        }
    }

    /** Sends the packet only when the chain actually changed. */
    private static void publish(PlayerState state, List<RouteHopS2C.Hop> chain,
            Sink sink) {
        RouteHopS2C packet = chain == null || chain.isEmpty() ? null
                : new RouteHopS2C(chain);
        if (Objects.equals(state.sent, packet)) {
            return;
        }
        state.sent = packet;
        if (packet != null) {
            sink.send(packet);
            return;
        }
        sink.send(new RouteHopS2C(List.of()));
    }

    private static int refreshTicks() {
        return Math.max(1, OverhaulConfig.markersRefreshIntervalTicks());
    }
}
//?}
