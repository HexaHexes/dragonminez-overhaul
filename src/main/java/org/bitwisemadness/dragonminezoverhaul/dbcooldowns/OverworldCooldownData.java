//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The production store: the overworld's SavedData, resolved once per server
 * and seeded from the source mod's file on the very first use.
 *
 * <p>The supplier {@link #create} runs only while our own file is missing,
 * which is what makes the migration one shot, and it runs only while the
 * feature is enabled, which is what keeps a disabled config from creating
 * a file at all.</p>
 */
public final class OverworldCooldownData implements CooldownDataAccess {

    private MinecraftServer bound;
    private CooldownData cached;

    @Override
    public CooldownData get() {
        if (!OverhaulConfig.dbCooldownsEnabled()) {
            return null;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return null;
        }
        if (server != bound) {
            bound = server;
            cached = null;
        }
        if (cached == null) {
            ServerLevel overworld = server.getLevel(Level.OVERWORLD);
            if (overworld == null) {
                return null;
            }
            cached = overworld.getDataStorage().computeIfAbsent(
                    CooldownData::load, () -> create(server), CooldownData.STORAGE_NAME);
        }
        return cached;
    }

    @Override
    public void flush() {
        if (cached == null || !OverhaulConfig.dbCooldownsEnabled()) {
            return;
        }
        MinecraftServer server = bound;
        if (server == null) {
            return;
        }
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld != null) {
            overworld.getDataStorage().save();
        }
    }

    /**
     * Builds the store when our file is absent: whatever the source mod
     * left behind, converted, or a clean default when it left nothing.
     *
     * @param server the running server, for the world path
     * @return the store to persist from now on
     */
    private static CooldownData create(MinecraftServer server) {
        Path dataDir = server.getWorldPath(LevelResource.ROOT).resolve("data");
        SourceMigration.State migrated = SourceMigration.read(dataDir);
        if (migrated == null) {
            return CooldownData.fresh();
        }
        CooldownData data = migrated.toCooldownData();
        data.setDirty();
        return data;
    }
}
//?}
