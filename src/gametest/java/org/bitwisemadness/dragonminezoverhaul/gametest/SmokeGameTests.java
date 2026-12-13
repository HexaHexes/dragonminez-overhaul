//? if neoforge {
/*package org.bitwisemadness.dragonminezoverhaul.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;

/^*
 * Smoke test: proves the mod loads and the GameTest harness runs.
 *
 * <p>Keep the {@code expectedTests} count in the node's build script in sync
 * with the number of {@code @GameTest} methods here, or the harness fails
 * the run.</p>
 ^/
@GameTestHolder(DragonMineZOverhaul.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SmokeGameTests {

    private SmokeGameTests() {
    }

    /^* The mod is loaded and the empty structure template resolves. ^/
    @GameTest(template = "empty")
    public static void mod_loads(GameTestHelper helper) {
        helper.succeed();
    }
}
*///?}
//? if forge {
package org.bitwisemadness.dragonminezoverhaul.gametest;

import com.dragonminez.common.init.MainAttributes;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.init.ModAttributes;

/**
 * Smoke test (forge variant): proves the mod loads and the GameTest harness
 * runs on the pack's loader, with DragonMine Z and its mandatory
 * dependencies on the classpath.
 *
 * <p>Keep the {@code expectedTests} count in {@code build.forge.gradle} in
 * sync with the number of {@code @GameTest} methods here, or the harness
 * fails the run.</p>
 */
@GameTestHolder(DragonMineZOverhaul.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SmokeGameTests {

    private SmokeGameTests() {
    }

    /** The mod is loaded and the empty structure template resolves. */
    @GameTest(template = "empty")
    public static void mod_loads(GameTestHelper helper) {
        helper.succeed();
    }

    /**
     * Resource storage rounds to the configured step (stock quarter parity).
     *
     * <p>12.34 rounds to 12.25 at the default step of 0.25 - identical to
     * DragonMineZ stock - which only holds if the precision mixin applied
     * and the config registered. The {@code require = 1} mixin config turns
     * a bad target into a failed boot rather than a silent pass.</p>
     *
     * <p>Uses {@code makeMockPlayer()} (a plain player, never placed in the
     * level): the in-level variant runs {@code placeNewPlayer}, whose login
     * event makes DragonMineZ send sync packets into the mock connection's
     * null netty channel.</p>
     */
    @GameTest(template = "empty")
    public static void resource_precision(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        AttributeInstance maxEnergy = player.getAttribute(MainAttributes.MAX_ENERGY.get());
        if (maxEnergy == null || maxEnergy.getValue() < 12.25D) {
            throw new IllegalStateException(
                    "MAX_ENERGY attribute missing or below 12.25 - precision check impossible");
        }
        data.getResources().setCurrentEnergy(12.34F);
        float stored = data.getResources().getCurrentEnergy();
        if (Math.abs(stored - 12.25F) > 1.0E-4F) {
            throw new IllegalStateException(
                    "expected 12.25 at the stock quarter step, got " + stored);
        }
        helper.succeed();
    }

    /**
     * This mod's attributes are registered on players: the spiritual row
     * (default 0) and the ki multipliers (default 1.0), added through
     * forge's attribute-modification event at mod load.
     */
    @GameTest(template = "empty")
    public static void attribute_registration(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        AttributeInstance spiritual = player.getAttribute(ModAttributes.SPIRITUAL.get());
        AttributeInstance density = player.getAttribute(ModAttributes.KI_DENSITY.get());
        AttributeInstance purity = player.getAttribute(ModAttributes.KI_PURITY.get());
        if (spiritual == null || density == null || purity == null) {
            throw new IllegalStateException("spiritual/ki density/purity attributes"
                    + " must be present on players");
        }
        if (spiritual.getValue() != 0.0D || density.getValue() != 1.0D
                || purity.getValue() != 1.0D) {
            throw new IllegalStateException("attribute defaults must be 0/1/1, got "
                    + spiritual.getValue() + "/" + density.getValue() + "/"
                    + purity.getValue());
        }
        helper.succeed();
    }


}
//?}
