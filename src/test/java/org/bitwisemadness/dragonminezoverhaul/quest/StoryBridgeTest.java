//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Pins the story bridge's precedence and guard (issue #31): a present
 * story target leads when the switch prefers it and costs no quest
 * resolution, the quest plan shows when the tracker has no target or the
 * preference is off, and a disabled bridge or an absent DMZ Sparking
 * never reaches the reader - the loader guard answers first, so nothing
 * is read and nothing is logged. The reader is injected, so no mod
 * loader and no tracker are anywhere in sight.
 */
class StoryBridgeTest {

    private static final ObjectivePlan STORY = new ObjectivePlan(
            StoryBridge.STORY_QUEST_ID, 0, StoryBridge.STORY_KIND, "Story beat",
            budget -> Optional.empty(), target -> false);
    private static final ObjectivePlan QUEST = new ObjectivePlan("quest_1", 0,
            "STRUCTURE", "Quest step", budget -> Optional.empty(), target -> false);

    @Test
    void aStoryTargetWinsWhenTheSwitchPrefersIt() {
        AtomicInteger questReads = new AtomicInteger();
        Optional<ObjectivePlan> chosen = StoryBridge.choose(
                Optional.of(StoryBridgeTest.STORY),
                () -> {
                    questReads.incrementAndGet();
                    return Optional.of(StoryBridgeTest.QUEST);
                },
                true);
        assertSame(StoryBridgeTest.STORY, chosen.orElse(null),
                "the story target leads the marker");
        assertEquals(0, questReads.get(),
                "a winning story target costs no quest resolution");
    }

    @Test
    void theQuestPlanShowsWhenTheStoryTrackerHasNoTarget() {
        Optional<ObjectivePlan> chosen = StoryBridge.choose(Optional.empty(),
                () -> Optional.of(StoryBridgeTest.QUEST), true);
        assertSame(StoryBridgeTest.QUEST, chosen.orElse(null),
                "without a story target the tracked quest shows");
    }

    @Test
    void preferStoryOffKeepsTheQuestMarker() {
        Optional<ObjectivePlan> chosen = StoryBridge.choose(
                Optional.of(StoryBridgeTest.STORY),
                () -> Optional.of(StoryBridgeTest.QUEST), false);
        assertSame(StoryBridgeTest.QUEST, chosen.orElse(null),
                "with the preference off the quest marker always shows");
    }

    @Test
    void aDisabledBridgeReadsNothingAndTheQuestShows() {
        AtomicInteger reads = new AtomicInteger();
        Optional<ObjectivePlan> story = StoryBridge.read(false, () -> true, () -> {
            reads.incrementAndGet();
            return Optional.of(StoryBridgeTest.STORY);
        });
        assertTrue(story.isEmpty(), "a disabled bridge answers empty");
        assertEquals(0, reads.get(), "a disabled bridge never reaches the reader");

        Optional<ObjectivePlan> chosen = StoryBridge.choose(story,
                () -> Optional.of(StoryBridgeTest.QUEST), true);
        assertSame(StoryBridgeTest.QUEST, chosen.orElse(null),
                "the quest marker shows when the bridge is off");
    }

    @Test
    void anAbsentSparkingModIsNeverRead() {
        AtomicInteger reads = new AtomicInteger();
        Optional<String> story = StoryBridge.read(true, () -> false, () -> {
            reads.incrementAndGet();
            return Optional.of("story target");
        });
        assertTrue(story.isEmpty(), "an absent mod answers empty");
        assertEquals(0, reads.get(),
                "the loader guard answers before the tracker is touched");
    }

    @Test
    void anInstalledModHandsItsTargetThrough() {
        Optional<String> story = StoryBridge.read(true, () -> true,
                () -> Optional.of("story target"));
        assertEquals(Optional.of("story target"), story,
                "with the mod installed the guard passes the read through");
    }
}
//?}
