//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.bitwisemadness.dragonminezoverhaul.network.BpSnapshotS2C;
import org.junit.jupiter.api.Test;

/**
 * Pins the battle-power view sync (charter issue #42, step 4): the
 * packet's wire round-trip carries the full settings plus both battle
 * powers, the snapshot's derivations answer per the configured source,
 * and the display rounding matches the charter's documented examples.
 */
class BpSnapshotS2CTest {

    private static final BattlePowerSettings BALANCED =
            BattlePowerSettings.BALANCED;

    private static BpSnapshotS2C roundTrip(BpSnapshotS2C packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        BpSnapshotS2C.encode(packet, buffer);
        BpSnapshotS2C decoded = BpSnapshotS2C.decode(buffer);
        assertEquals(0, buffer.readableBytes(),
                "the packet must decode exactly its own bytes");
        return decoded;
    }

    @Test
    void theSnapshotRoundTripsWithTheSettings() {
        BpSnapshot snapshot = new BpSnapshot(BALANCED, 5000.0D, 7500.0D);
        BpSnapshot decoded = roundTrip(new BpSnapshotS2C(snapshot))
                .snapshot();
        assertEquals(BALANCED, decoded.settings(),
                "the full settings ride the wire");
        assertEquals(5000.0D, decoded.base(), 1.0E-9D,
                "the base power survives the wire");
        assertEquals(7500.0D, decoded.current(), 1.0E-9D,
                "the current power survives the wire");
    }

    @Test
    void theSnapshotRoundTripsWithCustomAnchors() {
        BattlePowerSettings custom = new BattlePowerSettings(
                BattlePowerSource.CURRENT_FORM, BattlePowerCurve.LEGACY_LINEAR,
                BattlePowerStacking.MULTIPLICATIVE, 2000.0D, 1.2D, 20_000.0D,
                1.4D, 2.0E9D, 80.0D, 25.0D);
        BpSnapshot decoded = roundTrip(new BpSnapshotS2C(
                new BpSnapshot(custom, 1.0E8D, 2.5E8D))).snapshot();
        assertEquals(custom, decoded.settings(),
                "custom anchors and the cap survive the wire");
        assertEquals(BattlePowerSource.CURRENT_FORM,
                decoded.settings().source(),
                "the source survives the wire");
        assertEquals(25.0D, decoded.settings().cap(), 1.0E-9D,
                "the cap survives the wire");
    }

    @Test
    void theSelectedPowerFollowsTheSource() {
        BpSnapshot baseForm = new BpSnapshot(BALANCED, 5000.0D, 9000.0D);
        assertEquals(5000.0D, baseForm.selected(), 1.0E-9D,
                "BASE_FORM selects the underlying strength");
        BattlePowerSettings currentForm = new BattlePowerSettings(
                BattlePowerSource.CURRENT_FORM, BALANCED.curve(),
                BALANCED.stacking(), 1000.0D, 1.1D, 10_000.0D, 1.25D,
                1.0E9D, 100.0D, 0.0D);
        BpSnapshot activeForm = new BpSnapshot(currentForm, 5000.0D,
                9000.0D);
        assertEquals(9000.0D, activeForm.selected(), 1.0E-9D,
                "CURRENT_FORM selects the active power");
        assertEquals(BALANCED.multiplier(5000.0D),
                baseForm.multiplier(), 1.0E-9D,
                "the factor derives from the selected power");
    }

    @Test
    void theDisplayRoundingMatchesTheDocumentedExamples() {
        // N x2.00, B x14.68: additive combine -> 15.68, multiplicative
        // -> 29.36; both display rounded to two decimals.
        BattlePowerSettings additive = new BattlePowerSettings(
                BattlePowerSource.BASE_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 10_000.0D,
                1.25D, 1.0E9D, 100.0D, 0.0D);
        BattlePowerSettings multiplicative = new BattlePowerSettings(
                BattlePowerSource.BASE_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
                BattlePowerStacking.MULTIPLICATIVE, 1000.0D, 1.1D,
                10_000.0D, 1.25D, 1.0E9D, 100.0D, 0.0D);
        assertEquals(15.68D, additive.combine(2.0D, 14.68D), 1.0E-9D,
                "the additive example folds to 15.68");
        assertEquals(29.36D,
                multiplicative.combine(2.0D, 14.68D), 1.0E-9D,
                "the multiplicative example folds to 29.36");
        assertEquals("15.68", String.format(java.util.Locale.ROOT, "%.2f",
                additive.combine(2.0D, 14.68D)),
                "the display rounding matches the additive example");
        assertEquals("29.36", String.format(java.util.Locale.ROOT, "%.2f",
                multiplicative.combine(2.0D, 14.68D)),
                "the display rounding matches the multiplicative example");
    }
}
//?}
