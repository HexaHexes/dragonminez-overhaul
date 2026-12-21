//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.client.ClientMarkerStore;

/**
 * The tracked quest's next objective target arriving on the client
 * (charter issue #28 step 1, issue #29; behaviour absorbed clean-room from
 * DMZ Quest Markers - All Rights Reserved). The server sends one only when
 * the target changed, so the client can render and re-style without
 * churn. The hint names the objective kind so arrival can be styled per
 * kind; the marker's position is the objective's anchor in the named
 * dimension.
 *
 * <p>The client-side consumption lands with the HUD step (issue #32);
 * until then the handler accepts and drops the packet, which keeps the
 * wire format and the sync discipline shippable ahead of the renderer.</p>
 *
 * @param label the display line the objective resolves to
 * @param dimension the dimension the target lives in
 * @param x the target's x
 * @param y the target's y
 * @param z the target's z
 * @param hint the objective kind, or an empty string when none applies
 */
public record MarkerPacketS2C(String label, ResourceLocation dimension,
                              double x, double y, double z, String hint) {

    /**
     * @param packet the packet
     * @param buffer the wire
     */
    public static void encode(MarkerPacketS2C packet, FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.label);
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeDouble(packet.x);
        buffer.writeDouble(packet.y);
        buffer.writeDouble(packet.z);
        // The hint is optional on the wire, matching the absorbed format.
        buffer.writeBoolean(!packet.hint.isEmpty());
        if (!packet.hint.isEmpty()) {
            buffer.writeUtf(packet.hint);
        }
    }

    /**
     * @param buffer the wire
     * @return the decoded packet
     */
    public static MarkerPacketS2C decode(FriendlyByteBuf buffer) {
        String label = buffer.readUtf();
        ResourceLocation dimension = buffer.readResourceLocation();
        double x = buffer.readDouble();
        double y = buffer.readDouble();
        double z = buffer.readDouble();
        String hint = buffer.readBoolean() ? buffer.readUtf() : "";
        return new MarkerPacketS2C(label, dimension, x, y, z, hint);
    }

    /**
     * Hands the marker to the client store on the main thread (issue
     * #32); the HUD reads it from there.
     *
     * @param packet the packet
     * @param supplier the network context
     */
    public static void handle(MarkerPacketS2C packet,
                              Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    ClientMarkerStore.getInstance().updateMarker(
                            minecraft.player == null ? null
                                    : minecraft.player.level().dimension().location(),
                            packet);
                }));
        context.setPacketHandled(true);
    }
}
//?}
