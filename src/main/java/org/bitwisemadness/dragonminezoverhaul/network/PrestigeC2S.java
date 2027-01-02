//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeService;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * The prestige request (design derived from DragonMineZ-Overhaul by
 * lirou-coder, GPL-3.0 - see CREDITS.txt): an empty payload - the
 * confirmation screen already vetted the click, the server re-runs every
 * gate itself - handled on the network thread's work queue like the rest
 * of this channel.
 */
public record PrestigeC2S() {

    /**
     * @param packet the packet
     * @param buffer the network buffer
     */
    public static void encode(PrestigeC2S packet, FriendlyByteBuf buffer) {
        // Empty payload: nothing to write.
    }

    /**
     * @param buffer the network buffer
     * @return the decoded packet
     */
    public static PrestigeC2S decode(FriendlyByteBuf buffer) {
        return new PrestigeC2S();
    }

    /**
     * @param packet the packet
     * @param supplier the network context supplier
     */
    public static void handle(PrestigeC2S packet,
            Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                PrestigeService.tryPrestige(player);
            }
        });
        context.setPacketHandled(true);
    }
}
//?}
