//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;

/**
 * Pins the objective-to-seam dispatch (issue #29): every DragonMine Z
 * objective kind resolves through the lookup that owns it, carrying the
 * values the objective itself holds, and a kind with no anchor answers
 * empty. The targets are a recording fake, so the table is pure and no
 * world is anywhere in sight.
 */
class ObjectiveDispatchTest {

    private static final MarkerTarget TARGET = new MarkerTarget(
            new ResourceLocation("minecraft:overworld"), new BlockPos(1, 2, 3));

    /** Records which lookup was called, with which values, and answers. */
    private static final class RecordingTargets implements ObjectiveTargets {

        private String call;
        private String text;
        private BlockPos pos;
        private int radius;
        private KillObjective kill;

        @Override
        public Optional<MarkerTarget> structure(ServerPlayer player, String structureId,
                SearchBudget budget) {
            call = "structure";
            text = structureId;
            return Optional.of(TARGET);
        }

        @Override
        public Optional<MarkerTarget> biome(ServerPlayer player, String biomeId,
                SearchBudget budget) {
            call = "biome";
            text = biomeId;
            return Optional.of(TARGET);
        }

        @Override
        public Optional<MarkerTarget> dimension(ServerPlayer player, String dimensionId,
                SearchBudget budget) {
            call = "dimension";
            text = dimensionId;
            return Optional.of(TARGET);
        }

        @Override
        public Optional<MarkerTarget> coords(ServerPlayer player, BlockPos targetPos,
                int targetRadius, SearchBudget budget) {
            call = "coords";
            pos = targetPos;
            radius = targetRadius;
            return Optional.of(TARGET);
        }

        @Override
        public Optional<MarkerTarget> npc(ServerPlayer player, String npcId,
                SearchBudget budget) {
            call = "npc";
            text = npcId;
            return Optional.of(TARGET);
        }

        @Override
        public Optional<MarkerTarget> escort(ServerPlayer player, BlockPos targetPos,
                int targetRadius, String dimensionId, SearchBudget budget) {
            call = "escort";
            pos = targetPos;
            radius = targetRadius;
            text = dimensionId;
            return Optional.of(TARGET);
        }

        @Override
        public Optional<MarkerTarget> kill(ServerPlayer player, KillObjective objective,
                SearchBudget budget) {
            call = "kill";
            kill = objective;
            return Optional.of(TARGET);
        }
    }

    private static RecordingTargets resolve(QuestObjective objective) {
        RecordingTargets targets = new RecordingTargets();
        assertEquals(Optional.of(TARGET), ObjectiveDispatch.resolve(targets, null, objective,
                SearchBudget.ticks(4)), "the lookup's answer flows through");
        return targets;
    }

    @Test
    void aStructureObjectiveResolvesThroughTheStructureLookup() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new StructureObjective("minecraft:village_plains"));
        assertEquals("structure", targets.call, "the structure lookup owns it");
        assertEquals("minecraft:village_plains", targets.text,
                "the objective's structure id is carried");
    }

    @Test
    void aBiomeObjectiveResolvesThroughTheBiomeLookup() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new BiomeObjective("#minecraft:is_jungle"));
        assertEquals("biome", targets.call, "the biome lookup owns it");
        assertEquals("#minecraft:is_jungle", targets.text,
                "the objective's biome id or tag is carried");
    }

    @Test
    void aDimensionObjectiveResolvesThroughTheDimensionLookup() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new DimensionObjective("minecraft:the_nether"));
        assertEquals("dimension", targets.call, "the dimension lookup owns it");
        assertEquals("minecraft:the_nether", targets.text,
                "the objective's dimension id is carried");
    }

    @Test
    void aCoordsObjectiveWrapsItsOwnPositionAndRadius() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new CoordsObjective(new BlockPos(10, 64, -20), 5));
        assertEquals("coords", targets.call, "the coords wrap owns it");
        assertEquals(new BlockPos(10, 64, -20), targets.pos,
                "the objective's position is carried");
        assertEquals(5, targets.radius, "the objective's radius is carried");
    }

    @Test
    void aTalkToObjectiveResolvesThroughTheNpcLookup() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new TalkToObjective("master_goku"));
        assertEquals("npc", targets.call, "the npc lookup owns it");
        assertEquals("master_goku", targets.text, "the objective's npc id is carried");
    }

    @Test
    void aDeliverObjectiveResolvesThroughTheNpcLookup() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new DeliverObjective(null, "minecraft:dirt", 1, "master_roshi"));
        assertEquals("npc", targets.call, "a delivery points at its npc");
        assertEquals("master_roshi", targets.text, "the objective's npc id is carried");
    }

    @Test
    void anEscortObjectiveCarriesItsDestinationAndDimension() {
        RecordingTargets targets = ObjectiveDispatchTest.resolve(
                new EscortObjective("minecraft:villager", new BlockPos(7, 70, 9), 12,
                        40.0D, "minecraft:the_end"));
        assertEquals("escort", targets.call, "the escort wrap owns it");
        assertEquals(new BlockPos(7, 70, 9), targets.pos, "the destination is carried");
        assertEquals(12, targets.radius, "the escort's radius is carried");
        assertEquals("minecraft:the_end", targets.text, "the escort's dimension is carried");
    }

    @Test
    void aKillObjectiveHandsDmzsOwnMatcherToTheEntityLookup() {
        KillObjective objective = new KillObjective("minecraft:zombie", 3, 20.0D, 2.0D,
                2.0D, null, null, 0, 0, false, null, null, null, null, null, null, null);
        RecordingTargets targets = ObjectiveDispatchTest.resolve(objective);
        assertEquals("kill", targets.call, "the entity lookup owns it");
        assertSame(objective, targets.kill, "DMZ's own matcher is handed over");
    }

    @Test
    void anObjectiveWithNoAnchorCarriesNothing() {
        RecordingTargets targets = new RecordingTargets();
        assertTrue(ObjectiveDispatch.resolve(targets, null, null, SearchBudget.ticks(4))
                .isEmpty(), "no objective means no anchor");
        assertNull(targets.call, "no lookup is touched");
    }
}
//?}
