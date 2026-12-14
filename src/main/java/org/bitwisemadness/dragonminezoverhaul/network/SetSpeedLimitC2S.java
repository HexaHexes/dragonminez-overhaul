//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedLimitState;

/**
 * The radial limiter's pick travelling to the server (overhaul issue
 * #1 WP4): derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) -
 * see CREDITS.txt. Validated like upstream: only a player with the
 * sprint skill may govern their speed, and the server's stored value
 * (never the client's claim) is echoed back through the sync packet.
 *
 * @param value the wanted limit percent
 */
public record SetSpeedLimitC2S(int value) {

    /**
     * @param packet the packet
     * @param buffer the wire
     */
    public static void encode(SetSpeedLimitC2S packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.value);
    }

    /**
     * @param buffer the wire
     * @return the decoded packet
     */
    public static SetSpeedLimitC2S decode(FriendlyByteBuf buffer) {
        return new SetSpeedLimitC2S(buffer.readVarInt());
    }

    /**
     * @param packet the packet
     * @param supplier the network context
     */
    public static void handle(SetSpeedLimitC2S packet,
                              Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !OverhaulConfig.speedLimitEnabled()) {
                return;
            }
            if (player.getCapability(
                    com.dragonminez.common.stats.StatsCapability.INSTANCE)
                    .resolve()
                    .map(data -> data.getSkills().getSkillLevel("sprint") > 0)
                    .orElse(false)) {
                int value = SpeedLimitState.set(player, packet.value);
                OverhaulNetwork.CHANNEL.send(
                        PacketDistributor.PLAYER.with(() -> player),
                        new SyncSpeedLimitS2C(value));
            }
        });
        context.setPacketHandled(true);
    }
}
//?}
