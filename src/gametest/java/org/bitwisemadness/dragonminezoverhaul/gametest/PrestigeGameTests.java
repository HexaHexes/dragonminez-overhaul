//? if forge {
package org.bitwisemadness.dragonminezoverhaul.gametest;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeDataAccess;
import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeSystem;
import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;

/**
 * Prestige's two runtime contracts (issue #1 WP5): the counters ride
 * DragonMineZ's own save/load round-trip - including the partial-tag
 * guard that keeps a sparse sync from zeroing them - and the TP award
 * fold scales a real gain by the prestige multiplier, composed on top of
 * whatever the battle-power and reflow layers already folded in.
 *
 * <p>Keep the {@code expectedTests} count in the node's build script in
 * sync with the number of {@code @GameTest} methods here, or the harness
 * fails the run.</p>
 */
@GameTestHolder(DragonMineZOverhaul.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PrestigeGameTests {

    private PrestigeGameTests() {
    }

    private static StatsData dataOf(Player player) {
        return player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException(
                        "StatsData capability missing"));
    }

    /**
     * The prestige count and eligibility survive DragonMineZ's own
     * save/load, and a tag without our keys never overwrites them.
     */
    @GameTest(template = "empty")
    public static void prestige_persists_through_save_load(
            GameTestHelper helper) throws ClassNotFoundException {
        Player player = helper.makeMockPlayer();
        StatsData data = PrestigeGameTests.dataOf(player);
        PrestigeDataAccess access = (PrestigeDataAccess) data;

        access.overhaul$setPrestigeCount(3);
        boolean expectedEligible =
                PrestigeSystem.canPrestigeAuthoritative(data);
        CompoundTag tag = data.save();
        if (tag.getInt("DmzRevampPrestigeCount") != 3) {
            throw new AssertionError(
                    "save must write the prestige count, wrote "
                            + tag.getInt("DmzRevampPrestigeCount"));
        }

        access.overhaul$setPrestigeCount(0);
        data.load(tag);
        if (access.overhaul$getPrestigeCount() != 3) {
            throw new AssertionError(
                    "load must restore the prestige count, restored "
                            + access.overhaul$getPrestigeCount());
        }
        if (access.overhaul$isPrestigeEligibilityKnown()
                && access.overhaul$isPrestigeEligible()
                        != expectedEligible) {
            throw new AssertionError(
                    "eligibility must round-trip the level rule answer");
        }

        // A partial sync tag (ProgressionSyncS2C's shape) changes nothing.
        CompoundTag partial = new CompoundTag();
        partial.putInt("SomeOtherKey", 7);
        data.load(partial);
        if (access.overhaul$getPrestigeCount() != 3) {
            throw new AssertionError(
                    "a tag without our keys must leave the count alone");
        }

        // A wrong-typed value under our key is ignored, not coerced.
        CompoundTag wrongType = new CompoundTag();
        wrongType.putString("DmzRevampPrestigeCount", "not-a-number");
        data.load(wrongType);
        if (access.overhaul$getPrestigeCount() != 3) {
            throw new AssertionError(
                    "a non-numeric value under our key must be ignored");
        }
        helper.succeed();
    }

    /**
     * The award fold scales a real gain: with one prestige at the
     * default knob the same input awards exactly twice as much, on top
     * of whatever the battle-power and reflow layers folded in first
     * (both neutral for this fixture, so the ratio is exact).
     */
    @GameTest(template = "empty")
    public static void prestige_scales_real_tp_awards(
            GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = PrestigeGameTests.dataOf(player);
        PrestigeDataAccess access = (PrestigeDataAccess) data;

        access.overhaul$setPrestigeCount(0);
        int baseline = data.calculateTPGain(100, TpSource.TRAVEL);
        if (baseline <= 0) {
            throw new AssertionError(
                    "the fixture must award a positive baseline, got "
                            + baseline);
        }

        access.overhaul$setPrestigeCount(1);
        int scaled = data.calculateTPGain(100, TpSource.TRAVEL);
        int expected = PrestigeSystem.foldAward(baseline, 2.0D);
        if (Math.abs(scaled - expected) > 1) {
            throw new AssertionError(
                    "one prestige at the default knob must double the "
                            + "award (allowing the d2i truncation): baseline "
                            + baseline + ", scaled " + scaled + ", expected "
                            + expected);
        }

        access.overhaul$setPrestigeCount(0);
        helper.succeed();
    }
}
//?}
