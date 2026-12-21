//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.quest.Quest;
import com.dragonminez.common.quest.Quest.QuestType;
import com.dragonminez.common.quest.QuestObjective;
import com.dragonminez.common.quest.objectives.CoordsObjective;
import com.dragonminez.common.quest.objectives.KillObjective;
import com.dragonminez.common.quest.objectives.StructureObjective;
import com.dragonminez.common.quest.objectives.TalkToObjective;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Pins the plan builder (issue #29): the current objective is DragonMine
 * Z's own first-uncompleted rule with the turn-in talk skipped, location
 * kinds always resolve while the kill anchor waits behind
 * {@code showNonLocationObjectives}, and a plan always carries a usable
 * label. Quest and quest data are synthetic, so no loader and no registry
 * are anywhere in sight.
 */
class ObjectivePlanTest {

    private static final String QUEST_ID = "overhaul_test_quest";

    private static Quest quest(String turnIn, List<QuestObjective> objectives) {
        return new Quest(1, QUEST_ID, QuestType.SIDEQUEST, "A title", "A description",
                null, false, false, objectives, null, null, null, null, turnIn);
    }

    private static Optional<ObjectivePlan> of(QuestObjective objective,
            boolean showNonLocation) {
        return ObjectivePlan.of(QUEST_ID, 0, objective, showNonLocation,
                budget -> Optional.empty(), target -> false);
    }

    @Test
    void theCurrentObjectiveIsTheFirstOneNotCompletedYet() {
        PlayerQuestData data = new PlayerQuestData();
        Quest quest = ObjectivePlanTest.quest("master_goku", List.of(
                new StructureObjective("minecraft:village_plains"),
                new TalkToObjective("master_goku"),
                new CoordsObjective(new BlockPos(4, 64, 8), 3)));
        assertEquals(0, ObjectivePlan.currentIndex(data, QUEST_ID, quest),
                "fresh progress starts at the first objective");

        data.setObjectiveProgress(QUEST_ID, 0, 1);
        assertEquals(2, ObjectivePlan.currentIndex(data, QUEST_ID, quest),
                "the turn-in talk is skipped even while uncompleted");

        data.setObjectiveProgress(QUEST_ID, 2, 1);
        assertEquals(-1, ObjectivePlan.currentIndex(data, QUEST_ID, quest),
                "a finished quest has no current objective");
    }

    @Test
    void aTalkOnlyCountsAsTurnInWhenTheQuestHandsInThere() {
        PlayerQuestData data = new PlayerQuestData();
        Quest quest = ObjectivePlanTest.quest("master_goku", List.of(
                new StructureObjective("minecraft:village_plains"),
                new TalkToObjective("someone_else")));
        data.setObjectiveProgress(QUEST_ID, 0, 1);
        assertEquals(1, ObjectivePlan.currentIndex(data, QUEST_ID, quest),
                "a talk to another npc is a normal objective");

        Quest withoutTurnIn = ObjectivePlanTest.quest("", List.of(
                new StructureObjective("minecraft:village_plains"),
                new TalkToObjective("master_goku")));
        assertEquals(1, ObjectivePlan.currentIndex(data, QUEST_ID, withoutTurnIn),
                "with no turn-in npc every talk is a normal objective");
    }

    @Test
    void noQuestStateAnswersNoCurrentObjective() {
        Quest quest = ObjectivePlanTest.quest(null, List.of(
                new StructureObjective("minecraft:village_plains")));
        assertEquals(-1, ObjectivePlan.currentIndex(null, QUEST_ID, quest),
                "no player data means no objective");
        assertEquals(-1, ObjectivePlan.currentIndex(new PlayerQuestData(), null, quest),
                "no tracked quest means no objective");
        assertEquals(-1, ObjectivePlan.currentIndex(new PlayerQuestData(), QUEST_ID, null),
                "no quest means no objective");
    }

    @Test
    void aLocationObjectiveAlwaysResolves() {
        Optional<ObjectivePlan> plan = ObjectivePlanTest.of(
                new StructureObjective("minecraft:village_plains"), false);
        assertTrue(plan.isPresent(), "location kinds resolve without a switch");
        assertEquals("STRUCTURE", plan.get().kind(), "the plan carries the kind");
        assertEquals(QUEST_ID, plan.get().questId(), "the plan carries the quest id");
        assertFalse(plan.get().label().isBlank(), "the label never comes back blank");
    }

    @Test
    void aKillAnchorWaitsBehindTheNonLocationSwitch() {
        KillObjective kill = new KillObjective("minecraft:zombie", 3, 20.0D, 2.0D,
                2.0D, null, null, 0, 0, false, null, null, null, null, null, null, null);
        assertTrue(ObjectivePlanTest.of(kill, false).isEmpty(),
                "without the switch the kill kind carries no marker");
        Optional<ObjectivePlan> plan = ObjectivePlanTest.of(kill, true);
        assertTrue(plan.isPresent(), "with the switch the kill kind resolves");
        assertEquals("KILL", plan.get().kind(), "the plan carries the kind");
    }

    @Test
    void everyLocationKindResolvesRegardlessOfTheSwitch() {
        List<QuestObjective> locationKinds = List.of(
                new StructureObjective("minecraft:village_plains"),
                new TalkToObjective("master_goku"),
                new CoordsObjective(new BlockPos(4, 64, 8), 3));
        for (QuestObjective objective : locationKinds) {
            assertTrue(ObjectivePlanTest.of(objective, false).isPresent(),
                    objective.getTypeKey() + " resolves without the switch");
        }
    }

    @Test
    void aPlanWithoutAnObjectiveCarriesNothing() {
        assertTrue(ObjectivePlan.of(QUEST_ID, 0, null, true,
                budget -> Optional.empty(), target -> false).isEmpty(),
                "no objective means no plan");
        assertTrue(ObjectivePlan.of(null, 0, new StructureObjective("minecraft:village_plains"),
                true, budget -> Optional.empty(), target -> false).isEmpty(),
                "no quest id means no plan");
        assertTrue(ObjectivePlan.of(QUEST_ID, 0, new StructureObjective("minecraft:village_plains"),
                true, null, target -> false).isEmpty(), "no search means no plan");
        assertTrue(ObjectivePlan.of(QUEST_ID, 0, new StructureObjective("minecraft:village_plains"),
                true, budget -> Optional.empty(), null).isEmpty(), "no arrival means no plan");
    }
}
//?}
