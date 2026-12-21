//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;
import org.junit.jupiter.api.Test;

/**
 * Pins the marker HUD's pure half (issue #32): the world-to-screen
 * projection (a target to the east reads left when facing south, above
 * reads up and flags off screen, behind falls back to the turn-around
 * indicator), the distance formatting in both units, the arrival state
 * only inside the radius in the target's own dimension, the hop pointer
 * advancing and skipping, and the disabled switch never reaching the
 * renderer. No window, no loader, no client anywhere.
 */
class MarkerHudModelTest {

    private static final ResourceLocation OVERWORLD =
            new ResourceLocation("minecraft:overworld");
    private static final ResourceLocation OTHER =
            new ResourceLocation("test:other");

    private static RouteHopS2C.Hop hop(String dimension, double x, double z) {
        return new RouteHopS2C.Hop(dimension, x, 64.0D, z, "hop-" + dimension,
                false);
    }

    private static MarkerPacketS2C marker(String dimension, double x, double z) {
        return new MarkerPacketS2C("Quest step",
                new ResourceLocation(dimension), x, 64.0D, z, "STRUCTURE");
    }

    /** Angles that differ by a full turn point the same way. */
    private static void assertAngle(String message, double expected, double actual) {
        double difference = Math.atan2(Math.sin(actual - expected),
                Math.cos(actual - expected));
        org.junit.jupiter.api.Assertions.assertEquals(0.0D, difference, 1.0E-9D,
                message);
    }

    @Test
    void aTargetAheadOfTheCameraPointsStraightAtTheAnchor() {
        MarkerHudModel.Sight sight = MarkerHudModel.sight(0.0D, 0.0D, 0.0D, 0.0D, 1.0D);
        assertEquals(0.0D, sight.angle(), 1.0E-9D, "dead ahead needs no turn");
        assertTrue(!sight.offScreen(), "dead ahead is on screen");
    }

    @Test
    void aTargetToTheEastReadsLeftWhenFacingSouth() {
        MarkerHudModel.Sight sight = MarkerHudModel.sight(0.0D, 0.0D, 1.0D, 0.0D, 0.0D);
        MarkerHudModelTest.assertAngle("facing south, east sits on the left of the screen",
                Math.PI, sight.angle());
        assertTrue(sight.offScreen(), "a target at the side of the view is off screen");
    }

    @Test
    void aTargetToTheWestReadsRightWhenFacingSouth() {
        MarkerHudModel.Sight sight = MarkerHudModel.sight(0.0D, 0.0D, -1.0D, 0.0D, 0.0D);
        assertEquals(0.0D, sight.angle(), 1.0E-9D,
                "facing south, west sits on the right of the screen");
    }

    @Test
    void aTargetAboveTheViewPointsUpAndFlagsOffScreen() {
        MarkerHudModel.Sight sight = MarkerHudModel.sight(0.0D, 0.0D, 0.0D, 1.0D, 0.0D);
        assertEquals(-Math.PI / 2.0D, sight.angle(), 1.0E-9D,
                "a target overhead points the arrow up");
        assertTrue(sight.offScreen(), "a target above the view is off screen");
    }

    @Test
    void aTargetBehindTheCameraFallsBackToTheTurnAroundIndicator() {
        MarkerHudModel.Sight sight = MarkerHudModel.sight(Math.PI, 0.0D, 0.0D, 0.0D, 1.0D);
        assertEquals(Math.PI / 2.0D, sight.angle(), 1.0E-9D,
                "a target dead behind points the arrow down");
        assertTrue(sight.offScreen(), "a target behind the view is off screen");
    }

    @Test
    void aPitchedCameraKeepsTheSideQuadrants() {
        MarkerHudModel.Sight sight = MarkerHudModel.sight(0.0D, Math.PI / 4.0D,
                1.0D, 0.0D, 0.0D);
        MarkerHudModelTest.assertAngle("pitch does not move a side target off the left",
                Math.PI, sight.angle());
    }

    @Test
    void aDistanceFormatsInTheConfiguredUnit() {
        assertEquals("1234 blocks", MarkerHudModel.distanceText(1234.0D, "blocks"),
                "blocks read with their name");
        assertEquals("1234 m", MarkerHudModel.distanceText(1234.0D, "meters"),
                "meters read short");
        assertEquals("3 m", MarkerHudModel.distanceText(2.6D, "meters"),
                "fractions round to whole meters");
        assertEquals("0 blocks", MarkerHudModel.distanceText(-4.0D, "blocks"),
                "distances never read negative");
        assertEquals("7 blocks", MarkerHudModel.distanceText(7.0D, "parsec"),
                "an unknown unit falls back to blocks");
    }

    @Test
    void anArrivedMarkerReadsHereOnlyInsideTheRadiusInItsOwnDimension() {
        MarkerPacketS2C marker = MarkerHudModelTest.marker("test:other", 100.0D, 100.0D);
        MarkerHudModel.Focus far = MarkerHudModel.focus(marker, List.of(), 0,
                OTHER, 100.0D, 64.0D, 90.0D, 8.0D);
        assertTrue(!far.target().orElseThrow().here(),
                "twelve blocks out is not here yet");
        assertEquals("Quest step", far.target().orElseThrow().label(),
                "the marker's label travels with it");

        MarkerHudModel.Focus near = MarkerHudModel.focus(marker, List.of(), 0,
                OTHER, 100.0D, 64.0D, 96.0D, 8.0D);
        assertTrue(near.target().orElseThrow().here(),
                "four blocks out reads as here");

        MarkerHudModel.Focus elsewhere = MarkerHudModel.focus(marker, List.of(), 0,
                OVERWORLD, 100.0D, 64.0D, 96.0D, 8.0D);
        assertTrue(!elsewhere.target().orElseThrow().here(),
                "standing at the coordinates in the wrong dimension is not here");
    }

    @Test
    void theRouteAdvancesToTheNextUnreachedHop() {
        List<RouteHopS2C.Hop> hops = List.of(
                MarkerHudModelTest.hop("test:one", 0.0D, 0.0D),
                MarkerHudModelTest.hop("test:two", 10.0D, 0.0D));
        MarkerHudModel.Focus start = MarkerHudModel.focus(null, hops, 0,
                new ResourceLocation("test:start"), 0.0D, 64.0D, 0.0D, 8.0D);
        assertEquals(1, start.target().orElseThrow().hopNumber(),
                "the first hop leads while the player is elsewhere");
        assertEquals(0, start.hopPointer(), "nothing was reached yet");

        MarkerHudModel.Focus atFirst = MarkerHudModel.focus(null, hops, 0,
                new ResourceLocation("test:one"), 1.0D, 64.0D, 0.0D, 8.0D);
        assertEquals(2, atFirst.target().orElseThrow().hopNumber(),
                "reaching the first hop shows the second");
        assertEquals(1, atFirst.hopPointer(), "the pointer carried forward");

        MarkerHudModel.Focus atLast = MarkerHudModel.focus(
                MarkerHudModelTest.marker("test:two", 10.0D, 0.0D), hops, 1,
                new ResourceLocation("test:two"), 10.0D, 64.0D, 0.0D, 8.0D);
        assertEquals(0, atLast.target().orElseThrow().hopNumber(),
                "past the last hop the marker itself leads");
        assertTrue(atLast.target().orElseThrow().here(),
                "standing at the marker reads here");
        assertEquals(2, atLast.hopPointer(), "the pointer walked off the route");
    }

    @Test
    void aTeleportPastAHopSkipsIt() {
        List<RouteHopS2C.Hop> hops = List.of(
                MarkerHudModelTest.hop("test:one", 0.0D, 0.0D),
                MarkerHudModelTest.hop("test:two", 10.0D, 0.0D));
        MarkerHudModel.Focus focus = MarkerHudModel.focus(null, hops, 0,
                new ResourceLocation("test:two"), 20.0D, 64.0D, 0.0D, 8.0D);
        assertEquals(1, focus.hopPointer(),
                "standing in the second hop's dimension skips the first");
        assertEquals(2, focus.target().orElseThrow().hopNumber(),
                "the second hop leads");
    }

    @Test
    void hopsSharingADimensionAreWalkedNotSkipped() {
        List<RouteHopS2C.Hop> hops = List.of(
                MarkerHudModelTest.hop("test:one", 0.0D, 0.0D),
                MarkerHudModelTest.hop("test:one", 40.0D, 0.0D));
        MarkerHudModel.Focus focus = MarkerHudModel.focus(null, hops, 0,
                new ResourceLocation("test:one"), 20.0D, 64.0D, 0.0D, 8.0D);
        assertEquals(0, focus.hopPointer(),
                "two stops in one dimension are walked in order");
    }

    @Test
    void noMarkerAndNoRouteMeansNothingToShow() {
        MarkerHudModel.Focus focus = MarkerHudModel.focus(null, List.of(), 0,
                OVERWORLD, 0.0D, 64.0D, 0.0D, 8.0D);
        assertTrue(focus.target().isEmpty(), "an empty store shows nothing");
    }

    @Test
    void aHopLabelFollowsItsTranslationFlag() {
        RouteHopS2C.Hop keyed = new RouteHopS2C.Hop("test:x", 0.0D, 0.0D, 0.0D,
                "gui.overhaul.hop", true);
        RouteHopS2C.Hop literal = new RouteHopS2C.Hop("test:x", 0.0D, 0.0D, 0.0D,
                "Golden Pod", false);
        MarkerHudModel.Focus keyedFocus = MarkerHudModel.focus(null, List.of(keyed),
                0, new ResourceLocation("test:start"), 0.0D, 64.0D, 0.0D, 8.0D);
        assertEquals("gui.overhaul.hop", keyedFocus.target().orElseThrow().label(),
                "a translation key travels as the client's translation of it");
        MarkerHudModel.Focus literalFocus = MarkerHudModel.focus(null,
                List.of(literal), 0, new ResourceLocation("test:start"),
                0.0D, 64.0D, 0.0D, 8.0D);
        assertEquals("Golden Pod", literalFocus.target().orElseThrow().label(),
                "a literal name shows as written");
    }

    @Test
    void aDisabledHudNeverCallsTheRenderer() {
        AtomicInteger draws = new AtomicInteger();
        MarkerHudModel.present(false, draws::incrementAndGet);
        assertEquals(0, draws.get(), "a disabled HUD never reaches the renderer");
        MarkerHudModel.present(true, draws::incrementAndGet);
        assertEquals(1, draws.get(), "an enabled HUD draws");
    }
}
//?}
