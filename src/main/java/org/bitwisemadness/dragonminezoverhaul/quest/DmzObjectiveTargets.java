//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.quest.QuestLocationHelper;
import com.dragonminez.common.quest.objectives.KillObjective;
import com.dragonminez.server.world.dimension.OtherworldDimension;
import com.dragonminez.server.world.structure.helper.StructureLocator;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The DragonMine Z backed target lookups (issue #29): every anchor comes
 * from the mod's own live data - its structure lookup, its location checks,
 * its NPC placement file, its published dimension arrivals - never from a
 * table of ours. Each search is bounded by its {@link SearchBudget} and a
 * biome sweep resumes from its cursor on the next refresh, so no world scan
 * ever runs unbounded on the server thread.
 *
 * <p>Behaviour absorbed clean-room from DMZ Quest Markers (All Rights
 * Reserved): the seams are DragonMine Z's, the search discipline is
 * described in issue #29, and no constant comes from the source mod.</p>
 */
public final class DmzObjectiveTargets implements ObjectiveTargets {

    private static final Logger LOG = LogUtils.getLogger();

    /** Blocks between two biome samples, and how many rings out they go. */
    private static final int BIOME_SAMPLE_STEP = 48;
    private static final int BIOME_SAMPLE_RINGS = 6;

    /** How far out a kill anchor may look, in blocks. */
    private static final int KILL_SCAN_RANGE = 64;

    /** Live biome sweeps remembered at once; the oldest is dropped. */
    private static final int BIOME_CURSOR_LIMIT = 128;

    /** DragonMine Z's placement file, relative to the world root. */
    private static final Path NPC_PLACEMENTS =
            Path.of("dragonminez", "npcs", "placements.json");

    /** Sample offsets ordered by ring, so a sweep can resume mid-list. */
    private static final int[][] BIOME_OFFSETS = biomeOffsets();

    /** Live sweeps: player and biome key to next offset and origin. */
    private final Map<String, int[]> biomeSweeps = new HashMap<>();

    /** The placement rows last read, with the file's modification time. */
    private Path placementsPath;
    private long placementsModified;
    private List<NpcPlacements.NpcPlacement> placements = List.of();

    @Override
    public Optional<MarkerTarget> structure(ServerPlayer player, String structureId,
            SearchBudget budget) {
        ServerLevel level = serverLevel(player);
        if (level == null) {
            return Optional.empty();
        }
        if (!budget.spend()) {
            budget.defer();
            return Optional.empty();
        }
        return structureAnchor(level, structureId, player.blockPosition())
                .map(pos -> new MarkerTarget(level.dimension().location(), pos));
    }

    @Override
    public Optional<MarkerTarget> biome(ServerPlayer player, String biomeId,
            SearchBudget budget) {
        if (biomeId == null || biomeId.isBlank()) {
            return Optional.empty();
        }
        ServerLevel level = serverLevel(player);
        if (level == null) {
            return Optional.empty();
        }
        BlockPos origin = player.blockPosition();
        String key = player.getUUID() + "|" + biomeId;
        int[] sweep = biomeSweeps.get(key);
        int index = sweep == null ? 0 : sweep[0];
        int fromX = sweep == null ? origin.getX() : sweep[1];
        int fromZ = sweep == null ? origin.getZ() : sweep[2];
        while (index < BIOME_OFFSETS.length) {
            int[] offset = BIOME_OFFSETS[index];
            int x = fromX + offset[0] * BIOME_SAMPLE_STEP;
            int z = fromZ + offset[1] * BIOME_SAMPLE_STEP;
            index++;
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                continue;
            }
            if (!budget.spend()) {
                index--;
                budget.defer();
                rememberSweep(key, index, fromX, fromZ);
                return Optional.empty();
            }
            BlockPos sample = new BlockPos(x,
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (QuestLocationHelper.matchesBiome(level, sample, biomeId)) {
                biomeSweeps.remove(key);
                return Optional.of(new MarkerTarget(level.dimension().location(), sample));
            }
        }
        biomeSweeps.remove(key);
        return Optional.empty();
    }

    @Override
    public Optional<MarkerTarget> dimension(ServerPlayer player, String dimensionId,
            SearchBudget budget) {
        ResourceLocation id = parseId(dimensionId);
        if (id == null) {
            return Optional.empty();
        }
        ServerLevel target = levelFor(player, id);
        if (target == null) {
            return Optional.empty();
        }
        if (!budget.spend()) {
            budget.defer();
            return Optional.empty();
        }
        Vec3 arrival = arrivalFor(id);
        BlockPos anchor = arrival == null ? target.getSharedSpawnPos()
                : BlockPos.containing(arrival.x, arrival.y, arrival.z);
        return Optional.of(new MarkerTarget(id, anchor));
    }

    @Override
    public Optional<MarkerTarget> coords(ServerPlayer player, BlockPos pos, int radius,
            SearchBudget budget) {
        ServerLevel level = serverLevel(player);
        if (level == null || pos == null) {
            return Optional.empty();
        }
        if (!budget.spend()) {
            budget.defer();
            return Optional.empty();
        }
        return Optional.of(new MarkerTarget(level.dimension().location(), pos));
    }

    @Override
    public Optional<MarkerTarget> npc(ServerPlayer player, String npcId, SearchBudget budget) {
        if (npcId == null || npcId.isBlank()) {
            return Optional.empty();
        }
        ServerLevel level = serverLevel(player);
        if (level == null) {
            return Optional.empty();
        }
        Optional<NpcPlacements.NpcPlacement> row =
                NpcPlacements.byNpcId(placements(player), npcId);
        return row.isEmpty() ? Optional.empty() : anchor(row.get(), player, budget);
    }

    @Override
    public Optional<MarkerTarget> escort(ServerPlayer player, BlockPos pos, int radius,
            String dimensionId, SearchBudget budget) {
        if (player == null || pos == null) {
            return Optional.empty();
        }
        ResourceLocation id = dimensionId(dimensionId, player.level().dimension().location());
        ServerLevel level = levelFor(player, id);
        if (level == null) {
            return Optional.empty();
        }
        if (!budget.spend()) {
            budget.defer();
            return Optional.empty();
        }
        return Optional.of(new MarkerTarget(id, pos));
    }

    @Override
    public Optional<MarkerTarget> kill(ServerPlayer player, KillObjective objective,
            SearchBudget budget) {
        if (objective == null) {
            return Optional.empty();
        }
        ServerLevel level = serverLevel(player);
        if (level == null) {
            return Optional.empty();
        }
        if (!budget.spend()) {
            budget.defer();
            return Optional.empty();
        }
        AABB area = player.getBoundingBox().inflate(KILL_SCAN_RANGE);
        Entity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Entity entity : level.getEntities(player, area,
                candidate -> objective.matches(candidate.getType()))) {
            double distance = player.distanceToSqr(entity);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = entity;
            }
        }
        return nearest == null ? Optional.empty()
                : Optional.of(new MarkerTarget(level.dimension().location(),
                        nearest.blockPosition()));
    }

    /**
     * Resolves an NPC placement row into its anchor: explicit coordinates
     * first (DragonMine Z writes them already resolved), and a structure
     * id otherwise, through the same lookup {@code isInStructure} uses.
     *
     * @param row the placement row
     * @param player the tracked player
     * @param budget this refresh's work slice
     * @return the npc anchor, or empty when the row names nothing usable
     */
    private Optional<MarkerTarget> anchor(NpcPlacements.NpcPlacement row,
            ServerPlayer player, SearchBudget budget) {
        ResourceLocation id = dimensionId(row.dimension(), player.level().dimension().location());
        ServerLevel level = levelFor(player, id);
        if (level == null) {
            return Optional.empty();
        }
        if (row.x() != null && row.y() != null && row.z() != null) {
            return Optional.of(new MarkerTarget(id, placedPosition(row, level)));
        }
        if (row.structure() == null) {
            return Optional.empty();
        }
        if (!budget.spend()) {
            budget.defer();
            return Optional.empty();
        }
        return structureAnchor(level, row.structure(), player.blockPosition())
                .map(pos -> new MarkerTarget(id, pos));
    }

    /** The row's own coordinates, offset from spawn when the row says so. */
    private static BlockPos placedPosition(NpcPlacements.NpcPlacement row, ServerLevel level) {
        double x = row.x();
        double y = row.y();
        double z = row.z();
        if (row.relativeToSpawn()) {
            BlockPos spawn = level.getSharedSpawnPos();
            x += spawn.getX();
            y += spawn.getY();
            z += spawn.getZ();
        }
        return BlockPos.containing(x, y, z);
    }

    /** The structure anchor, or empty when the id or the world refuses it. */
    private static Optional<BlockPos> structureAnchor(ServerLevel level, String structureId,
            BlockPos origin) {
        if (structureId == null || structureId.isBlank() || !structureId.contains(":")) {
            return Optional.empty();
        }
        try {
            ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE,
                    new ResourceLocation(structureId));
            return Optional.ofNullable(StructureLocator.locateStructure(level, key, origin));
        } catch (RuntimeException broken) {
            LOG.debug("structure lookup failed for {}", structureId, broken);
            return Optional.empty();
        }
    }

    /**
     * The arrival anchor for a dimension objective: DragonMine Z publishes
     * one for the dimensions it owns, and every other dimension answers with
     * its own shared spawn - DragonMine Z's data either way, gated behind
     * the marker switch.
     *
     * @param id the dimension id
     * @return DragonMine Z's published arrival, or null for the spawn
     */
    private static Vec3 arrivalFor(ResourceLocation id) {
        if (id.equals(OtherworldDimension.OTHERWORLD_KEY.location())) {
            return OtherworldDimension.SPIRIT_ARRIVAL;
        }
        return null;
    }

    /** The placement rows DragonMine Z last wrote, read on change only. */
    private List<NpcPlacements.NpcPlacement> placements(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return List.of();
        }
        Path file = server.getWorldPath(LevelResource.ROOT).resolve(NPC_PLACEMENTS);
        long modified;
        try {
            modified = Files.getLastModifiedTime(file).toMillis();
        } catch (IOException absent) {
            placementsPath = file;
            placementsModified = 0L;
            placements = List.of();
            return placements;
        }
        if (file.equals(placementsPath) && modified == placementsModified) {
            return placements;
        }
        try {
            placements = NpcPlacements.parse(Files.readString(file));
            placementsPath = file;
            placementsModified = modified;
            return placements;
        } catch (IOException | RuntimeException broken) {
            LOG.debug("placement file unreadable at {}", file, broken);
            return List.of();
        }
    }

    private void rememberSweep(String key, int index, int originX, int originZ) {
        if (biomeSweeps.size() >= BIOME_CURSOR_LIMIT) {
            biomeSweeps.clear();
        }
        biomeSweeps.put(key, new int[] {index, originX, originZ});
    }

    private static ServerLevel serverLevel(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        return player.level() instanceof ServerLevel level ? level : null;
    }

    private static ServerLevel levelFor(ServerPlayer player, ResourceLocation dimensionId) {
        MinecraftServer server = player == null ? null : player.level().getServer();
        if (server == null) {
            return null;
        }
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
    }

    private static ResourceLocation dimensionId(String raw, ResourceLocation fallback) {
        ResourceLocation parsed = parseId(raw);
        return parsed == null ? fallback : parsed;
    }

    private static ResourceLocation parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(raw);
    }

    /** Sample offsets ordered by Chebyshev ring, so a sweep can resume. */
    private static int[][] biomeOffsets() {
        int span = BIOME_SAMPLE_RINGS * 2 + 1;
        List<int[]> offsets = new ArrayList<>(span * span);
        for (int ring = 0; ring <= BIOME_SAMPLE_RINGS; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) {
                        offsets.add(new int[] {dx, dz});
                    }
                }
            }
        }
        return offsets.toArray(new int[0][]);
    }
}
//?}
