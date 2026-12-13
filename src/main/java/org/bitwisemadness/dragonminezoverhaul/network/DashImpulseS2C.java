//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.client.DashImpulseClient;

/**
 * Explicit signal that a combat-flight dash completed server-side
 * (design derived from DragonMineZ-Overhaul by Lirou Mage, GPL-3.0 -
 * see CREDITS.txt): the client applies the matching impulse locally so
 * the dash feels instant instead of waiting for the movement sync.
 *
 * @param direction 0 forward, 1 back, 2 left, 3 right
 */
public record DashImpulseS2C(int direction) {

    /**
     * @param packet the packet
     * @param buffer the network buffer
     */
    public static void encode(DashImpulseS2C packet, FriendlyByteBuf buffer) {
        buffer.writeByte(packet.direction);
    }

    /**
     * @param buffer the network buffer
     * @return the decoded packet
     */
    public static DashImpulseS2C decode(FriendlyByteBuf buffer) {
        return new DashImpulseS2C(buffer.readByte());
    }

    /**
     * @param packet the packet
     * @param supplier the network context supplier
     */
    public static void handle(DashImpulseS2C packet,
                              Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DashImpulseClient.apply(packet.direction)));
        context.setPacketHandled(true);
    }
}
//?}
