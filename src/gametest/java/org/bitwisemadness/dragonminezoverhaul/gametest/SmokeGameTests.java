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
import com.dragonminez.common.init.MainEffects;
import com.dragonminez.common.init.EntityAttributes;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRamp;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedCurves;
import org.bitwisemadness.dragonminezoverhaul.speed.SpdCombatScalingEvents;
import org.bitwisemadness.dragonminezoverhaul.speed.CombatFlightDash;
import com.dragonminez.common.stats.character.Cooldowns;
import com.dragonminez.common.stats.character.Status;
import org.bitwisemadness.dragonminezoverhaul.speed.FluidRun;
import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.stats.techniques.KiAttackData;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRevampEvents;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedLimitState;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CooldownData;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.OverworldCooldownData;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.ProfileSource;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishDecision;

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
     * The cooldown command tree is live on a real server dispatcher (issue
     * #36 step 3): the alias resolves, display paths execute, and the
     * duration set pins the parsed duration through the service. The scope
     * and timemode switches are executed at their current values - a no-op
     * migration - because a real switch would seed the shared store's
     * timers and bleed into the wish tests sharing this store.
     */
    @GameTest(template = "empty")
    public static void dbcooldown_commands_execute_on_the_server(
            net.minecraft.gametest.framework.GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var source = server.createCommandSourceStack().withPermission(2);
        var service = org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns
                .getInstance();
        if (service == null) {
            throw new IllegalStateException("the cooldown service is not installed");
        }
        server.getCommands().performPrefixedCommand(source, "dbcooldown modes");
        server.getCommands().performPrefixedCommand(source,
                "dragonball duration get earth");
        server.getCommands().performPrefixedCommand(source,
                "dragonball duration set earth 12h");
        long pinned = service.pinnedDuration(
                org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet.EARTH);
        if (pinned != org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DurationParser
                .parse("12h")) {
            throw new IllegalStateException(
                    "duration set earth 12h did not pin 12h, pinned=" + pinned);
        }
        // The cooldown read and write from a console: personal scope
        // refuses without an online player, shared scope answers the
        // shared timer - the source mod's PLAYER_REQUIRED rule.
        boolean personal = service.scope()
                == org.bitwisemadness.dragonminezoverhaul.dbcooldowns.Scope.PERSONAL;
        int expected = personal ? 0 : 1;
        int got = server.getCommands().performPrefixedCommand(source,
                "dragonball cooldown get earth");
        if (got != expected) {
            throw new IllegalStateException("cooldown get earth from console"
                    + " must answer " + expected + " under scope "
                    + service.scope() + ", got " + got);
        }
        int setRc = server.getCommands().performPrefixedCommand(source,
                "dragonball cooldown set earth 30m");
        if (setRc != expected) {
            throw new IllegalStateException("cooldown set earth 30m from console"
                    + " must answer " + expected + ", got " + setRc);
        }
        // The destructive reset asks for confirm first; the confirm path
        // follows the same console rule and cleans up a shared write.
        if (server.getCommands().performPrefixedCommand(source,
                "dragonball cooldown reset earth") != 0) {
            throw new IllegalStateException("a bare reset must ask for confirm");
        }
        int resetRc = server.getCommands().performPrefixedCommand(source,
                "dragonball cooldown reset earth confirm");
        if (resetRc != expected) {
            throw new IllegalStateException("cooldown reset confirm from console"
                    + " must answer " + expected + ", got " + resetRc);
        }
        // The reset-all path is provider-gated in this pack: the bare node
        // asks for confirm, the confirm answers with the provider message.
        if (server.getCommands().performPrefixedCommand(source,
                "dragonball cooldown reset all") != 0) {
            throw new IllegalStateException("a bare reset all must ask for confirm");
        }
        if (server.getCommands().performPrefixedCommand(source,
                "dragonball cooldown reset all confirm") != 0) {
            throw new IllegalStateException("reset all must be provider-gated"
                    + " in a pack with no Super provider");
        }
        var scopeBefore = service.scope();
        server.getCommands().performPrefixedCommand(source,
                "dragonball scope " + scopeBefore.name().toLowerCase(java.util.Locale.ROOT));
        if (service.scope() != scopeBefore) {
            throw new IllegalStateException("the scope no-op switch must not migrate");
        }
        var modeBefore = service.timeMode();
        server.getCommands().performPrefixedCommand(source,
                "dragonball timemode "
                        + modeBefore.name().toLowerCase(java.util.Locale.ROOT));
        if (service.timeMode() != modeBefore) {
            throw new IllegalStateException("the timemode no-op switch must not migrate");
        }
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
     * Players carry their attributes: the harness's plain mock player
     * resolves both vanilla and DragonMine Z attributes with positive
     * defaults, so later tests can read them directly.
     */
    @GameTest(template = "empty")
    public static void attribute_registration(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        AttributeInstance health = player.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance maxEnergy = player.getAttribute(MainAttributes.MAX_ENERGY.get());
        if (health == null || maxEnergy == null) {
            throw new IllegalStateException("vanilla and DragonMine Z attributes"
                    + " must be present on players");
        }
        if (health.getValue() <= 0.0D || maxEnergy.getValue() <= 0.0D) {
            throw new IllegalStateException("attribute defaults must be positive, got "
                    + health.getValue() + "/" + maxEnergy.getValue());
        }
        helper.succeed();
    }

    /**
     * The SPD speed curve as pure math (WP2b): reference conversion,
     * soft-cap squeeze, quadratic sprint ramp, attack floor.
     */
    @GameTest(template = "empty")
    public static void speed_bonus_curve(GameTestHelper helper) {
        // Reference: SPD 10000 at reference 10000 / bonus 0.5 -> +50%.
        if (Math.abs(SpeedRamp.scaledBonusPercent(10000.0D, 10000.0D, 0.5D) - 50.0D)
                > 1.0E-9D) {
            throw new IllegalStateException("reference conversion must yield 50%");
        }
        // Soft cap: below passes through, above squeezes the overflow.
        if (Math.abs(SpeedRamp.softCap(500.0D, 1200.0D, 0.0005D) - 500.0D) > 1.0E-9D
                || Math.abs(SpeedRamp.softCap(2000.0D, 1200.0D, 0.0005D) - 1200.4D)
                > 1.0E-9D) {
            throw new IllegalStateException("soft cap must pass through below and apply"
                    + " 0.0005 efficiency to the 800 overflow (got "
                    + SpeedRamp.softCap(2000.0D, 1200.0D, 0.0005D) + ")");
        }
        // Ramp: at/below base cap always available; without sprint pinned
        // to the base cap; with sprint filled quadratically.
        if (Math.abs(SpeedRamp.ramped(80.0D, 100.0D, 1.0D, false) - 80.0D) > 1.0E-9D
                || Math.abs(SpeedRamp.ramped(180.0D, 100.0D, 1.0D, false) - 100.0D)
                > 1.0E-9D
                || Math.abs(SpeedRamp.ramped(180.0D, 100.0D, 0.5D, true) - 120.0D)
                > 1.0E-9D
                || Math.abs(SpeedRamp.ramped(180.0D, 100.0D, 1.0D, true) - 180.0D)
                > 1.0E-9D) {
            throw new IllegalStateException("ramp curve must be passthrough / base-cap"
                    + " / quadratic (100 + 80 x 0.25 = 120 at half progress)");
        }
        // Attack: SPD 50% - STR 40% x 0.5 = 30%; a 0/100 split floors at
        // (0.6 - 1) x 100 = -40 instead of -50; no-melee-decrease ignores STR.
        if (Math.abs(SpeedRamp.attackBonusPercent(50.0D, 40.0D, true, 0.6D) - 30.0D)
                > 1.0E-9D
                || Math.abs(SpeedRamp.attackBonusPercent(0.0D, 100.0D, true, 0.6D)
                - (-40.0D)) > 1.0E-9D
                || Math.abs(SpeedRamp.attackBonusPercent(0.0D, 100.0D, false, 0.6D))
                > 1.0E-9D) {
            throw new IllegalStateException("attack curve must offset STR by half and"
                    + " floor at the configured maximum decrease");
        }
        // Progress clamps to [0, 1].
        if (SpeedRamp.progress(99999.0D, 80.0D) != 1.0D
                || SpeedRamp.progress(-5.0D, 80.0D) != 0.0D) {
            throw new IllegalStateException("ramp progress must clamp to [0, 1]");
        }
        helper.succeed();
    }

    /**
     * SPD drives the three speed modifiers end-to-end (WP2b): at SPD
     * 10000 the movement modifier is +50% (under the base cap, so the
     * ramp is irrelevant), swim +12.5% (SPD/STR average halved by the
     * swim multiplier), attack +50%; a huge SPD without sprinting sits at
     * the base cap, and sprinting ticks the ramp open above it.
     */
    @GameTest(template = "empty")
    public static void speed_modifiers_apply(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        data.getStatus().setHasCreatedCharacter(true);
        data.getStats().setStrikePower(10000);
        data.getStats().setStrength(0);
        SpeedRevampEvents.applySpeedRevamp(player, data);

        AttributeModifier move = player.getAttribute(Attributes.MOVEMENT_SPEED)
                .getModifier(SpeedRevampEvents.MOVE_UUID);
        AttributeModifier swim = player.getAttribute(ForgeMod.SWIM_SPEED.get())
                .getModifier(SpeedRevampEvents.SWIM_UUID);
        AttributeModifier attack = player.getAttribute(Attributes.ATTACK_SPEED)
                .getModifier(SpeedRevampEvents.ATTACK_UUID);
        if (move == null || Math.abs(move.getAmount() - 0.5D) > 1.0E-9D) {
            throw new IllegalStateException("expected +50% movement at SPD 10000, got "
                    + (move == null ? "no modifier" : move.getAmount()));
        }
        if (swim == null || Math.abs(swim.getAmount() - 0.125D) > 1.0E-9D) {
            throw new IllegalStateException("expected +12.5% swim (average 5000, x0.5"
                    + " multiplier), got " + (swim == null ? "no modifier" : swim.getAmount()));
        }
        if (attack == null || Math.abs(attack.getAmount() - 0.5D) > 1.0E-9D) {
            throw new IllegalStateException("expected +50% attack at SPD 10000 / STR 0,"
                    + " got " + (attack == null ? "no modifier" : attack.getAmount()));
        }

        // A huge SPD without sprinting is pinned at the base cap (100%).
        data.getStats().setStrikePower(300000);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        AttributeModifier capped = player.getAttribute(Attributes.MOVEMENT_SPEED)
                .getModifier(SpeedRevampEvents.MOVE_UUID);
        if (capped == null || Math.abs(capped.getAmount() - 1.0D) > 1.0E-9D) {
            throw new IllegalStateException("expected the base cap (100%) without"
                    + " sprinting, got " + (capped == null ? "no modifier" : capped.getAmount()));
        }

        // Sprinting builds the ramp; the modifier climbs above the cap.
        player.setSprinting(true);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        if (SpeedRevampEvents.currentRampTicks(player) != 2) {
            throw new IllegalStateException("expected 2 ramp ticks after two sprinting"
                    + " applications, got " + SpeedRevampEvents.currentRampTicks(player));
        }
        AttributeModifier ramped = player.getAttribute(Attributes.MOVEMENT_SPEED)
                .getModifier(SpeedRevampEvents.MOVE_UUID);
        if (ramped == null || ramped.getAmount() <= 1.0D) {
            throw new IllegalStateException("the ramp must lift the modifier above the"
                    + " base cap while sprinting, got "
                    + (ramped == null ? "no modifier" : ramped.getAmount()));
        }

        // The radial limiter (WP4): a held 50% limit halves the positive
        // bonus - asserted on swim, which has no sprint ramp and so is
        // stable across applications - and releasing restores the value.
        AttributeModifier swimBeforeLimit = player.getAttribute(ForgeMod.SWIM_SPEED.get())
                .getModifier(SpeedRevampEvents.SWIM_UUID);
        if (swimBeforeLimit == null) {
            throw new IllegalStateException("the limit test needs a live swim modifier");
        }
        double beforeLimit = swimBeforeLimit.getAmount();
        SpeedLimitState.set(player, 50);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        AttributeModifier limited = player.getAttribute(ForgeMod.SWIM_SPEED.get())
                .getModifier(SpeedRevampEvents.SWIM_UUID);
        if (limited == null || Math.abs(limited.getAmount()
                - beforeLimit * 0.5D) > 1.0E-9D) {
            throw new IllegalStateException("a 50% limit must halve the swim"
                    + " bonus, got " + (limited == null ? "no modifier"
                    : limited.getAmount()) + " expected " + beforeLimit * 0.5D);
        }
        SpeedLimitState.set(player, 100);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        AttributeModifier released = player.getAttribute(ForgeMod.SWIM_SPEED.get())
                .getModifier(SpeedRevampEvents.SWIM_UUID);
        if (released == null
                || Math.abs(released.getAmount() - beforeLimit) > 1.0E-9D) {
            throw new IllegalStateException("releasing the limit must restore the"
                    + " bonus, got " + (released == null ? "no modifier"
                    : released.getAmount()));
        }
        helper.succeed();
    }
    /**
     * WP2c combat curves: the log approach curve (half the cap exactly
     * at the reference), its guards, tick reduction never below 1, the
     * null-safe weight factor, and the ki-fire event shrinking a 100-tick
     * cooldown to 63 at SPD 10000 / full power release (0.375 reduction
     * -> round(62.5)).
     */
    @GameTest(template = "empty")
    public static void spd_combat_curves(GameTestHelper helper) {
        double half = SpeedCurves.defenseStyleEffect(10000.0D, 10000.0D, 0.75D);
        if (Math.abs(half - 0.375D) > 1.0E-9D) {
            throw new IllegalStateException("at the reference the effect must be half"
                    + " the cap (0.375), got " + half);
        }
        if (SpeedCurves.defenseStyleEffect(0.0D, 10000.0D, 0.75D) != 0.0D
                || SpeedCurves.defenseStyleEffect(50.0D, 10000.0D, 0.0D) != 0.0D
                || SpeedCurves.defenseStyleEffect(Double.NaN, 10000.0D, 0.75D) != 0.0D) {
            throw new IllegalStateException("curve guards must return 0");
        }
        if (SpeedCurves.reduceTicks(100, 0.75D) != 25
                || SpeedCurves.reduceTicks(3, 0.99D) != 1) {
            throw new IllegalStateException("tick reduction must be exact and never"
                    + " drop a cooldown below 1 tick");
        }
        if (SpeedCurves.weightFactor(null) != 1.0D) {
            throw new IllegalStateException("no player means no weight penalty");
        }

        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        data.getStats().setStrikePower(10000);
        data.getResources().setPowerRelease(100);
        DMZEvent.KiAttackFireEvent event = new DMZEvent.KiAttackFireEvent(
                player, data, new KiAttackData(), 1.0F, 100);
        SpdCombatScalingEvents.onKiAttackFire(event);
        if (event.getCooldownTicks() != 63) {
            throw new IllegalStateException("expected 63 ticks after a 0.375 reduction"
                    + " of 100, got " + event.getCooldownTicks());
        }
        helper.succeed();
    }
    /**
     * WP2d pending cooldown reductions: remembered before the cooldown
     * exists, applied on the first live tick (100 -> 50 at 0.5), aged
     * out when the cooldown never starts.
     */
    @GameTest(template = "empty")
    public static void pending_cooldown_reduction(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        SpdCombatScalingEvents.remember(player.getUUID(), "TEST_CD", 0.5D, 120);
        if (!SpdCombatScalingEvents.hasPending(player.getUUID(), "TEST_CD")) {
            throw new IllegalStateException("the reduction must be queued");
        }
        // Cooldown not live yet: the memory ages but survives.
        SpdCombatScalingEvents.tickPending(player);
        if (!SpdCombatScalingEvents.hasPending(player.getUUID(), "TEST_CD")) {
            throw new IllegalStateException("an inactive cooldown must keep waiting");
        }
        // Cooldown goes live: first tick applies the reduction exactly.
        data.getCooldowns().setCooldown("TEST_CD", 100);
        SpdCombatScalingEvents.tickPending(player);
        if (SpdCombatScalingEvents.hasPending(player.getUUID(), "TEST_CD")) {
            throw new IllegalStateException("a applied reduction must leave the queue");
        }
        if (data.getCooldowns().getCooldown("TEST_CD") != 50) {
            throw new IllegalStateException("expected 50 ticks after a 0.5 reduction"
                    + " of 100, got " + data.getCooldowns().getCooldown("TEST_CD"));
        }
        // A memory whose cooldown never starts expires instead.
        SpdCombatScalingEvents.remember(player.getUUID(), "TEST_CD2", 0.5D, 1);
        SpdCombatScalingEvents.tickPending(player);
        if (SpdCombatScalingEvents.hasPending(player.getUUID(), "TEST_CD2")) {
            throw new IllegalStateException("an expired memory must leave the queue");
        }
        SpdCombatScalingEvents.clearAll();
        helper.succeed();
    }

    /**
     * WP2d fluid running gates: below threshold, not sprinting, and no
     * fluid under the feet all leave no skim state - the surface
     * mechanics themselves need a fluid block (manual check).
     */
    @GameTest(template = "empty")
    public static void fluid_run_gate(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        FluidRun.apply(player, 100.0D);
        if (FluidRun.hasVisuals(player)) {
            throw new IllegalStateException("below threshold must not skim");
        }
        FluidRun.apply(player, 600.0D);
        if (FluidRun.hasVisuals(player)) {
            throw new IllegalStateException("walking must not skim");
        }
        player.setSprinting(true);
        FluidRun.apply(player, 600.0D);
        if (FluidRun.hasVisuals(player)) {
            throw new IllegalStateException("no fluid under the feet must not skim");
        }
        FluidRun.clearAll();
        helper.succeed();
    }
    /**
     * WP2e combat-flight double dash: gated on fly + combat flight,
     * consumed-but-inert without the first dash on cooldown, and - with
     * DASH_ACTIVE live - pays the ki cost, starts both dash cooldowns,
     * clears DASH_ACTIVE and throws the player forward.
     */
    @GameTest(template = "empty")
    public static void combat_flight_dash(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        data.getStatus().setHasCreatedCharacter(true);

        // Gate: no fly skill -> the input is not consumed at all.
        if (CombatFlightDash.tryDoubleDash(player, 1.0F, 0.0F, data)) {
            throw new IllegalStateException("without the fly skill nothing may be consumed");
        }
        // Gate: fly but search flight -> still not consumed.
        data.getSkills().registerDefaultSkill("fly", 5);
        data.getSkills().getSkill("fly").setActive(true);
        if (CombatFlightDash.tryDoubleDash(player, 1.0F, 0.0F, data)) {
            throw new IllegalStateException("search flight must not consume the input");
        }
        // Combat flight, but no first dash on cooldown -> consumed, inert.
        data.getStatus().setFlightMode(Status.FLIGHT_COMBAT);
        data.getResources().setCurrentEnergy(1000.0F);
        if (!CombatFlightDash.tryDoubleDash(player, 1.0F, 0.0F, data)) {
            throw new IllegalStateException("combat flight must consume the input");
        }
        if (data.getCooldowns().getCooldown(Cooldowns.DOUBLEDASH_CD) > 0) {
            throw new IllegalStateException("without DASH_ACTIVE no dash may happen");
        }
        // The real double: first dash on cooldown -> burst happens.
        data.getCooldowns().addCooldown(Cooldowns.DASH_ACTIVE, 20);
        if (!CombatFlightDash.tryDoubleDash(player, 1.0F, 0.0F, data)) {
            throw new IllegalStateException("the double dash must consume the input");
        }
        if (data.getCooldowns().getCooldown(Cooldowns.DOUBLEDASH_CD) <= 0
                || data.getCooldowns().hasCooldown(Cooldowns.DASH_ACTIVE)) {
            throw new IllegalStateException("the double must start both dash cooldowns"
                    + " and clear DASH_ACTIVE");
        }
        if (data.getResources().getCurrentEnergy() >= 1000.0F) {
            throw new IllegalStateException("the ki cost must be paid");
        }
        if (player.getDeltaMovement().lengthSqr() <= 1.0E-6D) {
            throw new IllegalStateException("the dash must throw the player forward");
        }
        helper.succeed();
    }
    /**
     * WP2f strike -> melee: the strike getter family delegates to the
     * melee channel (exact equality), strike damage no longer moves
     * with SPD (same STR, different SKP -> same number), and it still
     * moves with STR - the sole physical stat.
     */
    @GameTest(template = "empty")
    public static void strike_is_melee(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData missing"));
        data.getStats().setStrength(100);
        data.getStats().setStrikePower(1000);

        double strike = data.getStrikeDamage();
        if (Math.abs(strike - data.getMeleeDamage()) > 1.0E-9D) {
            throw new IllegalStateException("strike damage must BE the melee channel,"
                    + " got strike=" + strike + " melee=" + data.getMeleeDamage());
        }
        if (Math.abs(data.getMaxStrikeDamage() - data.getMaxMeleeDamage()) > 1.0E-9D) {
            throw new IllegalStateException("max strike must follow max melee");
        }
        // SPD no longer feeds strike: same STR, five times the SKP.
        data.getStats().setStrikePower(5000);
        if (Math.abs(data.getStrikeDamage() - strike) > 1.0E-9D) {
            throw new IllegalStateException("strike damage must not move with SPD,"
                    + " was " + strike + " now " + data.getStrikeDamage());
        }
        // STR still drives it: the sole physical channel.
        data.getStats().setStrength(200);
        if (data.getStrikeDamage() <= strike) {
            throw new IllegalStateException("strike damage must grow with STR,"
                    + " was " + strike + " now " + data.getStrikeDamage());
        }
        helper.succeed();
    }

    /**
     * WP2b flight channel: no fly effect means no modifier; with the
     * effect the paired SPD/ki-power bonus applies through the mode
     * multiplier (combat 1.0 = +50% at the reference pair, search 0.25
     * = +12.5%), the fast-flight ramp builds while the aura holds, and
     * losing the effect clears both the modifier and the ramp state.
     */
    @GameTest(template = "empty")
    public static void spd_flight_channel(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        data.getStatus().setHasCreatedCharacter(true);
        data.getStats().setStrikePower(10000);
        data.getStats().setKiPower(10000);
        data.getSkills().registerDefaultSkill("fly", 5);
        data.getSkills().getSkill("fly").setActive(true);
        data.getStatus().setFlightMode(Status.FLIGHT_COMBAT);
        player.setSprinting(true);
        AttributeInstance flySpeed = player.getAttribute(EntityAttributes.FLY_SPEED.get());
        if (flySpeed == null) {
            throw new IllegalStateException("FLY_SPEED attribute must be present"
                    + " on players");
        }

        // No fly effect: the channel stays off entirely.
        SpeedRevampEvents.applySpeedRevamp(player, data);
        if (flySpeed.getModifier(SpeedRevampEvents.FLY_UUID) != null) {
            throw new IllegalStateException("without the fly effect no flight"
                    + " modifier may exist");
        }

        // Combat flight: paired 10000/10000 -> 50% x 1.0, under every cap.
        player.addEffect(new MobEffectInstance(MainEffects.FLY.get(), 1200));
        SpeedRevampEvents.applySpeedRevamp(player, data);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        AttributeModifier combat = flySpeed.getModifier(SpeedRevampEvents.FLY_UUID);
        if (combat == null || Math.abs(combat.getAmount() - 0.5D) > 1.0E-9D) {
            throw new IllegalStateException("expected +50% combat flight at the"
                    + " reference pair, got "
                    + (combat == null ? "no modifier" : combat.getAmount()));
        }
        if (SpeedRevampEvents.currentFlightRampTicks(player) != 2) {
            throw new IllegalStateException("the fast-flight aura must build the"
                    + " ramp, got " + SpeedRevampEvents.currentFlightRampTicks(player));
        }

        // Search flight takes the smaller configured share.
        data.getStatus().setFlightMode(Status.FLIGHT_SEARCH);
        SpeedRevampEvents.applySpeedRevamp(player, data);
        AttributeModifier search = flySpeed.getModifier(SpeedRevampEvents.FLY_UUID);
        if (search == null || Math.abs(search.getAmount() - 0.125D) > 1.0E-9D) {
            throw new IllegalStateException("expected +12.5% search flight (0.25"
                    + " multiplier), got "
                    + (search == null ? "no modifier" : search.getAmount()));
        }

        // The effect is the channel's gate: gone means cleared.
        player.removeEffect(MainEffects.FLY.get());
        SpeedRevampEvents.applySpeedRevamp(player, data);
        if (flySpeed.getModifier(SpeedRevampEvents.FLY_UUID) != null) {
            throw new IllegalStateException("losing the fly effect must remove the"
                    + " flight modifier");
        }
        if (SpeedRevampEvents.currentFlightRampTicks(player) != 0) {
            throw new IllegalStateException("losing the fly effect must drop the"
                    + " flight ramp state");
        }
        helper.succeed();
    }

    /**
     * WP2b sprint grace: an empty swing's 8-tick grace keeps the ramp
     * building while the player is not sprinting, expires exactly after
     * eight applications (then decay resumes), and the sprint-
     * exhaustion extra zeroes hunger drain while sprinting.
     */
    @GameTest(template = "empty")
    public static void spd_sprint_grace(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData capability missing"));
        data.getStatus().setHasCreatedCharacter(true);
        data.getStats().setStrikePower(300000);

        // No sprint, no grace: the ramp never builds.
        SpeedRevampEvents.applySpeedRevamp(player, data);
        if (SpeedRevampEvents.currentRampTicks(player) != 0) {
            throw new IllegalStateException("without sprint or grace the ramp must"
                    + " stay at zero");
        }

        // The grace counts as sprinting and ticks down per application.
        SpeedRevampEvents.markAttackGrace(player, true);
        for (int i = 0; i < SpeedRevampEvents.ATTACK_GRACE_TICKS; i++) {
            SpeedRevampEvents.applySpeedRevamp(player, data);
        }
        if (SpeedRevampEvents.currentRampTicks(player)
                != SpeedRevampEvents.ATTACK_GRACE_TICKS) {
            throw new IllegalStateException("the grace must build the ramp for its"
                    + " full 8 ticks, got "
                    + SpeedRevampEvents.currentRampTicks(player));
        }
        if (SpeedRevampEvents.attackGraceTicks(player) != 0) {
            throw new IllegalStateException("the grace must be consumed exactly,"
                    + " left " + SpeedRevampEvents.attackGraceTicks(player));
        }

        // Grace gone, still not sprinting: decay resumes.
        SpeedRevampEvents.applySpeedRevamp(player, data);
        if (SpeedRevampEvents.currentRampTicks(player)
                != SpeedRevampEvents.ATTACK_GRACE_TICKS - 1) {
            throw new IllegalStateException("an exhausted grace must fall back to"
                    + " decay, got " + SpeedRevampEvents.currentRampTicks(player));
        }

        // A connected hit drops the grace immediately.
        SpeedRevampEvents.markAttackGrace(player, true);
        SpeedRevampEvents.markAttackGrace(player, false);
        if (SpeedRevampEvents.attackGraceTicks(player) != 0) {
            throw new IllegalStateException("a connected hit must drop the grace");
        }

        // The sprint-exhaustion extra drains hunger sprint drain away.
        player.setSprinting(true);
        player.getFoodData().setExhaustion(5.0F);
        SpeedRevampEvents.suppressSprintExhaustion(player);
        if (player.getFoodData().getExhaustionLevel() != 0.0F) {
            throw new IllegalStateException("sprint exhaustion must be suppressed,"
                    + " got " + player.getFoodData().getExhaustionLevel());
        }
        helper.succeed();
    }

    /**
     * Wish cooldown persistence (charter issue #36 step 1): the production
     * seam resolves the store through the overworld's SavedData, resolves
     * it once, and a timer started on it is still there after the payload
     * has been written out and read back the way a server restart would.
     */
    @GameTest(template = "empty")
    public static void cooldown_store_round_trips(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OverworldCooldownData access = new OverworldCooldownData();
        CooldownData data = access.get();
        if (data == null) {
            throw new IllegalStateException("the enabled feature must resolve a store");
        }
        if (data != access.get()) {
            throw new IllegalStateException("the store must be resolved once and reused");
        }

        // A key unique to this run: the assertion never depends on whatever
        // an earlier run left in the gametest world.
        UUID player = UUID.randomUUID();
        String key = data.accountKey(BallSet.EARTH, player);
        data.begin(key, 1_000L, 60_000L);
        data.setDuration(BallSet.SUPER, 90_000L);
        access.flush();

        Path file = level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve(CooldownData.STORAGE_NAME + ".dat");
        if (!file.toFile().isFile()) {
            throw new IllegalStateException("expected the store on disk at " + file);
        }
        try {
            CompoundTag outer = NbtIo.readCompressed(file.toFile());
            CooldownData reloaded = CooldownData.load(outer.getCompound("data"));
            if (reloaded.remaining(key, 1_000L) != 60_000L) {
                throw new IllegalStateException("the deadline must survive the file,"
                        + " got " + reloaded.remaining(key, 1_000L));
            }
            if (reloaded.duration(BallSet.SUPER, 1L) != 90_000L) {
                throw new IllegalStateException("the pinned duration must survive the"
                        + " file, got " + reloaded.duration(BallSet.SUPER, 1L));
            }
        } catch (IOException unreadable) {
            throw new IllegalStateException("the store must be readable back", unreadable);
        }
        helper.succeed();
    }

    /**
     * Wish guard and ticket lifecycle (charter issue #36 step 2), driven
     * through the production service on the overworld store: a committed
     * wish starts a timer, a duplicate commit never restarts a live one,
     * expiry frees the account while another account's timer still runs,
     * and a fresh ticket's commit blocks again.
     */
    @GameTest(template = "empty")
    public static void cooldown_wish_guard_blocks_expires_and_commits(GameTestHelper helper) {
        OverworldCooldownData access = new OverworldCooldownData();
        // The account path is pinned here: this test's random players have
        // no character slot, and the production source would pend them.
        DbCooldowns service = new DbCooldowns(access, ProfileSource.ACCOUNT);
        CooldownData data = access.get();
        if (data == null) {
            throw new IllegalStateException("the enabled feature must resolve a store");
        }

        // Two accounts so the short-lapser and the long timer never race.
        UUID longTimer = UUID.randomUUID();
        UUID shortTimer = UUID.randomUUID();
        String longKey = data.accountKey(BallSet.NAMEK, longTimer);

        data.setDuration(BallSet.NAMEK, 60_000L);
        WishDecision ready = service.checkWish(BallSet.NAMEK, longTimer);
        if (!ready.ready() || ready.ticket() == null) {
            throw new IllegalStateException("a fresh account must be ready to wish");
        }
        long beforeCommit = System.currentTimeMillis();
        service.commitWish(ready.ticket());
        if (data.remaining(longKey, beforeCommit) <= 0L) {
            throw new IllegalStateException("a committed wish must start its timer");
        }

        // A duplicate commit never restarts a live timer: the deadline stays
        // exactly where the first commit left it, so a rejected or repeated
        // grant spends nothing.
        long afterFirst = data.remaining(longKey, beforeCommit);
        service.commitWish(ready.ticket());
        if (data.remaining(longKey, beforeCommit) != afterFirst) {
            throw new IllegalStateException("a duplicate commit must not restart"
                    + " the timer, got " + data.remaining(longKey, beforeCommit)
                    + " after " + afterFirst);
        }

        // A one-millisecond timer lapses while the long one runs, so expiry
        // is provably per-account.
        data.setDuration(BallSet.NAMEK, 1L);
        WishDecision lapsing = service.checkWish(BallSet.NAMEK, shortTimer);
        service.commitWish(lapsing.ticket());
        try {
            Thread.sleep(10L);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while the timer lapsed",
                    interrupted);
        }
        WishDecision expired = service.checkWish(BallSet.NAMEK, shortTimer);
        if (!expired.ready() || expired.ticket() == null) {
            throw new IllegalStateException("an expired timer must free the wish, got "
                    + expired.state() + " with " + expired.remainingMillis() + " left");
        }
        if (!service.checkWish(BallSet.NAMEK, longTimer).blocked()) {
            throw new IllegalStateException("another account's live timer must"
                    + " not be touched by this expiry");
        }

        // The fresh ticket commits the configured timer again.
        data.setDuration(BallSet.NAMEK, 60_000L);
        service.commitWish(expired.ticket());
        WishDecision fresh = service.checkWish(BallSet.NAMEK, shortTimer);
        if (!fresh.blocked() || fresh.remainingMillis() < 55_000L) {
            throw new IllegalStateException("a fresh commit must start the timer"
                    + " again, got " + fresh.state() + " with "
                    + fresh.remainingMillis() + " left");
        }
        helper.succeed();
    }

    /**
     * Character identity, live (charter issue #36 step 7, issue #53): with
     * DMZ Characters Plus on the runtime, the production source resolves
     * through it, and a player-less run - nobody has a character slot -
     * pends the wish without spending anything, exactly the absorbed
     * mod's mid-switch and pre-first-character semantics.
     */
    @GameTest(template = "empty")
    public static void cooldown_wish_identity_pends_without_a_character(GameTestHelper helper) {
        OverworldCooldownData access = new OverworldCooldownData();
        // The production wiring: the character-aware source.
        DbCooldowns service = new DbCooldowns(access);

        WishDecision decision = service.checkWish(BallSet.EARTH, UUID.randomUUID());

        if (!decision.pending()) {
            throw new IllegalStateException("an identity with no character must pend,"
                    + " got " + decision.state());
        }
        if (decision.ticket() != null) {
            throw new IllegalStateException("a pending wish must hand out no spend");
        }
        helper.succeed();
    }
}
//?}