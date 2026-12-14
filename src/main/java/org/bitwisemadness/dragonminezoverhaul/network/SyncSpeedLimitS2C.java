//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedLimitState;

/**
 * The server's stored speed limit arriving on the client (overhaul
 * issue #1 WP4): derived from DragonMineZ-Overhaul by Lirou Mage
 * (GPL-3.0) - see CREDITS.txt. Sent on login, respawn and every
 * accepted pick, so the radial face text always quotes the truth.
 *
 * @param value the limit percent the server holds
 */
public record SyncSpeedLimitS2C(int value) {

    /**
     * @param packet the packet
     * @param buffer the wire
     */
    public static void encode(SyncSpeedLimitS2C packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.value);
    }

    /**
     * @param buffer the wire
     * @return the decoded packet
     */
    public static SyncSpeedLimitS2C decode(FriendlyByteBuf buffer) {
        return new SyncSpeedLimitS2C(buffer.readVarInt());
    }

    /**
     * @param packet the packet
     * @param supplier the network context
     */
    public static void handle(SyncSpeedLimitS2C packet,
                              Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> SpeedLimitState.setClient(packet.value));
        context.setPacketHandled(true);
    }
}
//?}
