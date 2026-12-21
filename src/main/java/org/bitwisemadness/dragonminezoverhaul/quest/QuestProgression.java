//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.quest.Quest;
import com.dragonminez.common.quest.QuestPrerequisites;
import com.dragonminez.common.quest.QuestPrerequisites.Condition;
import com.dragonminez.common.quest.QuestPrerequisites.ConditionType;
import com.dragonminez.common.quest.QuestPrerequisites.Operator;
import com.dragonminez.common.quest.QuestRegistry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * How deep a quest sits in DragonMine Z's prerequisite graph (issue #30):
 * one past the deepest quest it demands, walked through the registry's
 * own live quest data. Saga references resolve to the same string ids the
 * pod unlock rules use, and quests the pack does not define answer
 * {@link #UNKNOWN_QUEST_DEPTH} so their destinations rank after
 * everything the pack ships.
 */
public final class QuestProgression {

    /** The rank answered for a quest the pack does not define. */
    public static final int UNKNOWN_QUEST_DEPTH = Integer.MAX_VALUE / 2;

    private QuestProgression() {
    }

    /**
     * @param questId the quest's string id
     * @return its depth in the prerequisite graph; 0 for a root, the
     *     unknown depth for an id the registry does not carry
     */
    public static int depth(String questId) {
        if (questId == null || questId.isBlank()) {
            return 0;
        }
        return depth(questId, new HashMap<>(), new HashSet<>());
    }

    private static int depth(String questId, Map<String, Integer> memo,
            Set<String> visiting) {
        Integer known = memo.get(questId);
        if (known != null) {
            return known;
        }
        if (!visiting.add(questId)) {
            return 0;
        }
        Quest quest = QuestRegistry.getQuest(questId);
        Integer demanded = quest == null ? null : demand(quest.getPrerequisites(),
                memo, visiting);
        int result = quest == null ? UNKNOWN_QUEST_DEPTH
                : (demanded == null ? 0 : demanded + 1);
        visiting.remove(questId);
        memo.put(questId, result);
        return result;
    }

    /**
     * The deepest quest one prerequisite level demands, one step past a
     * nested group; null when the level demands no quest at all.
     */
    private static Integer demand(QuestPrerequisites level,
            Map<String, Integer> memo, Set<String> visiting) {
        if (level == null || level.conditions() == null
                || level.conditions().isEmpty()) {
            return null;
        }
        boolean latest = level.operator() != Operator.OR;
        Integer best = null;
        for (Condition condition : level.conditions()) {
            Integer candidate = null;
            if (condition.isNestedGroup()) {
                Integer nested = demand(condition.getNested(), memo, visiting);
                candidate = nested == null ? null : nested + 1;
            } else {
                String reference = questReference(condition);
                if (reference != null) {
                    candidate = depth(reference, memo, visiting);
                }
            }
            if (candidate == null) {
                continue;
            }
            best = best == null ? candidate
                    : (latest ? Math.max(best, candidate)
                            : Math.min(best, candidate));
        }
        return best;
    }

    /** The quest a condition points at, or null when it points at none. */
    private static String questReference(Condition condition) {
        if (condition.getType() == ConditionType.QUEST) {
            return condition.getRequiredQuestId();
        }
        if (condition.getType() == ConditionType.SAGA_QUEST) {
            String saga = condition.getSagaId();
            Integer index = condition.getQuestId();
            return saga == null || index == null ? null : saga + ":" + index;
        }
        return null;
    }
}
//?}
