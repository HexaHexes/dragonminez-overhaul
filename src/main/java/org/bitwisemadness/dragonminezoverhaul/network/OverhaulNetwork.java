//? if forge {
package org.bitwisemadness.dragonminezoverhaul.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;

/**
 * This mod's own packet channel (design derived from DragonMineZ
 * Overhaul by Lirou Mage, GPL-3.0 - see CREDITS.txt): one S2C impulse
 * signal today; a separate channel keeps our packet ids away from
 * DragonMineZ's private id space entirely.
 */
public final class OverhaulNetwork {

    private static final String PROTOCOL_VERSION = "1";

    /** The channel every overhaul packet travels on. */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DragonMineZOverhaul.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int packetId;
    private static boolean registered;

    private OverhaulNetwork() {
    }

    /** Registers every packet once (mod construction). */
    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        CHANNEL.registerMessage(packetId++, DashImpulseS2C.class,
                DashImpulseS2C::encode, DashImpulseS2C::decode,
                DashImpulseS2C::handle);
        CHANNEL.registerMessage(packetId++, SetSpeedLimitC2S.class,
                SetSpeedLimitC2S::encode, SetSpeedLimitC2S::decode,
                SetSpeedLimitC2S::handle);
        CHANNEL.registerMessage(packetId++, SyncSpeedLimitS2C.class,
                SyncSpeedLimitS2C::encode, SyncSpeedLimitS2C::decode,
                SyncSpeedLimitS2C::handle);
        CHANNEL.registerMessage(packetId++, MarkerPacketS2C.class,
                MarkerPacketS2C::encode, MarkerPacketS2C::decode,
                MarkerPacketS2C::handle);
        CHANNEL.registerMessage(packetId++, RouteHopS2C.class,
                RouteHopS2C::encode, RouteHopS2C::decode,
                RouteHopS2C::handle);
        CHANNEL.registerMessage(packetId++, CooldownSyncS2C.class,
                CooldownSyncS2C::encode, CooldownSyncS2C::decode,
                CooldownSyncS2C::handle);
        CHANNEL.registerMessage(packetId++, BpSnapshotS2C.class,
                BpSnapshotS2C::encode, BpSnapshotS2C::decode,
                BpSnapshotS2C::handle);
        CHANNEL.registerMessage(packetId++, PrestigeC2S.class,
                PrestigeC2S::encode, PrestigeC2S::decode,
                PrestigeC2S::handle);
        CHANNEL.registerMessage(packetId++, PrestigeFlashS2C.class,
                PrestigeFlashS2C::encode, PrestigeFlashS2C::decode,
                PrestigeFlashS2C::handle);
    }
}
//?}
