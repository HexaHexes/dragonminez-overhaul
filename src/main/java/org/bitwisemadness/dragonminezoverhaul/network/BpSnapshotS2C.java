//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BattlePowerCurve;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BattlePowerSettings;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BattlePowerSource;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BattlePowerStacking;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpSnapshot;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpView;

/**
 * The battle-power view arriving on the client (charter issue #42, step
 * 4): the server's settings and this player's two battle powers, sent on
 * login, every tenth tick and after every config change. The client
 * surfaces read only this snapshot - the settings ride inside it, so no
 * balance-config bytes packet is needed (a documented deviation from the
 * absorbed mod, which shipped the toml bytes).
 */
public record BpSnapshotS2C(BpSnapshot snapshot) {

    /**
     * @param packet the packet
     * @param buffer the wire
     */
    public static void encode(BpSnapshotS2C packet, FriendlyByteBuf buffer) {
        BattlePowerSettings settings = packet.snapshot().settings();
        buffer.writeEnum(settings.source());
        buffer.writeEnum(settings.curve());
        buffer.writeEnum(settings.stacking());
        buffer.writeDouble(settings.lowBattlePower());
        buffer.writeDouble(settings.lowMultiplier());
        buffer.writeDouble(settings.midBattlePower());
        buffer.writeDouble(settings.midMultiplier());
        buffer.writeDouble(settings.targetBattlePower());
        buffer.writeDouble(settings.targetMultiplier());
        buffer.writeDouble(settings.cap());
        buffer.writeDouble(packet.snapshot().base());
        buffer.writeDouble(packet.snapshot().current());
    }

    /**
     * @param buffer the wire
     * @return the decoded packet
     */
    public static BpSnapshotS2C decode(FriendlyByteBuf buffer) {
        BattlePowerSource source = buffer.readEnum(BattlePowerSource.class);
        BattlePowerCurve curve = buffer.readEnum(BattlePowerCurve.class);
        BattlePowerStacking stacking =
                buffer.readEnum(BattlePowerStacking.class);
        double lowBp = buffer.readDouble();
        double lowMult = buffer.readDouble();
        double midBp = buffer.readDouble();
        double midMult = buffer.readDouble();
        double targetBp = buffer.readDouble();
        double targetMult = buffer.readDouble();
        double cap = buffer.readDouble();
        BattlePowerSettings settings = new BattlePowerSettings(source, curve,
                stacking, lowBp, lowMult, midBp, midMult, targetBp,
                targetMult, cap);
        double base = buffer.readDouble();
        double current = buffer.readDouble();
        return new BpSnapshotS2C(new BpSnapshot(settings, base, current));
    }

    /**
     * @param packet the packet
     * @param supplier the network context
     */
    public static void handle(BpSnapshotS2C packet,
            Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> BpView.applyClient(packet.snapshot())));
        context.setPacketHandled(true);
    }
}
//?}
