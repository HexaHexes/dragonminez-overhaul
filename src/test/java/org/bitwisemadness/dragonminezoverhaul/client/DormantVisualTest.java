//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.bitwisemadness.dragonminezoverhaul.network.CooldownSyncS2C;
import org.junit.jupiter.api.Test;

/**
 * Pins the dormant ball visual's logic (issue #49): the sync packet's
 * wire round-trip, the client store's countdown and logout clear, the
 * dormant decision (including the knob answering false for everything),
 * and the texture resolution order - Sparking's stone textures where
 * Sparking ships them, this mod's own fallback where it does not. The
 * client proof (a player on cooldown sees stone-look balls) stays with
 * the cutover's screenshots.
 */
class DormantVisualTest {

    private static CooldownSyncS2C roundTrip(CooldownSyncS2C packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        CooldownSyncS2C.encode(packet, buffer);
        CooldownSyncS2C decoded = CooldownSyncS2C.decode(buffer);
        assertEquals(0, buffer.readableBytes(),
                "the packet must decode exactly its own bytes");
        return decoded;
    }

    @Test
    void theSyncPacketRoundTrips() {
        CooldownSyncS2C packet = new CooldownSyncS2C(true, 3600,
                false, 0, true, 59);
        CooldownSyncS2C decoded = DormantVisualTest.roundTrip(packet);
        assertEquals(packet.earthActive(), decoded.earthActive());
        assertEquals(packet.earthRemaining(), decoded.earthRemaining());
        assertEquals(packet.namekActive(), decoded.namekActive());
        assertEquals(packet.namekRemaining(), decoded.namekRemaining());
        assertEquals(packet.superActive(), decoded.superActive());
        assertEquals(packet.superRemaining(), decoded.superRemaining());
    }

    @Test
    void theSyncPacketCarriesLargeTimers() {
        // 87600 hours = 315,360,000 seconds - the knob's maximum span.
        CooldownSyncS2C packet = new CooldownSyncS2C(true, 315_360_000,
                true, 172_800, true, 1);
        CooldownSyncS2C decoded = DormantVisualTest.roundTrip(packet);
        assertEquals(315_360_000, decoded.earthRemaining());
        assertEquals(172_800, decoded.namekRemaining());
    }

    @Test
    void theStoreCountsDownAndClears() {
        DormantState.apply(new CooldownSyncS2C(true, 2, false, 0,
                false, 0));
        assertTrue(DormantState.dormant("earth", 40, true),
                "two seconds arrive as a live countdown");
        // The store answers per set: earth live, namek inactive.
        assertTrue(DormantState.isDormant("earth"),
                "the store's earth clock is live");
        assertFalse(DormantState.isDormant("namek"),
                "a set the packet left inactive stays inactive");
        assertFalse(DormantState.isDormant("super"),
                "an untouched set stays inactive");
        // Ticks age the clock out exactly like the client loop.
        assertTrue(DormantState.dormant("earth", 1, true),
                "one tick left must still read dormant");
        assertFalse(DormantState.dormant("earth", 0, true),
                "an expired clock reads as a living ball");
        DormantState.clear();
        assertFalse(DormantState.isDormant("earth"),
                "the logout clear must empty every clock");
        assertFalse(DormantState.isDormant("namek"),
                "the logout clear must empty every clock");
    }

    @Test
    void theDecisionKnobAndSetsArePinned() {
        assertTrue(DormantState.dormant("earth", 100, true),
                "an active earth timer with the knob on reads dormant");
        assertFalse(DormantState.dormant("earth", 100, false),
                "knob off always answers false - zero syncs, no render branch");
        assertFalse(DormantState.dormant("namek", 100, false),
                "knob off for namek too");
        assertFalse(DormantState.dormant("super", 100, false),
                "knob off for super too");
        // The timed sets only: DragonMineZ's demon-realm set is untimed.
        assertFalse(DormantState.dormant("demon", 100, true),
                "an untimed set never reads dormant");
        assertFalse(DormantState.dormant("unknown-set", 100, true),
                "an unknown set never reads dormant");
        assertFalse(DormantState.dormant(null, 100, true),
                "no set id never reads dormant");
    }

    @Test
    void theDecisionIsPureAgainstNegativeTicks() {
        assertFalse(DormantState.dormant("earth", -1, true),
                "a clock under flow never reads dormant");
        assertTrue(DormantState.dormant("earth", 1, true),
                "the last tick still reads dormant");
    }

    @Test
    void theTextureResolutionFollowsTheOwnerRuling() {
        // Sparking loaded: its stable stone textures answer, per set.
        assertEquals(new net.minecraft.resources.ResourceLocation("dmzsparking",
                "textures/block/stone_dballblock.png"),
                DormantTextures.dormant("earth", true),
                "earth's stone look is Sparking's own texture");
        assertEquals(new net.minecraft.resources.ResourceLocation("dmzsparking",
                "textures/block/stone_dballnamekblock.png"),
                DormantTextures.dormant("namek", true),
                "namek's stone look is Sparking's own texture");
        // Sparking ships no stone look for the provider-gated sets.
        assertEquals(new net.minecraft.resources.ResourceLocation(
                "dragonminez_overhaul", "textures/block/dormant_dball.png"),
                DormantTextures.dormant("super", true),
                "the super set falls back to this mod's dormant texture");
        // Sparking absent: everything falls back to this mod's texture.
        assertEquals(new net.minecraft.resources.ResourceLocation(
                "dragonminez_overhaul", "textures/block/dormant_dball.png"),
                DormantTextures.dormant("earth", false),
                "without Sparking even earth uses the fallback");
        assertEquals(new net.minecraft.resources.ResourceLocation(
                "dragonminez_overhaul", "textures/block/dormant_dball.png"),
                DormantTextures.dormant("namek", false),
                "without Sparking even namek uses the fallback");
    }
}
//?}
