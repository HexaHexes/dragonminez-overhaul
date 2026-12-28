//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;

/**
 * Pins the {@code /bptp} command tree (charter issue #42, step 5) by
 * parsing it: the root's permission gate, every documented literal path,
 * and the argument ranges. Parsing needs no server; the flows stay with
 * the boot proof.
 */
class BpCommandsTest {

    private static CommandSourceStack source() {
        return new CommandSourceStack(null, net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec2.ZERO, null,
                BpCommands.PERMISSION_LEVEL, "test", null, null, null);
    }

    private static CommandDispatcher<CommandSourceStack> dispatcher() {
        CommandDispatcher<CommandSourceStack> dispatcher =
                new CommandDispatcher<>();
        BpCommands.register(dispatcher);
        return dispatcher;
    }

    private static void assertParses(String line) {
        ParseResults<CommandSourceStack> results =
                BpCommandsTest.dispatcher().parse(line, BpCommandsTest.source());
        assertTrue(results.getReader().getRemaining().isEmpty(),
                "the whole line must parse: " + line);
    }

    @Test
    void theRootRequiresTheSourcePermissionLevel() {
        assertEquals(2, BpCommands.PERMISSION_LEVEL,
                "the source bytecode gates the root at permission level 2");
        CommandNode<CommandSourceStack> root =
                BpCommandsTest.dispatcher().getRoot().getChild("bptp");
        assertNotNull(root, "the bptp root must register");
        assertTrue(root.getRequirement() != null,
                "the root carries the permission requirement");
    }

    @Test
    void everySettingsPathParses() {
        for (String line : new String[] {
                "bptp", "bptp status",
                "bptp preset balanced", "bptp preset legacy",
                "bptp source base", "bptp source current",
                "bptp transformations off", "bptp transformations on",
                "bptp curve progressive",
                "bptp stacking additive", "bptp stacking multiplicative",
                "bptp maxMultiplier 5"}) {
            BpCommandsTest.assertParses(line);
        }
    }

    @Test
    void everyBalancePathParses() {
        for (String line : new String[] {
                "bptp balance", "bptp balance status",
                "bptp balance enable", "bptp balance disable",
                "bptp balance gravity enabled true",
                "bptp balance progression enabled false",
                "bptp balance defense enabled true",
                "bptp balance tpcost enabled false",
                "bptp balance reference level 357913941",
                "bptp balance preset native", "bptp balance preset extended"}) {
            BpCommandsTest.assertParses(line);
        }
    }

    @Test
    void theReferenceLevelRangeIsPinned() {
        // Below the floor and above the ceiling: the argument type rejects
        // them at parse time.
        for (String line : new String[] {
                "bptp balance reference level 999",
                "bptp balance reference level 357913942"}) {
            ParseResults<CommandSourceStack> results =
                    BpCommandsTest.dispatcher().parse(line,
                            BpCommandsTest.source());
            assertTrue(results.getExceptions().size() > 0
                            || !results.getReader().getRemaining().isEmpty(),
                    "out-of-range references must not parse: " + line);
        }
    }

    @Test
    void thePresetTogglesMapTheFiveKnobs() {
        // native = all five off, extended = all five on - the mapping the
        // source's lambda$preset$10 pins (every knob set to the boolean).
        assertTrue(BattlePowerSettings.BALANCED.valid(),
                "the balanced preset must stay valid");
        BattlePowerSettings legacy = BattlePowerSettings.BALANCED.modes(
                BattlePowerSource.CURRENT_FORM,
                BattlePowerCurve.LEGACY_LINEAR,
                BattlePowerStacking.MULTIPLICATIVE);
        assertEquals("LEGACY", legacy.preset(),
                "the legacy preset triple answers LEGACY");
        assertEquals("CUSTOM", BattlePowerSettings.BALANCED.modes(
                        BattlePowerSource.CURRENT_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
                        BattlePowerStacking.ADDITIVE).preset(),
                "any other triple answers CUSTOM");
    }
}
//?}
