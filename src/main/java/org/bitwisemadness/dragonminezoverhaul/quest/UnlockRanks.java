//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.spacepod.SpacePodUnlockExpression;
import java.util.List;
import java.util.function.Function;

/**
 * Orders destinations by unlock progression (issue #30): a destination's
 * rank is the depth of the quest that unlocks it, composites take the
 * latest (and) or earliest (or) of their children, and everything without
 * a quest ranks with the always-open start of the line. Quest depths come
 * from the caller, so DragonMine Z's registry stays out of this table.
 */
public final class UnlockRanks {

    private UnlockRanks() {
    }

    /**
     * @param expression a destination's unlock rules, may be null
     * @param questDepth how deep a quest sits in the prerequisite graph;
     *     unknown quests should answer a large depth so their destinations
     *     rank after everything the pack defines
     * @return the destination's rank in unlock progression
     */
    public static int rank(SpacePodUnlockExpression expression,
            Function<String, Integer> questDepth) {
        if (expression instanceof SpacePodUnlockExpression.QuestCompleted quest) {
            return questDepth.apply(quest.questId());
        }
        if (expression instanceof SpacePodUnlockExpression.And and) {
            return extreme(and.children(), questDepth, true);
        }
        if (expression instanceof SpacePodUnlockExpression.Or or) {
            return extreme(or.children(), questDepth, false);
        }
        return 0;
    }

    /** The latest rank for an and, the earliest for an or. */
    private static int extreme(List<SpacePodUnlockExpression> children,
            Function<String, Integer> questDepth, boolean latest) {
        if (children == null || children.isEmpty()) {
            return 0;
        }
        int best = latest ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (SpacePodUnlockExpression child : children) {
            int rank = rank(child, questDepth);
            best = latest ? Math.max(best, rank) : Math.min(best, rank);
        }
        return best;
    }
}
//?}
