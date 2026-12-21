//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.spacepod.SpacePodDestinationDefinition;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The route graph (issue #30): destinations form a line ordered by their
 * unlock progression, and the route between two dimensions is the slice of
 * that line between them. The order comes from DragonMine Z's own data -
 * the destination list and its unlock quests - never from a dimension
 * table, so a datapack that reshapes the pod network reshapes the route.
 *
 * <p>Pure: the caller supplies the rank of each destination, which of them
 * are usable right now, and the hop limit, which keeps the whole graph
 * testable against synthetic destinations.</p>
 */
public final class RouteGuide {

    private RouteGuide() {
    }

    /**
     * The pod stops from one dimension to another, in travel order.
     *
     * @param destinations DragonMine Z's destination list, in load order
     * @param rank each destination's place in unlock progression (lower
     *     unlocks earlier); ties keep the loaded order
     * @param usable which destinations may appear in a route right now
     * @param from the dimension the player stands in
     * @param to the dimension the marker points at
     * @param maxHops the most pod rides the route may ask for
     * @return the stops to ride through, empty when no route exists
     */
    public static List<SpacePodDestinationDefinition> route(
            List<SpacePodDestinationDefinition> destinations,
            Function<SpacePodDestinationDefinition, Integer> rank,
            Predicate<SpacePodDestinationDefinition> usable,
            String from, String to, int maxHops) {
        if (destinations == null || from == null || to == null || from.equals(to)) {
            return List.of();
        }
        List<SpacePodDestinationDefinition> line = new ArrayList<>(destinations);
        line.sort(Comparator.comparingInt(rank::apply));
        List<SpacePodDestinationDefinition> stops = new ArrayList<>();
        for (SpacePodDestinationDefinition destination : line) {
            if (usable.test(destination)) {
                stops.add(destination);
            }
        }
        int fromIndex = indexOf(stops, from);
        int toIndex = indexOf(stops, to);
        if (fromIndex < 0 || toIndex < 0) {
            return List.of();
        }
        List<SpacePodDestinationDefinition> hops = new ArrayList<>();
        if (fromIndex < toIndex) {
            hops.addAll(stops.subList(fromIndex + 1, toIndex + 1));
        } else {
            for (int index = fromIndex - 1; index >= toIndex; index--) {
                hops.add(stops.get(index));
            }
        }
        return hops.size() > maxHops ? List.of() : hops;
    }

    /** The first stop landing in the dimension, or -1 when it has none. */
    private static int indexOf(List<SpacePodDestinationDefinition> stops,
            String dimension) {
        for (int index = 0; index < stops.size(); index++) {
            if (dimension.equals(stops.get(index).dimension())) {
                return index;
            }
        }
        return -1;
    }
}
//?}
