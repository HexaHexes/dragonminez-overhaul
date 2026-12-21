//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.quest.QuestObjective;
import com.dragonminez.common.quest.objectives.BiomeObjective;
import com.dragonminez.common.quest.objectives.CoordsObjective;
import com.dragonminez.common.quest.objectives.DeliverObjective;
import com.dragonminez.common.quest.objectives.DimensionObjective;
import com.dragonminez.common.quest.objectives.EscortObjective;
import com.dragonminez.common.quest.objectives.KillObjective;
import com.dragonminez.common.quest.objectives.StructureObjective;
import com.dragonminez.common.quest.objectives.TalkToObjective;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * The objective to seam dispatch (issue #29): turns the current DragonMine Z
 * objective into the lookup {@link ObjectiveTargets} answers, extracting the
 * values the objective itself carries. The table is pure - the world work
 * stays behind the targets seam - so every objective type resolves against
 * synthetic quest data in the JUnit suite, the way DragonMine Z's own
 * location check dispatches on the objective class.
 */
public final class ObjectiveDispatch {

    private ObjectiveDispatch() {
    }

    /**
     * Resolves one objective through the targets seam.
     *
     * @param targets the per-kind lookups
     * @param player the tracked player
     * @param objective the quest's current objective
     * @param budget this refresh's work slice
     * @return the objective's anchor, or empty when it carries none
     */
    public static Optional<MarkerTarget> resolve(ObjectiveTargets targets,
            ServerPlayer player, QuestObjective objective, SearchBudget budget) {
        if (objective instanceof StructureObjective structure) {
            return targets.structure(player, structure.getStructureId(), budget);
        }
        if (objective instanceof BiomeObjective biome) {
            return targets.biome(player, biome.getBiomeId(), budget);
        }
        if (objective instanceof DimensionObjective dimension) {
            return targets.dimension(player, dimension.getDimensionId(), budget);
        }
        if (objective instanceof CoordsObjective coords) {
            return targets.coords(player, coords.getTargetPos(), coords.getRadius(), budget);
        }
        if (objective instanceof TalkToObjective talk) {
            return targets.npc(player, talk.getNpcId(), budget);
        }
        if (objective instanceof DeliverObjective deliver) {
            return targets.npc(player, deliver.getNpcId(), budget);
        }
        if (objective instanceof EscortObjective escort) {
            return targets.escort(player, escort.getTargetPos(), escort.getRadius(),
                    escort.getDimension(), budget);
        }
        if (objective instanceof KillObjective kill) {
            return targets.kill(player, kill, budget);
        }
        return Optional.empty();
    }
}
//?}
