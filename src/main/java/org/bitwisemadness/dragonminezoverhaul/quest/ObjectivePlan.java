//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.quest.Quest;
import com.dragonminez.common.quest.QuestLocationHelper;
import com.dragonminez.common.quest.QuestObjective;
import com.dragonminez.common.quest.QuestRegistry;
import com.dragonminez.common.quest.QuestService;
import com.dragonminez.common.quest.QuestTextFormatter;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * What one refresh syncs for a player (issue #29): the tracked quest's
 * current objective as pure data, plus the two operations that genuinely
 * need a live player - the target search and the arrival verdict - bound
 * to them when the plan is built. The service therefore never touches
 * DragonMine Z's state itself, which keeps cache, budget and send-on-change
 * testable against synthetic quest data.
 *
 * <p>The current objective follows DragonMine Z's own rule (the first one
 * that is not completed yet), and a kind that carries no location only
 * resolves behind {@code showNonLocationObjectives}.</p>
 *
 * @param questId the tracked quest's id
 * @param objectiveIndex the current objective's position in the quest
 * @param kind the objective's type key, carried so the client can style
 * @param label the display line the objective resolves to
 * @param search the bound target lookup
 * @param arrived the bound arrival verdict
 */
public record ObjectivePlan(String questId, int objectiveIndex, String kind, String label,
                            Search search, Arrival arrived) {

    /** The refresh's target lookup, bound to the player it was built for. */
    @FunctionalInterface
    public interface Search {

        /**
         * @param budget this refresh's work slice
         * @return the current best answer, empty when there is none yet
         */
        Optional<MarkerTarget> find(SearchBudget budget);
    }

    /** The refresh's arrival verdict, bound to the same player. */
    @FunctionalInterface
    public interface Arrival {

        /**
         * @param target the anchor the marker points at
         * @return true when the player is there and the marker should hide
         */
        boolean reached(MarkerTarget target);
    }

    /**
     * The quest's current objective for one player: the first objective
     * DragonMine Z has not seen completed yet, skipping the turn-in talk
     * that only fires when the quest is ready to hand in.
     *
     * @param data the player's quest state
     * @param questId the tracked quest's id
     * @param quest the tracked quest
     * @return the current index, or -1 when every objective is complete
     */
    public static int currentIndex(PlayerQuestData data, String questId, Quest quest) {
        if (data == null || questId == null || quest == null) {
            return -1;
        }
        List<QuestObjective> objectives = quest.getObjectives();
        for (int index = 0; index < objectives.size(); index++) {
            QuestObjective objective = objectives.get(index);
            if (QuestService.isTurnInTalk(quest, objective)) {
                continue;
            }
            if (data.getObjectiveProgress(questId, index)
                    < quest.getObjectiveRequired(data, questId, index)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * The plan for one objective, or empty when the kind carries no marker
     * for this configuration.
     *
     * @param questId the tracked quest's id
     * @param objectiveIndex the objective's position in the quest
     * @param objective the objective itself
     * @param showNonLocation whether location-less anchors are wanted
     * @param search the bound target lookup
     * @param arrived the bound arrival verdict
     * @return the plan, or empty when the kind resolves to no marker
     */
    public static Optional<ObjectivePlan> of(String questId, int objectiveIndex,
            QuestObjective objective, boolean showNonLocation, Search search, Arrival arrived) {
        if (questId == null || objective == null || search == null || arrived == null) {
            return Optional.empty();
        }
        String kind = objective.getTypeKey();
        boolean resolves = ObjectiveKinds.alwaysResolves(kind)
                || (showNonLocation && ObjectiveKinds.resolvesWhenNonLocationShown(kind));
        if (!resolves) {
            return Optional.empty();
        }
        return Optional.of(new ObjectivePlan(questId, objectiveIndex, kind,
                label(objective), search, arrived));
    }

    /**
     * The plan for the tracked player, reading DragonMine Z's own quest
     * state and binding the lookup and the arrival verdict to them.
     *
     * @param player the tracked player
     * @param targets the per-kind lookups to resolve through
     * @param showNonLocation whether location-less anchors are wanted
     * @return the plan, or empty when nothing is tracked or resolvable
     */
    public static Optional<ObjectivePlan> forPlayer(ServerPlayer player,
            ObjectiveTargets targets, boolean showNonLocation) {
        if (player == null || targets == null) {
            return Optional.empty();
        }
        StatsData stats = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElse(null);
        if (stats == null) {
            return Optional.empty();
        }
        PlayerQuestData data = stats.getPlayerQuestData();
        String questId = data == null ? null : data.getTrackedQuestId();
        if (questId == null || questId.isBlank()) {
            return Optional.empty();
        }
        Quest quest = QuestRegistry.getQuest(questId);
        if (quest == null) {
            return Optional.empty();
        }
        int index = currentIndex(data, questId, quest);
        if (index < 0 || index >= quest.getObjectives().size()) {
            return Optional.empty();
        }
        QuestObjective objective = quest.getObjectives().get(index);
        Search search = budget -> ObjectiveDispatch.resolve(targets, player, objective, budget);
        Arrival arrived = target -> arrival(player, objective, target);
        return of(questId, index, objective, showNonLocation, search, arrived);
    }

    /**
     * DragonMine Z's own verdict for a location objective, and the
     * configured arrival radius for every other kind.
     *
     * @param player the tracked player
     * @param objective the current objective
     * @param target the anchor the marker points at
     * @return true when the player has arrived
     */
    private static boolean arrival(ServerPlayer player, QuestObjective objective,
            MarkerTarget target) {
        if (player == null || target == null) {
            return false;
        }
        if (QuestLocationHelper.isLocationObjective(objective)) {
            return QuestLocationHelper.isLocationConditionMet(player, objective);
        }
        return withinArrivalRadius(player, target);
    }

    /**
     * Same dimension and inside the configured arrival radius - the
     * verdict for anchors that are not DragonMine Z location objectives,
     * shared with the story-target bridge.
     *
     * @param player the tracked player
     * @param target the anchor the marker points at
     * @return true when the player stands at the anchor
     */
    static boolean withinArrivalRadius(ServerPlayer player, MarkerTarget target) {
        if (player == null || target == null) {
            return false;
        }
        if (!player.level().dimension().location().equals(target.dimension())) {
            return false;
        }
        double dx = player.getX() - target.pos().getX();
        double dy = player.getY() - target.pos().getY();
        double dz = player.getZ() - target.pos().getZ();
        double radius = OverhaulConfig.markersArrivalRadiusM();
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /**
     * The objective's display line from DragonMine Z's own formatter,
     * degrading to its kind so the sync always carries a usable label.
     *
     * @param objective the objective
     * @return a non-blank label
     */
    private static String label(QuestObjective objective) {
        String text = describedLabel(objective);
        return text.isBlank() ? objective.getTypeKey() : text;
    }

    /** DMZ's formatter for the objective, or an empty line when it fails. */
    private static String describedLabel(QuestObjective objective) {
        try {
            Component described = QuestTextFormatter.describeObjective(objective);
            return described == null ? "" : described.getString();
        } catch (RuntimeException | LinkageError broken) {
            return "";
        }
    }
}
//?}
