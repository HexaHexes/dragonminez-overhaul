//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.slf4j.Logger;

/**
 * The server half of the quest marker sync (issue #29): once per refresh
 * interval per player it reads the tracked quest's current objective,
 * resolves its anchor through the cache and sends one
 * {@link MarkerPacketS2C} - only when the answer changed.
 *
 * <p>The discipline the issue asks for lives here: a disabled switch
 * answers before anything is read (no searches, no packets); an answer is
 * cached per (player, quest, objective) for the cache TTL and re-searched
 * only when that lapses; a search that spent its {@link SearchBudget} is
 * retried on the next refresh instead of waiting the TTL out; and a quest,
 * objective, dimension change or a jump no walk could produce (Forge 1.20.1
 * publishes no generic teleport event, so the service reads one itself)
 * drops the cached answer so the next refresh resolves it again. Nothing
 * scans the world every tick.</p>
 *
 * <p>The player, the quest state and the network are all injected - the
 * plan supplier and the sink - so the suite drives this class against
 * synthetic quest data.</p>
 */
public final class QuestMarkerService {

    /** Where a synced marker leaves the service (the network in production). */
    @FunctionalInterface
    public interface Sink {

        /**
         * @param packet the marker to hand to the client, never null
         */
        void send(MarkerPacketS2C packet);
    }

    private static final Logger LOG = LogUtils.getLogger();

    /** Answers kept before the cache is swept as a hard stop. */
    private static final int CACHE_LIMIT = 512;

    /**
     * Blocks a player must cross within one tick to read as a teleport
     * (our own bound, not the absorbed mod's): no walk, sprint or flight
     * covers it, while every /tp, portal and mod teleport does. A false
     * positive costs one budget-bounded re-search and no packet.
     */
    private static final double TELEPORT_DISPLACEMENT_BLOCKS = 16.0D;

    /** One cached answer: the target and when it may be asked again. */
    private static final class CacheEntry {

        private final Optional<MarkerTarget> target;
        private final long retryAtMs;

        private CacheEntry(Optional<MarkerTarget> target, long retryAtMs) {
            this.target = target;
            this.retryAtMs = retryAtMs;
        }
    }

    /** One player's sync bookkeeping: what was sent and when to refresh. */
    private static final class PlayerState {

        private MarkerPacketS2C sent;
        private MarkerTarget lastTarget;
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
    public QuestMarkerService(BooleanSupplier enabled, LongSupplier nowMs) {
        this.enabled = enabled;
        this.nowMs = nowMs;
    }

    /** Advances the refresh clock; call once per server tick. */
    public void onTick() {
        tick++;
    }

    /**
     * One player's refresh. The plan supplier is only consulted when a
     * refresh is actually due, so a disabled switch or a quiet interval
     * reads nothing at all. The position is compared with the last one to
     * catch teleports without a loader event.
     *
     * @param playerId the tracked player's id
     * @param dimension the dimension the player is in, for a clear packet
     * @param position the player's current block position
     * @param plan supplies the current objective's plan when due
     * @param sink where the packet goes for this player
     * @return the anchor the marker points at, or empty when none shows;
     *     answered from the last refresh between refreshes, so the route
     *     guide sees a stable target
     */
    public Optional<MarkerTarget> sync(UUID playerId, ResourceLocation dimension,
            BlockPos position, Supplier<Optional<ObjectivePlan>> plan, Sink sink) {
        if (playerId == null || !enabled.getAsBoolean()) {
            return Optional.empty();
        }
        PlayerState state = players.computeIfAbsent(playerId, id -> new PlayerState());
        trackPosition(playerId, state, position);
        if (tick < state.nextRefreshTick) {
            return Optional.ofNullable(state.lastTarget);
        }
        state.nextRefreshTick = tick + refreshTicks();
        ObjectivePlan current;
        try {
            Optional<ObjectivePlan> resolved = plan.get();
            current = resolved == null ? null : resolved.orElse(null);
        } catch (RuntimeException | LinkageError broken) {
            LOG.debug("quest marker plan failed for {}", playerId, broken);
            current = null;
        }
        if (current == null) {
            state.lastTarget = null;
            publish(state, dimension, null, sink);
            return Optional.empty();
        }
        MarkerTarget target = targetFor(playerId, current);
        MarkerPacketS2C packet = null;
        if (target != null && !reached(current, target)) {
            packet = new MarkerPacketS2C(current.label(), target.dimension(),
                    target.pos().getX(), target.pos().getY(), target.pos().getZ(),
                    current.kind());
        }
        state.lastTarget = packet == null ? null : target;
        publish(state, dimension, packet, sink);
        return Optional.ofNullable(state.lastTarget);
    }

    /**
     * Drops a player's cached answers - a teleport or a dimension change
     * can move every anchor - so the next refresh resolves them again. The
     * refresh interval still gates when that happens, which keeps a teleport
     * storm from turning into a search storm.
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
     * Forgets a player entirely: their last marker stops being tracked, so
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

    /** Drops every tracked player and cached answer (server stopping). */
    public void clear() {
        players.clear();
        cache.clear();
    }

    /**
     * Reads the player's new position: a jump no walk could produce is a
     * teleport, and every cached answer for that player drops so the next
     * refresh resolves them from where they now stand.
     *
     * @param playerId the tracked player's id
     * @param state the player's sync bookkeeping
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

    /** The cached answer, or a fresh search when the cache has lapsed. */
    private MarkerTarget targetFor(UUID playerId, ObjectivePlan plan) {
        String key = playerId + "|" + plan.questId() + "|" + plan.objectiveIndex();
        long now = nowMs.getAsLong();
        CacheEntry entry = cache.get(key);
        if (entry != null && now < entry.retryAtMs) {
            return entry.target.orElse(null);
        }
        SearchBudget budget = SearchBudget.ticks(OverhaulConfig.markersSearchBudgetTicks());
        Optional<MarkerTarget> target;
        try {
            target = plan.search().find(budget);
        } catch (RuntimeException | LinkageError broken) {
            LOG.debug("quest marker search failed for {}", plan.questId(), broken);
            target = Optional.empty();
        }
        if (target.isEmpty() && entry != null && entry.target.isPresent()) {
            target = entry.target;
        }
        long ttl = Math.max(1L, OverhaulConfig.markersCacheTtlMs());
        boolean deferred = target.isEmpty() && budget.deferred();
        long retryAt = now + (deferred ? refreshMillis() : ttl);
        cache.put(key, new CacheEntry(target, retryAt));
        sweep(key, now);
        return target.orElse(null);
    }

    /**
     * Keeps the cache honest: another answer for this player belongs to a
     * quest or objective they no longer track, and an answer past its retry
     * time is only taking up space.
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

    private void dropPlayerAnswers(UUID playerId) {
        String prefix = playerId + "|";
        Iterator<String> keys = cache.keySet().iterator();
        while (keys.hasNext()) {
            if (keys.next().startsWith(prefix)) {
                keys.remove();
            }
        }
    }

    /** Sends the packet only when the answer actually changed. */
    private static void publish(PlayerState state, ResourceLocation dimension,
            MarkerPacketS2C packet, Sink sink) {
        if (Objects.equals(state.sent, packet)) {
            return;
        }
        state.sent = packet;
        if (packet != null) {
            sink.send(packet);
            return;
        }
        sink.send(new MarkerPacketS2C("", dimension, 0.0D, 0.0D, 0.0D, ""));
    }

    private static boolean reached(ObjectivePlan plan, MarkerTarget target) {
        try {
            return plan.arrived().reached(target);
        } catch (RuntimeException | LinkageError broken) {
            LOG.debug("quest marker arrival check failed", broken);
            return false;
        }
    }

    private static int refreshTicks() {
        return Math.max(1, OverhaulConfig.markersRefreshIntervalTicks());
    }

    private static long refreshMillis() {
        return refreshTicks() * 50L;
    }
}
//?}
