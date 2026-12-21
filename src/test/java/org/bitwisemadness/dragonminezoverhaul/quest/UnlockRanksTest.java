//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.dragonminez.common.spacepod.SpacePodUnlockExpression;
import com.google.gson.JsonParser;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Pins the unlock-progression rank (issue #30): a quest rule ranks by the
 * depth of its quest, an and takes the latest of its children while an
 * or takes the earliest, everything without a quest ranks with the start
 * of the line, and an id the pack does not define ranks after everything
 * it does. The quest depths are injected, so DragonMine Z's registry is
 * not involved.
 */
class UnlockRanksTest {

    private static SpacePodUnlockExpression rules(String json) {
        return SpacePodUnlockExpression.fromJson(JsonParser.parseString(json));
    }

    private static Function<String, Integer> depths(Integer... byOrder) {
        return questId -> {
            for (int index = 0; index < byOrder.length; index++) {
                if (questId.equals("q" + index)) {
                    return byOrder[index];
                }
            }
            return QuestProgression.UNKNOWN_QUEST_DEPTH;
        };
    }

    @Test
    void aQuestRuleRanksByTheDepthOfItsQuest() {
        assertEquals(7, UnlockRanks.rank(
                UnlockRanksTest.rules("{\"quest\":\"q0\"}"),
                UnlockRanksTest.depths(7)),
                "the destination unlocks where its quest sits");
    }

    @Test
    void anAndTakesTheLatestOfItsChildren() {
        assertEquals(9, UnlockRanks.rank(
                UnlockRanksTest.rules(
                        "{\"and\":[{\"quest\":\"q0\"},{\"quest\":\"q1\"}]}"),
                UnlockRanksTest.depths(2, 9)),
                "both quests are required, so the deeper one sets the rank");
    }

    @Test
    void anOrTakesTheEarliestOfItsChildren() {
        assertEquals(2, UnlockRanks.rank(
                UnlockRanksTest.rules(
                        "{\"or\":[{\"quest\":\"q0\"},{\"quest\":\"q1\"}]}"),
                UnlockRanksTest.depths(2, 9)),
                "either quest opens the destination, so the shallower one sets the rank");
    }

    @Test
    void rulesWithoutAQuestRankWithTheStartOfTheLine() {
        assertEquals(0, UnlockRanks.rank(
                UnlockRanksTest.rules("\"ALWAYS\""), UnlockRanksTest.depths(4)),
                "an always-open destination starts the line");
        assertEquals(0, UnlockRanks.rank(
                UnlockRanksTest.rules("{\"level\":10}"), UnlockRanksTest.depths(4)),
                "a level gate carries no quest progression");
        assertEquals(0, UnlockRanks.rank(
                UnlockRanksTest.rules("{\"not\":{\"quest\":\"q0\"}}"),
                UnlockRanksTest.depths(4)),
                "a negation opens before the quest it names");
        assertEquals(0, UnlockRanks.rank(null, UnlockRanksTest.depths(4)),
                "missing rules read as always open");
    }

    @Test
    void anUnknownQuestRanksAfterEverythingThePackDefines() {
        assertEquals(QuestProgression.UNKNOWN_QUEST_DEPTH,
                UnlockRanks.rank(
                        UnlockRanksTest.rules("{\"quest\":\"q0\"}"),
                        UnlockRanksTest.depths(QuestProgression.UNKNOWN_QUEST_DEPTH)),
                "an id the pack does not carry sorts its destination last");
    }

    @Test
    void aRegistryWithoutTheQuestAnswersTheUnknownDepth() {
        assertEquals(QuestProgression.UNKNOWN_QUEST_DEPTH,
                QuestProgression.depth("overhaul_missing_quest"),
                "an id the registry does not carry ranks after everything known");
        assertEquals(0, QuestProgression.depth(null), "no id means no depth");
        assertEquals(0, QuestProgression.depth("  "), "a blank id means no depth");
    }
}
//?}
