//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dragonminez.common.spacepod.SpacePodDestinationDefinition;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Pins the route graph (issue #30): destinations form a line ordered by
 * unlock progression, the route is the slice between two dimensions,
 * locked stops are skipped rather than chosen, a target the network does
 * not reach answers no route, and a chain longer than the hop limit is
 * refused instead of truncated. Synthetic destinations and an injected
 * rank keep the graph free of DragonMine Z's registry and of any
 * dimension table.
 */
class RouteGuideTest {

    private static SpacePodDestinationDefinition stop(String id, String dimension) {
        return SpacePodDestinationDefinition.fromJson((JsonObject) JsonParser.parseString(
                "{\"id\":\"" + id + "\",\"name\":\"" + id + "\","
                        + "\"translate\":false,\"dimension\":\"" + dimension + "\","
                        + "\"icon_index\":0,\"unlock_rules\":\"ALWAYS\"}"));
    }

    /** Ranks each stop by its place in the given order. */
    private static Function<SpacePodDestinationDefinition, Integer> rank(
            List<SpacePodDestinationDefinition> line) {
        return line::indexOf;
    }

    private static List<String> dimensions(
            List<SpacePodDestinationDefinition> hops) {
        return hops.stream().map(SpacePodDestinationDefinition::dimension).toList();
    }

    @Test
    void aRouteChainsThroughTheIntermediateStation() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("beta", "test:beta"),
                RouteGuideTest.stop("gamma", "test:gamma"));
        List<SpacePodDestinationDefinition> hops = RouteGuide.route(line,
                RouteGuideTest.rank(line), stop -> true,
                "test:alpha", "test:gamma", 4);
        assertEquals(List.of("test:beta", "test:gamma"),
                RouteGuideTest.dimensions(hops),
                "alpha reaches gamma through beta, ending at the target");
    }

    @Test
    void aLockedStationIsSkippedInsteadOfChosen() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("beta", "test:beta"),
                RouteGuideTest.stop("gamma", "test:gamma"));
        List<SpacePodDestinationDefinition> hops = RouteGuide.route(line,
                RouteGuideTest.rank(line),
                stop -> !stop.id().equals("beta"),
                "test:alpha", "test:gamma", 4);
        assertEquals(List.of("test:gamma"), RouteGuideTest.dimensions(hops),
                "the locked middle stop never appears; the route rides past it");
    }

    @Test
    void aLockedEndpointAnswersNoRoute() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("gamma", "test:gamma"));
        List<SpacePodDestinationDefinition> hops = RouteGuide.route(line,
                RouteGuideTest.rank(line),
                stop -> !stop.id().equals("gamma"),
                "test:alpha", "test:gamma", 4);
        assertTrue(hops.isEmpty(), "a locked target cannot be ridden to");
    }

    @Test
    void aTargetTheNetworkDoesNotReachAnswersNoRoute() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("beta", "test:beta"));
        assertTrue(RouteGuide.route(line, RouteGuideTest.rank(line), stop -> true,
                "test:alpha", "test:nowhere", 4).isEmpty(),
                "a dimension without a destination has no pod route");
    }

    @Test
    void aChainBeyondTheHopLimitIsRefused() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("beta", "test:beta"),
                RouteGuideTest.stop("gamma", "test:gamma"),
                RouteGuideTest.stop("delta", "test:delta"),
                RouteGuideTest.stop("epsilon", "test:epsilon"));
        assertTrue(RouteGuide.route(line, RouteGuideTest.rank(line), stop -> true,
                "test:alpha", "test:epsilon", 3).isEmpty(),
                "a four-ride chain exceeds a limit of three and is refused whole");
        assertEquals(4, RouteGuide.route(line, RouteGuideTest.rank(line),
                stop -> true, "test:alpha", "test:epsilon", 4).size(),
                "the same chain fits a limit of four");
    }

    @Test
    void returningAlongTheChainRidesItBackwards() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("beta", "test:beta"),
                RouteGuideTest.stop("gamma", "test:gamma"));
        List<SpacePodDestinationDefinition> hops = RouteGuide.route(line,
                RouteGuideTest.rank(line), stop -> true,
                "test:gamma", "test:alpha", 4);
        assertEquals(List.of("test:beta", "test:alpha"),
                RouteGuideTest.dimensions(hops),
                "the ride home lists the stops in travel order");
    }

    @Test
    void theSameDimensionNeedsNoRoute() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("alpha", "test:alpha"),
                RouteGuideTest.stop("beta", "test:beta"));
        assertTrue(RouteGuide.route(line, RouteGuideTest.rank(line), stop -> true,
                "test:alpha", "test:alpha", 4).isEmpty(),
                "standing in the target dimension needs no pod hops");
    }

    @Test
    void equalRanksKeepTheirLoadedOrder() {
        List<SpacePodDestinationDefinition> line = List.of(
                RouteGuideTest.stop("first", "test:first"),
                RouteGuideTest.stop("second", "test:second"),
                RouteGuideTest.stop("third", "test:third"));
        List<SpacePodDestinationDefinition> hops = RouteGuide.route(line,
                stop -> 0, stop -> true, "test:first", "test:third", 4);
        assertEquals(List.of("test:second", "test:third"),
                RouteGuideTest.dimensions(hops),
                "a tie falls back to the order the pack loaded them in");
    }

    @Test
    void missingInputsAnswerNoRoute() {
        assertTrue(RouteGuide.route(null, stop -> 0, stop -> true,
                "test:a", "test:b", 4).isEmpty(), "no destinations means no route");
        assertTrue(RouteGuide.route(List.of(), stop -> 0, stop -> true,
                null, "test:b", 4).isEmpty(), "no origin means no route");
        assertTrue(RouteGuide.route(List.of(), stop -> 0, stop -> true,
                "test:a", null, 4).isEmpty(), "no target means no route");
    }
}
//?}
