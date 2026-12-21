//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Pins the marker packet's wire format (issue #29): a marker round-trips
 * with its label, dimension, position and kind hint intact, and a clear
 * marker round-trips without a hint, matching the empty-hint encoding the
 * client consumes in the HUD step (issue #32).
 */
class MarkerPacketS2CTest {

    private static MarkerPacketS2C roundTrip(MarkerPacketS2C packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MarkerPacketS2C.encode(packet, buffer);
            return MarkerPacketS2C.decode(buffer);
        } finally {
            buffer.release();
        }
    }

    @Test
    void aMarkerRoundTripsWithItsKindHint() {
        MarkerPacketS2C packet = new MarkerPacketS2C("Reach the spot",
                new ResourceLocation("minecraft:the_nether"), 1.5D, 64.0D, -2.25D,
                "STRUCTURE");
        assertEquals(packet, MarkerPacketS2CTest.roundTrip(packet),
                "label, dimension, position and hint survive the wire");
    }

    @Test
    void aClearMarkerRoundTripsWithoutAHint() {
        MarkerPacketS2C clear = new MarkerPacketS2C("",
                new ResourceLocation("minecraft:overworld"), 0.0D, 0.0D, 0.0D, "");
        assertEquals(clear, MarkerPacketS2CTest.roundTrip(clear),
                "an empty hint skips its field and decodes back to empty");
    }
}
//?}
