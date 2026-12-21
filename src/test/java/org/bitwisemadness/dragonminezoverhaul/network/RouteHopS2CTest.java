//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/**
 * Pins the route packet's wire format (issue #30): a chain round-trips
 * with every hop's dimension, landing position and display name intact,
 * and an empty chain round-trips as the explicit clear the client
 * consumes in the HUD step (issue #32).
 */
class RouteHopS2CTest {

    private static RouteHopS2C roundTrip(RouteHopS2C packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RouteHopS2C.encode(packet, buffer);
            return RouteHopS2C.decode(buffer);
        } finally {
            buffer.release();
        }
    }

    @Test
    void aChainRoundTripsWithEveryHopIntact() {
        RouteHopS2C packet = new RouteHopS2C(List.of(
                new RouteHopS2C.Hop("test:chamber", 0.5D, 130.0D, 0.5D,
                        "gui.dragonminez.spacepod.time_chamber", true),
                new RouteHopS2C.Hop("test:otherworld", 54.0D, 210.0D, 1082.0D,
                        "gui.dragonminez.spacepod.otherworld", true)));
        assertEquals(packet, RouteHopS2CTest.roundTrip(packet),
                "both hops survive the wire in travel order");
    }

    @Test
    void anEmptyChainRoundTripsAsTheClear() {
        RouteHopS2C clear = new RouteHopS2C(List.of());
        assertEquals(clear, RouteHopS2CTest.roundTrip(clear),
                "an empty chain encodes and decodes back to empty");
    }
}
//?}
