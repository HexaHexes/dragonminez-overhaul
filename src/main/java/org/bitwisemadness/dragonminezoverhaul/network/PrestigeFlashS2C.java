//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import org.bitwisemadness.dragonminezoverhaul.client.PrestigeFusionFlashClient;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * The prestige fusion flash (design derived from DragonMineZ-Overhaul
 * by lirou-coder, GPL-3.0 - see CREDITS.txt): one entity id, applied on
 * the client through the same {@link DistExecutor} shape as
 * {@link DashImpulseS2C} so the dedicated server never resolves the
 * client-only renderer class.
 *
 * @param entityId the prestiging entity's id
 */
public record PrestigeFlashS2C(int entityId) {

    /**
     * @param packet the packet
     * @param buffer the network buffer
     */
    public static void encode(PrestigeFlashS2C packet,
            FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
    }

    /**
     * @param buffer the network buffer
     * @return the decoded packet
     */
    public static PrestigeFlashS2C decode(FriendlyByteBuf buffer) {
        return new PrestigeFlashS2C(buffer.readVarInt());
    }

    /**
     * @param packet the packet
     * @param supplier the network context supplier
     */
    public static void handle(PrestigeFlashS2C packet,
            Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> PrestigeFusionFlashClient
                        .trigger(packet.entityId)));
        context.setPacketHandled(true);
    }
}
//?}
