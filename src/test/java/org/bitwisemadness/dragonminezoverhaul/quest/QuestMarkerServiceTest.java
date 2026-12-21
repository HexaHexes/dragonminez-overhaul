//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.junit.jupiter.api.Test;

/**
 * Pins the marker service's sync discipline (issue #29): a disabled switch
 * reads nothing and sends nothing, an answer is cached until its TTL, a
 * deferred search retries on the next refresh instead of waiting the TTL
 * out, only a changed answer is sent, arrival clears the marker, and an
 * objective change, a dimension change or a teleport drops the cache.
 * Clock, plan and sink are injected, so no world, no loader and no
 * network are anywhere in sight.
 */
class QuestMarkerServiceTest {

    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft:overworld");
    private static final BlockPos ORIGIN = new BlockPos(0, 64, 0);
    private static final BlockPos ANCHOR = new BlockPos(120, 70, -40);
    private static final BlockPos OTHER_ANCHOR = new BlockPos(-2000, 64, 3000);

    private final List<MarkerPacketS2C> sent = new ArrayList<>();
    private final AtomicInteger searches = new AtomicInteger();
    private long clock;

    private QuestMarkerService service(boolean enabled) {
        return new QuestMarkerService(() -> enabled, () -> clock);
    }

    /** A plan whose search counts itself and whose answer never moves. */
    private ObjectivePlan anchored(String questId, int index) {
        return new ObjectivePlan(questId, index, "COORDS", "Reach the spot",
                budget -> {
                    searches.incrementAndGet();
                    return Optional.of(new MarkerTarget(OVERWORLD, ANCHOR));
                },
                target -> false);
    }

    private void sync(QuestMarkerService service, BlockPos position,
            Supplier<Optional<ObjectivePlan>> plan) {
        service.sync(PLAYER, OVERWORLD, position, plan, sent::add);
    }

    private void advance(QuestMarkerService service, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            service.onTick();
        }
    }

    /** Advances the tick clock and the wall clock together, like a server. */
    private void advanceWithClock(QuestMarkerService service, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            service.onTick();
            clock += 50L;
        }
    }

    private static int refreshTicks() {
        return OverhaulConfig.markersRefreshIntervalTicks() + 1;
    }

    @Test
    void aDisabledMarkerSwitchNeverSearchesAndNeverSends() {
        QuestMarkerService service = service(false);
        sync(service, ORIGIN,
                () -> Optional.of(anchored("quest", 0)));
        advance(service, 100);
        sync(service, ORIGIN,
                () -> Optional.of(anchored("quest", 0)));
        assertEquals(0, searches.get(), "a disabled switch runs no search");
        assertTrue(sent.isEmpty(), "a disabled switch sends no packet");
    }

    @Test
    void theFirstDueRefreshSendsTheAnchorOnceAndStaysQuiet() {
        QuestMarkerService service = service(true);
        Supplier<Optional<ObjectivePlan>> plan =
                () -> Optional.of(anchored("quest", 0));
        sync(service, ORIGIN, plan);
        assertEquals(1, sent.size(), "the first refresh sends the anchor");
        assertEquals(120.0D, sent.get(0).x(), "the packet carries the anchor x");
        assertEquals(70.0D, sent.get(0).y(), "the packet carries the anchor y");
        assertEquals(-40.0D, sent.get(0).z(), "the packet carries the anchor z");
        assertEquals("COORDS", sent.get(0).hint(), "the hint names the objective kind");
        assertEquals("Reach the spot", sent.get(0).label(), "the label comes from the plan");

        sync(service, ORIGIN, plan);
        assertEquals(1, sent.size(), "the same tick sends nothing more");

        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(1, sent.size(), "the same answer is never sent twice");
        assertEquals(1, searches.get(), "the cache answered the second refresh");
    }

    @Test
    void anArrivedMarkerIsClearedAndComesBackWhenThePlayerLeaves() {
        QuestMarkerService service = service(true);
        boolean[] arrived = {false};
        Supplier<Optional<ObjectivePlan>> plan = () -> Optional.of(
                new ObjectivePlan("quest", 0, "COORDS", "Reach the spot",
                        budget -> {
                            searches.incrementAndGet();
                            return Optional.of(new MarkerTarget(OVERWORLD, ANCHOR));
                        },
                        target -> arrived[0]));
        sync(service, ORIGIN, plan);
        assertEquals(1, sent.size(), "the marker arrives first");

        arrived[0] = true;
        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(2, sent.size(), "arrival sends a clear");
        assertEquals("", sent.get(1).label(), "the clear carries no label");
        assertEquals(0.0D, sent.get(1).x(), "the clear carries no position");
        assertEquals("", sent.get(1).hint(), "the clear carries no kind");

        arrived[0] = false;
        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(3, sent.size(), "leaving the spot sends the marker again");
        assertEquals(120.0D, sent.get(2).x(), "the returning marker points at the anchor");
    }

    @Test
    void anObjectiveChangeDropsTheCacheAndSearchesAgain() {
        QuestMarkerService service = service(true);
        int[] index = {0};
        Supplier<Optional<ObjectivePlan>> plan = () -> Optional.of(
                new ObjectivePlan("quest", index[0], "COORDS", "Objective " + index[0],
                        budget -> {
                            searches.incrementAndGet();
                            BlockPos anchor = index[0] == 0 ? ANCHOR : OTHER_ANCHOR;
                            return Optional.of(new MarkerTarget(OVERWORLD, anchor));
                        },
                        target -> false));
        sync(service, ORIGIN, plan);
        assertEquals(1, sent.size(), "the first objective's marker is sent");

        index[0] = 1;
        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(2, searches.get(), "the new objective searches instead of reading the cache");
        assertEquals(2, sent.size(), "the new objective's marker is sent");
        assertEquals(-2000.0D, sent.get(1).x(), "the packet carries the new anchor");
        assertEquals(3000.0D, sent.get(1).z(), "the packet carries the new anchor z");
    }

    @Test
    void theCacheAnswersUntilItsTtlLapsesAndThenSearchesAgain() {
        QuestMarkerService service = service(true);
        Supplier<Optional<ObjectivePlan>> plan =
                () -> Optional.of(anchored("quest", 0));
        sync(service, ORIGIN, plan);
        assertEquals(1, searches.get(), "the first refresh searches");

        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(1, searches.get(), "within the TTL the cache answers");

        clock += OverhaulConfig.markersCacheTtlMs();
        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(2, searches.get(), "past the TTL the target is searched again");
        assertEquals(1, sent.size(), "the same answer sends no second packet");
    }

    @Test
    void aDeferredSearchRetriesOnTheNextRefreshInsteadOfWaitingOutTheTtl() {
        QuestMarkerService service = service(true);
        Supplier<Optional<ObjectivePlan>> plan = () -> Optional.of(
                new ObjectivePlan("quest", 0, "COORDS", "Reach the spot",
                        budget -> {
                            if (searches.incrementAndGet() == 1) {
                                budget.defer();
                                return Optional.empty();
                            }
                            return Optional.of(new MarkerTarget(OVERWORLD, ANCHOR));
                        },
                        target -> false));
        sync(service, ORIGIN, plan);
        assertEquals(1, searches.get(), "the first refresh searches");
        assertTrue(sent.isEmpty(), "an unanswered search sends nothing");

        advanceWithClock(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(2, searches.get(), "a deferred search retries on the next refresh");
        assertEquals(1, sent.size(), "the retried answer is sent once");
    }

    @Test
    void aWalkKeepsTheCacheButAJumpNoWalkCouldProduceDropsIt() {
        QuestMarkerService service = service(true);
        Supplier<Optional<ObjectivePlan>> plan =
                () -> Optional.of(anchored("quest", 0));
        sync(service, ORIGIN, plan);
        assertEquals(1, searches.get(), "the first refresh searches");

        BlockPos stepped = ORIGIN.offset(2, 0, 0);
        sync(service, stepped, plan);
        advance(service, refreshTicks());
        sync(service, stepped, plan);
        assertEquals(1, searches.get(), "walking keeps the cache");

        BlockPos jumped = new BlockPos(4000, 64, -4000);
        sync(service, jumped, plan);
        advance(service, refreshTicks());
        sync(service, jumped, plan);
        assertEquals(2, searches.get(), "a teleport drops the cache for a fresh search");
        assertEquals(1, sent.size(), "the unchanged answer is never re-sent");
    }

    @Test
    void aDimensionChangeDropsTheCacheForTheNextRefresh() {
        QuestMarkerService service = service(true);
        Supplier<Optional<ObjectivePlan>> plan =
                () -> Optional.of(anchored("quest", 0));
        sync(service, ORIGIN, plan);
        assertEquals(1, searches.get(), "the first refresh searches");

        service.invalidate(PLAYER);
        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(2, searches.get(), "the invalidation dropped the cached answer");
        assertEquals(1, sent.size(), "the unchanged answer is never re-sent");
    }

    @Test
    void aForgottenPlayerStartsFromACleanSlateOnTheNextSync() {
        QuestMarkerService service = service(true);
        Supplier<Optional<ObjectivePlan>> plan =
                () -> Optional.of(anchored("quest", 0));
        sync(service, ORIGIN, plan);
        assertEquals(1, sent.size(), "the tracked player gets the marker");

        service.forget(PLAYER);
        advance(service, refreshTicks());
        sync(service, ORIGIN, plan);
        assertEquals(2, searches.get(), "forgetting drops the cached answers");
        assertEquals(2, sent.size(), "a returning player is re-synced from scratch");
    }

    @Test
    void aFailingPlanSupplierDegradesToNoMarker() {
        QuestMarkerService service = service(true);
        sync(service, ORIGIN, () -> {
            throw new IllegalStateException("quest data unavailable");
        });
        assertTrue(sent.isEmpty(), "a failing plan sends nothing and does not throw");
    }
}
//?}
