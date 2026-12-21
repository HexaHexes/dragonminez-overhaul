//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.quest.objectives.KillObjective;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * The per-kind target lookups the marker service dispatches to (issue #29).
 * Every method answers empty when the world has no answer yet - the caller
 * caches empties and re-asks after the cache TTL, which is the absorbed
 * mod's empty-retry discipline. Implementations own their own async and
 * backoff; the service only ever sees the current best answer.
 *
 * <p>Each call also carries the refresh's {@link SearchBudget}: a resolver
 * that runs out of it stops early, marks the budget deferred and answers
 * empty, so the following refresh continues the search instead of the
 * server thread paying for all of it in one tick.</p>
 */
public interface ObjectiveTargets {

    /**
     * Locates a structure by its registry id, through DragonMine Z's own
     * structure lookup.
     *
     * @param player the tracked player
     * @param structureId the objective's structure id
     * @param budget this refresh's work slice
     * @return the structure anchor, or empty when not found yet
     */
    Optional<MarkerTarget> structure(ServerPlayer player, String structureId,
            SearchBudget budget);

    /**
     * Locates the nearest region of a biome id or {@code #tag}.
     *
     * @param player the tracked player
     * @param biomeId the objective's biome id or tag
     * @param budget this refresh's work slice
     * @return the biome anchor, or empty when not found yet
     */
    Optional<MarkerTarget> biome(ServerPlayer player, String biomeId, SearchBudget budget);

    /**
     * Resolves a dimension objective's entry point from DMZ's own data.
     *
     * @param player the tracked player
     * @param dimensionId the objective's dimension id
     * @param budget this refresh's work slice
     * @return the entry anchor, or empty when no data names one
     */
    Optional<MarkerTarget> dimension(ServerPlayer player, String dimensionId,
            SearchBudget budget);

    /**
     * Wraps an objective-carried position.
     *
     * @param player the tracked player
     * @param pos the objective's target position
     * @param radius the objective's arrival radius, owned by the arrival
     *     check rather than by the anchor
     * @param budget this refresh's work slice
     * @return the position as a target
     */
    Optional<MarkerTarget> coords(ServerPlayer player, BlockPos pos, int radius,
            SearchBudget budget);

    /**
     * Locates an NPC by id through DMZ's placement data.
     *
     * @param player the tracked player
     * @param npcId the objective's npc id
     * @param budget this refresh's work slice
     * @return the npc anchor, or empty when not found yet
     */
    Optional<MarkerTarget> npc(ServerPlayer player, String npcId, SearchBudget budget);

    /**
     * Wraps an escort objective's destination, which names its own
     * dimension.
     *
     * @param player the tracked player
     * @param pos the escort destination
     * @param radius the escort's arrival radius
     * @param dimensionId the escort's dimension, or null for the player's
     * @param budget this refresh's work slice
     * @return the destination as a target
     */
    Optional<MarkerTarget> escort(ServerPlayer player, BlockPos pos, int radius,
            String dimensionId, SearchBudget budget);

    /**
     * Finds the nearest living entity of a kill objective - the
     * {@code showNonLocationObjectives} anchor. DMZ's own matcher decides
     * which entity types count.
     *
     * @param player the tracked player
     * @param objective the kill objective to anchor on
     * @param budget this refresh's work slice
     * @return the nearest live entity, or empty when none is close
     */
    Optional<MarkerTarget> kill(ServerPlayer player, KillObjective objective,
            SearchBudget budget);
}
//?}
