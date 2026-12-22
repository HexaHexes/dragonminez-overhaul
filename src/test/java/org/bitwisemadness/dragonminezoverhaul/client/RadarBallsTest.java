//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dragonminez.common.dragonball.DragonRadarDefinition;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.client.RadarBalls.Kind;
import org.bitwisemadness.dragonminezoverhaul.client.WaypointLedger.WaypointView;
import org.junit.jupiter.api.Test;

/**
 * Pins the radar ball planner (issue #34): the held radar's kind picks
 * the config gate (fused told apart by its own definition id, the others
 * by their ball set), the tracked balls come out keyed by their position
 * with the generic label - no invented numbering - a disabled bridge
 * reads nothing at all, and a radar-less player reads no state. The
 * radar definitions and the state are synthetic; DragonMine Z's registry
 * is not involved.
 */
class RadarBallsTest {

    private static DragonRadarDefinition radar(String id, String ballSet) {
        return new DragonRadarDefinition(id, "test:" + id,
                java.util.Set.<ResourceLocation>of(), ballSet, "tooltip", new int[] {64});
    }

    private static Map<String, List<BlockPos>> state() {
        Map<String, List<BlockPos>> state = new HashMap<>();
        state.put("earth", List.of(new BlockPos(10, 64, 10),
                new BlockPos(-20, 70, 30)));
        state.put("namek", List.of(new BlockPos(5, 64, 5)));
        return state;
    }

    private static Supplier<Optional<DragonRadarDefinition>> holding(
            DragonRadarDefinition definition) {
        return () -> Optional.ofNullable(definition);
    }

    @Test
    void theHeldRadarKindFollowsDmzsOwnDefinitions() {
        assertEquals(Kind.EARTH,
                RadarBalls.kindOf(RadarBallsTest.radar("dball_radar", "earth")),
                "the Earth radar is the earth ball set");
        assertEquals(Kind.NAMEK,
                RadarBalls.kindOf(RadarBallsTest.radar("namek_radar", "namek")),
                "the Namek radar is the namek ball set");
        assertEquals(Kind.FUSED,
                RadarBalls.kindOf(RadarBallsTest.radar("fused_radar", "earth")),
                "the fused radar is told apart by its definition id");
    }

    @Test
    void theEarthRadarPinsTheTrackedBalls() {
        AtomicInteger reads = new AtomicInteger();
        Map<String, WaypointView> desired = RadarBalls.plan(true,
                holding(RadarBallsTest.radar("dball_radar", "earth")),
                () -> {
                    reads.incrementAndGet();
                    return RadarBallsTest.state();
                },
                true, true, true, "gold");
        assertEquals(3, desired.size(), "one waypoint per tracked ball");
        assertTrue(desired.containsKey("ball-10:64:10"),
                "a ball is keyed by its position - the only identity DMZ gives");
        WaypointView ball = desired.get("ball-10:64:10");
        assertEquals("Dragon Ball", ball.name(), "the label stays generic");
        assertEquals("B", ball.symbol(), "balls carry the ball symbol");
        assertEquals("gold", ball.color(), "the color knob travels");
        assertEquals(1, reads.get(), "the state is read once per plan");
    }

    @Test
    void theFusedRadarPinsEverySetDmzTracked() {
        Map<String, WaypointView> desired = RadarBalls.plan(true,
                holding(RadarBallsTest.radar("fused_radar", "earth")),
                () -> RadarBallsTest.state(), true, true, true, "gold");
        assertEquals(3, desired.size(),
                "the state already carries what the fused radar tracked");
    }

    @Test
    void theRadarKindGatesThePlan() {
        Map<String, List<BlockPos>> state = RadarBallsTest.state();
        assertTrue(RadarBalls.plan(true,
                holding(RadarBallsTest.radar("dball_radar", "earth")),
                () -> state, false, true, true, "gold").isEmpty(),
                "the Earth gate off hides the Earth radar's balls");
        assertTrue(RadarBalls.plan(true,
                holding(RadarBallsTest.radar("namek_radar", "namek")),
                () -> state, true, false, true, "gold").isEmpty(),
                "the Namek gate off hides the Namek radar's balls");
        assertTrue(RadarBalls.plan(true,
                holding(RadarBallsTest.radar("fused_radar", "earth")),
                () -> state, true, true, false, "gold").isEmpty(),
                "the fused gate off hides the fused radar's balls");
    }

    @Test
    void aDisabledBridgeReadsNothingAtAll() {
        AtomicInteger radarReads = new AtomicInteger();
        AtomicInteger stateReads = new AtomicInteger();
        Map<String, WaypointView> desired = RadarBalls.plan(false,
                () -> {
                    radarReads.incrementAndGet();
                    return Optional.of(RadarBallsTest.radar("dball_radar", "earth"));
                },
                () -> {
                    stateReads.incrementAndGet();
                    return RadarBallsTest.state();
                },
                true, true, true, "gold");
        assertTrue(desired.isEmpty(), "a disabled bridge plans no waypoints");
        assertEquals(0, radarReads.get(), "a disabled bridge never looks for a radar");
        assertEquals(0, stateReads.get(), "a disabled bridge never reads the state");
    }

    @Test
    void aPlayerWithoutARadarNeverReadsTheState() {
        AtomicInteger stateReads = new AtomicInteger();
        Map<String, WaypointView> desired = RadarBalls.plan(true,
                Optional::empty, () -> {
                    stateReads.incrementAndGet();
                    return RadarBallsTest.state();
                },
                true, true, true, "gold");
        assertTrue(desired.isEmpty(), "no radar means no ball waypoints");
        assertEquals(0, stateReads.get(), "the state is not read without a radar");
    }
}
//?}
