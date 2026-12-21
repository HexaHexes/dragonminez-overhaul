//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.yami.dmzsparking.story.StoryTracker;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The DMZ Sparking story-target bridge (charter issue #28 step 3, issue
 * #31): when the story tracker carries a target for this player, that
 * target leads the marker; otherwise the tracked quest does. Sparking's
 * tracker is server data with a public API, so this reads it directly -
 * no reflection anywhere - and the loader guard answers before the
 * tracker class is ever touched, keeping the bridge byte-quiet when the
 * mod is absent.
 */
public final class StoryBridge {

    /** The marker kind a story target syncs under, for client styling. */
    static final String STORY_KIND = "STORY";

    /** The quest id a story plan caches under; no quest owns this id. */
    static final String STORY_QUEST_ID = "overhaul_story_target";

    private StoryBridge() {
    }

    /**
     * Reads through the loader guard: nothing is read - no class, no
     * lookup, no log line - unless the bridge is on and DMZ Sparking is
     * installed.
     *
     * @param enabled storyBridge.enabled
     * @param installed whether dmzsparking is on the loader list
     * @param reader the guarded read itself
     * @param <T> what the reader answers
     * @return the reader's answer, empty when the guard holds
     */
    public static <T> Optional<T> read(boolean enabled, BooleanSupplier installed,
            Supplier<Optional<T>> reader) {
        if (!enabled || !installed.getAsBoolean()) {
            return Optional.empty();
        }
        return reader.get();
    }

    /**
     * The plan to sync: the story plan when the story wins, the quest
     * plan otherwise - consulted lazily, so a winning story target costs
     * no quest resolution at all.
     *
     * @param story the story-backed plan, present when the tracker has one
     * @param quest supplies the quest-backed plan when it should show
     * @param preferStory storyBridge.preferStoryOverQuest
     * @return the plan to sync
     */
    public static Optional<ObjectivePlan> choose(Optional<ObjectivePlan> story,
            Supplier<Optional<ObjectivePlan>> quest, boolean preferStory) {
        if (preferStory && story.isPresent()) {
            return story;
        }
        return quest.get();
    }

    /**
     * The marker plan for Sparking's current story target, or empty when
     * the tracker has none for this player. The anchor is the target's
     * own position, so the marker and the route guide both follow it.
     *
     * @param player the tracked player
     * @return the story-backed plan, empty when no target is present
     */
    public static Optional<ObjectivePlan> plan(ServerPlayer player) {
        try {
            StoryTracker.Target target = StoryTracker.current(player);
            if (target == null) {
                return Optional.empty();
            }
            ResourceLocation dimension = target.dimension();
            Vec3 position = target.pos();
            if (dimension == null || position == null) {
                return Optional.empty();
            }
            BlockPos anchor = BlockPos.containing(position.x, position.y, position.z);
            MarkerTarget marker = new MarkerTarget(dimension, anchor);
            String label = label(target);
            return Optional.of(new ObjectivePlan(STORY_QUEST_ID, 0, STORY_KIND,
                    label.isBlank() ? STORY_KIND : label,
                    budget -> Optional.of(marker),
                    found -> ObjectivePlan.withinArrivalRadius(player, found)));
        } catch (RuntimeException | LinkageError broken) {
            return Optional.empty();
        }
    }

    /** The story target's display name, falling back to its place. */
    private static String label(StoryTracker.Target target) {
        String name = text(target.name());
        return name.isBlank() ? text(target.place()) : name;
    }

    private static String text(Component component) {
        return component == null ? "" : component.getString();
    }
}
//?}
