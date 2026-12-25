//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.client.DormantState;

/**
 * The wish cooldown's per-set clock arriving on the client (issue #49,
 * the owner-directed dormant ball visual): one entry per timed ball set,
 * active with the seconds left, or inactive. Sent on login, after every
 * timer write and on the periodic heartbeat, so the client's dormant
 * render branch always quotes the truth; between syncs the client counts
 * its own clock down.
 */
public record CooldownSyncS2C(boolean earthActive, int earthRemaining,
        boolean namekActive, int namekRemaining,
        boolean superActive, int superRemaining) {

    /**
     * @param packet the packet
     * @param buffer the wire
     */
    public static void encode(CooldownSyncS2C packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.earthActive);
        buffer.writeVarInt(packet.earthRemaining);
        buffer.writeBoolean(packet.namekActive);
        buffer.writeVarInt(packet.namekRemaining);
        buffer.writeBoolean(packet.superActive);
        buffer.writeVarInt(packet.superRemaining);
    }

    /**
     * @param buffer the wire
     * @return the decoded packet
     */
    public static CooldownSyncS2C decode(FriendlyByteBuf buffer) {
        return new CooldownSyncS2C(buffer.readBoolean(), buffer.readVarInt(),
                buffer.readBoolean(), buffer.readVarInt(),
                buffer.readBoolean(), buffer.readVarInt());
    }

    /**
     * @param packet the packet
     * @param supplier the network context
     */
    public static void handle(CooldownSyncS2C packet,
                              Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DormantState.apply(packet)));
        context.setPacketHandled(true);
    }
}
//?}
