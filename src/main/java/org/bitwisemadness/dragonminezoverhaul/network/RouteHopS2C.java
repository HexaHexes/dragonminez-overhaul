//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.client.ClientMarkerStore;

/**
 * The cross-dimension route's ordered pod hops arriving on the client
 * (charter issue #28 step 2, issue #30; behaviour absorbed clean-room from
 * DMZ Quest Markers - All Rights Reserved). One packet carries the whole
 * chain or an empty list to clear it, so the route updates independently
 * of the marker packet: the marker is a fixed six-field anchor while a
 * route is a variable list that changes with unlock state, not with the
 * objective.
 *
 * <p>The client-side consumption lands with the HUD step (issue #32); the
 * handler accepts and drops for now, keeping the wire format shippable
 * ahead of the renderer.</p>
 *
 * @param hops the pod stops in order, empty for no route
 */
public record RouteHopS2C(List<Hop> hops) {

    /**
     * One pod stop on the route.
     *
     * @param dimension the dimension the pod lands in
     * @param x the landing x
     * @param y the landing y
     * @param z the landing z
     * @param name DragonMine Z's display name, a translation key when
     *     translate is set
     * @param translate whether name is a translation key
     */
    public record Hop(String dimension, double x, double y, double z,
                      String name, boolean translate) {
    }

    /**
     * @param packet the packet
     * @param buffer the wire
     */
    public static void encode(RouteHopS2C packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.hops.size());
        for (Hop hop : packet.hops) {
            buffer.writeUtf(hop.dimension, 256);
            buffer.writeDouble(hop.x);
            buffer.writeDouble(hop.y);
            buffer.writeDouble(hop.z);
            buffer.writeUtf(hop.name);
            buffer.writeBoolean(hop.translate);
        }
    }

    /**
     * @param buffer the wire
     * @return the decoded packet
     */
    public static RouteHopS2C decode(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<Hop> hops = new ArrayList<>(Math.max(0, count));
        for (int index = 0; index < count; index++) {
            hops.add(new Hop(buffer.readUtf(256), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readUtf(),
                    buffer.readBoolean()));
        }
        return new RouteHopS2C(hops);
    }

    /**
     * Hands the route to the client store on the main thread (issue
     * #32); the HUD reads it from there.
     *
     * @param packet the packet
     * @param supplier the network context
     */
    public static void handle(RouteHopS2C packet,
                              Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientMarkerStore.getInstance().updateRoute(packet)));
        context.setPacketHandled(true);
    }
}
//?}
