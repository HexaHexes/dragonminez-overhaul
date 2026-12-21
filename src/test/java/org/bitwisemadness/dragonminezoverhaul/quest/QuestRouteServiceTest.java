//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;
import org.junit.jupiter.api.Test;

/**
 * Pins the route service's sync discipline (issue #30): a disabled switch
 * reads nothing, a same-dimension marker never consults the route, a
 * chain is sent once and only re-sent when it changes, a vanished target
 * clears once, an unlock-state change or a teleport re-keys the cache,
 * the TTL forces a recompute, and a failed lookup keeps the last route.
 * Clock, unlock fingerprint and chain are injected, so no world and no
 * loader are anywhere in sight.
 */
class QuestRouteServiceTest {

    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft:overworld");
    private static final ResourceLocation NAMEK = new ResourceLocation("test:namek");
    private static final BlockPos ORIGIN = new BlockPos(0, 64, 0);
    private static final BlockPos JUMPED = new BlockPos(4000, 64, -4000);
    private static final MarkerTarget CROSS = new MarkerTarget(NAMEK,
            new BlockPos(1, 64, 2));
    private static final MarkerTarget HOME = new MarkerTarget(OVERWORLD, ORIGIN);

    private final List<RouteHopS2C> sent = new ArrayList<>();
    private final AtomicInteger stateReads = new AtomicInteger();
    private final AtomicInteger chainReads = new AtomicInteger();
    private String unlockState = "overworld|namek|";
    private List<RouteHopS2C.Hop> chain = List.of(
            new RouteHopS2C.Hop("test:namek", 1.0D, 64.0D, 2.0D, "Namek", false));
    private long clock;

    private QuestRouteService service(boolean enabled) {
        return new QuestRouteService(() -> enabled, () -> clock);
    }

    private void sync(QuestRouteService service, MarkerTarget target) {
        this.sync(service, target, ORIGIN);
    }

    private void sync(QuestRouteService service, MarkerTarget target,
            BlockPos position) {
        service.sync(PLAYER, OVERWORLD, position, target,
                () -> {
                    stateReads.incrementAndGet();
                    return unlockState;
                },
                () -> {
                    chainReads.incrementAndGet();
                    return chain;
                },
                sent::add);
    }

    private void advance(QuestRouteService service) {
        for (int tick = 0; tick <= OverhaulConfig.markersRefreshIntervalTicks();
                tick++) {
            service.onTick();
        }
    }

    @Test
    void aCrossDimensionTargetSendsTheChainOnceAndStaysQuiet() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, sent.size(), "the first refresh sends the chain");
        assertEquals("test:namek", sent.get(0).hops().get(0).dimension(),
                "the packet carries the hop");

        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, sent.size(), "the same tick sends nothing more");

        advance(service);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, sent.size(), "the same chain is never sent twice");
        assertEquals(1, chainReads.get(), "the cache answered the second refresh");
    }

    @Test
    void aSameDimensionMarkerNeverConsultsTheRoute() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.HOME);
        assertTrue(sent.isEmpty(), "no route is sent for a local marker");
        assertEquals(0, stateReads.get(), "the unlock fingerprint is not read");
        assertEquals(0, chainReads.get(), "the chain is not resolved");
    }

    @Test
    void aDisabledRouteGuideReadsNothingAndSendsNothing() {
        QuestRouteService service = service(false);
        sync(service, QuestRouteServiceTest.CROSS);
        advance(service);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(0, stateReads.get(), "a disabled switch reads no fingerprint");
        assertEquals(0, chainReads.get(), "a disabled switch resolves no chain");
        assertTrue(sent.isEmpty(), "a disabled switch sends no packet");
    }

    @Test
    void aVanishingTargetClearsTheRouteOnce() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, sent.size(), "the chain arrives first");

        advance(service);
        sync(service, null);
        assertEquals(2, sent.size(), "the vanished target sends a clear");
        assertTrue(sent.get(1).hops().isEmpty(), "the clear carries no hops");

        advance(service);
        sync(service, null);
        assertEquals(2, sent.size(), "an already clear route is not re-sent");
    }

    @Test
    void anUnlockStateChangeRecomputesAndResends() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, chainReads.get(), "the first refresh resolves the chain");

        unlockState = "overworld|namek|otherworld|";
        chain = List.of(new RouteHopS2C.Hop("test:otherworld", 3.0D, 4.0D, 5.0D,
                "Otherworld", false));
        advance(service);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(2, chainReads.get(), "the new fingerprint misses the cache");
        assertEquals(2, sent.size(), "the changed chain is sent");
    }

    @Test
    void theChainIsRecomputedAfterItsTtlLapses() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, chainReads.get(), "the first refresh resolves the chain");

        advance(service);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, chainReads.get(), "within the TTL the cache answers");

        clock += OverhaulConfig.routeGuideCacheTtlMs();
        advance(service);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(2, chainReads.get(), "past the TTL the chain resolves again");
        assertEquals(1, sent.size(), "the unchanged chain sends no second packet");
    }

    @Test
    void aTeleportDropsTheCachedChain() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, chainReads.get(), "the first refresh resolves the chain");

        sync(service, QuestRouteServiceTest.CROSS, QuestRouteServiceTest.JUMPED);
        advance(service);
        sync(service, QuestRouteServiceTest.CROSS, QuestRouteServiceTest.JUMPED);
        assertEquals(2, chainReads.get(), "a jump no walk could produce re-keys");
        assertEquals(1, sent.size(), "the unchanged chain sends no second packet");
    }

    @Test
    void aFailedLookupKeepsTheLastRoute() {
        QuestRouteService service = service(true);
        sync(service, QuestRouteServiceTest.CROSS);
        assertEquals(1, sent.size(), "the chain arrives first");

        clock += OverhaulConfig.routeGuideCacheTtlMs();
        advance(service);
        service.sync(PLAYER, OVERWORLD, ORIGIN, QuestRouteServiceTest.CROSS,
                () -> "overworld|namek|",
                () -> {
                    throw new IllegalStateException("registry unavailable");
                },
                sent::add);
        assertEquals(1, sent.size(),
                "a failed lookup neither clears nor re-sends the route");
    }
}
//?}
