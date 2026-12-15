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
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.growth.AttributeWrites;
import org.bitwisemadness.dragonminezoverhaul.growth.BreakthroughGains;
import org.bitwisemadness.dragonminezoverhaul.init.ModAttributes;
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
     * This mod's attributes are registered on players: the ki
     * multipliers (default 1.0), added through forge's
     * attribute-modification event at mod load. The spiritual track
     * needs no attribute - realm and grade carry it (owner ruling).
     */
    @GameTest(template = "empty")
    public static void attribute_registration(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        AttributeInstance density = player.getAttribute(ModAttributes.KI_DENSITY.get());
        AttributeInstance purity = player.getAttribute(ModAttributes.KI_PURITY.get());
        if (density == null || purity == null) {
            throw new IllegalStateException("ki density/purity attributes"
                    + " must be present on players");
        }
        if (density.getValue() != 1.0D || purity.getValue() != 1.0D) {
            throw new IllegalStateException("attribute defaults must be 1/1, got "
                    + density.getValue() + "/" + purity.getValue());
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
     * WP2 ki sub-stats: density doubles the ki pool and the ki regen
     * rate and touches no damage number; purity doubles both ki
     * damage getters and the ki pool, but never the regen rate -
     * each moves only its own numbers (defaults are 1.0, so stock
     * behaviour holds until a sub-stat moves).
     */
    @GameTest(template = "empty")
    public static void ki_substats_isolate(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException("StatsData missing"));
        data.getStats().addEnergy(1000);
        data.getStats().addKiPower(500);

        double baseEnergy = data.getMaxEnergy();
        double baseKiDamage = data.getKiDamage();
        double baseMaxKiDamage = data.getMaxKiDamage();
        double baseRegen = data.getEnergyRegenPerSecond(false);
        if (baseEnergy <= 0.0D || baseKiDamage <= 0.0D) {
            throw new IllegalStateException("test needs non-zero baselines, got energy="
                    + baseEnergy + " kiDamage=" + baseKiDamage);
        }

        // Density moves the pool and the refill rate only.
        player.getAttribute(ModAttributes.KI_DENSITY.get()).setBaseValue(2.0D);
        double doubledEnergy = data.getMaxEnergy();
        if (Math.abs(doubledEnergy - baseEnergy * 2.0D) > Math.max(0.01D, baseEnergy * 1.0E-3D)) {
            throw new IllegalStateException("density must double the ki pool, got "
                    + doubledEnergy + " expected ~" + baseEnergy * 2.0D);
        }
        double doubledRegen = data.getEnergyRegenPerSecond(false);
        if (Math.abs(doubledRegen - baseRegen * 2.0D)
                > Math.max(1.0E-6D, Math.abs(baseRegen * 2.0D) * 1.0E-6D)) {
            throw new IllegalStateException("density must double the ki regen rate, got "
                    + doubledRegen + " expected ~" + baseRegen * 2.0D);
        }
        if (data.getKiDamage() != baseKiDamage) {
            throw new IllegalStateException("density must not touch ki damage");
        }

        // Purity moves both damage getters and the pool only.
        player.getAttribute(ModAttributes.KI_PURITY.get()).setBaseValue(2.0D);
        double doubledKiDamage = data.getKiDamage();
        if (Math.abs(doubledKiDamage - baseKiDamage * 2.0D) > 1.0E-9D
                || Math.abs(data.getMaxKiDamage() - baseMaxKiDamage * 2.0D) > 1.0E-9D) {
            throw new IllegalStateException("purity must double both ki damage getters,"
                    + " got " + doubledKiDamage + " / " + data.getMaxKiDamage());
        }
        if (Math.abs(data.getMaxEnergy() - doubledEnergy * 2.0D)
                > Math.max(0.01D, doubledEnergy * 2.0D * 1.0E-3D)) {
            throw new IllegalStateException("purity must double the ki pool again, got "
                    + data.getMaxEnergy() + " expected ~" + doubledEnergy * 2.0D);
        }
        if (Math.abs(data.getEnergyRegenPerSecond(false) - doubledRegen)
                > Math.max(1.0E-6D, Math.abs(doubledRegen) * 1.0E-6D)) {
            throw new IllegalStateException("purity must not touch the ki regen rate, was "
                    + doubledRegen + " now " + data.getEnergyRegenPerSecond(false));
        }
        helper.succeed();
    }

    /**
     * WP3: a breakthrough writes its configured gains as additive
     * modifiers on the expected attributes, and a second identical
     * breakthrough yields less - the no-cap curve bites and never caps.
     */
    @GameTest(template = "empty")
    public static void breakthrough_gains_curve(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        double hpBefore = player.getAttribute(Attributes.MAX_HEALTH).getValue();
        double armorBefore = player.getAttribute(Attributes.ARMOR).getValue();
        double speedBefore = player.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
        double damageBefore = player.getAttribute(Attributes.ATTACK_DAMAGE).getValue();

        BreakthroughGains.apply(player, "physical");
        double hpFirst = player.getAttribute(Attributes.MAX_HEALTH).getValue() - hpBefore;
        double armorFirst = player.getAttribute(Attributes.ARMOR).getValue() - armorBefore;
        double speedFirst = player.getAttribute(Attributes.MOVEMENT_SPEED).getValue() - speedBefore;
        double damageFirst = player.getAttribute(Attributes.ATTACK_DAMAGE).getValue() - damageBefore;
        if (hpFirst <= 0.0D || armorFirst <= 0.0D
                || speedFirst <= 0.0D || damageFirst <= 0.0D) {
            throw new IllegalStateException("a physical breakthrough must move all four"
                    + " configured attributes, got hp=" + hpFirst + " armor="
                    + armorFirst + " speed=" + speedFirst + " damage=" + damageFirst);
        }

        BreakthroughGains.apply(player, "physical");
        double hpSecond = player.getAttribute(Attributes.MAX_HEALTH).getValue()
                - hpBefore - hpFirst;
        double armorSecond = player.getAttribute(Attributes.ARMOR).getValue()
                - armorBefore - armorFirst;
        if (hpSecond <= 0.0D || armorSecond <= 0.0D) {
            throw new IllegalStateException("the second breakthrough must still"
                    + " gain (no cap), got hp=" + hpSecond + " armor=" + armorSecond);
        }
        if (!(hpSecond < hpFirst) || !(armorSecond < armorFirst)) {
            throw new IllegalStateException("the no-cap curve must bite: first hp="
                    + hpFirst + " second=" + hpSecond + ", first armor=" + armorFirst
                    + " second=" + armorSecond);
        }
        double accumulated = AttributeWrites.gainAmount(
                player.getAttribute(Attributes.MAX_HEALTH), BreakthroughGains.SOURCE);
        if (Math.abs(accumulated - (hpFirst + hpSecond)) > 1.0E-9D) {
            throw new IllegalStateException("re-application must accumulate into one"
                    + " modifier, got " + accumulated + " expected "
                    + (hpFirst + hpSecond));
        }

        // The spiritual track writes no attribute: its gain IS the
        // ladder advance, and everything spiritual reads realm and
        // grade instead (owner ruling).
        BreakthroughGains.apply(player, "spiritual");

        // The energy track moves the PWR main stat's BASE (DMZ reads
        // main stats base-only) plus the ki pool; ki_damage is never
        // registered on players, so the old knob was a logged no-op.
        AttributeInstance kiPower = player.getAttribute(MainAttributes.KI_POWER.get());
        AttributeInstance maxEnergy = player.getAttribute(MainAttributes.MAX_ENERGY.get());
        if (kiPower == null || maxEnergy == null) {
            throw new IllegalStateException("DMZ registers ki_power and max_energy"
                    + " on players");
        }
        double pwrBaseBefore = kiPower.getBaseValue();
        double poolBefore = maxEnergy.getValue();
        BreakthroughGains.apply(player, "energy");
        double pwrFirst = kiPower.getBaseValue() - pwrBaseBefore;
        if (pwrFirst <= 0.0D) {
            throw new IllegalStateException("an energy breakthrough must raise the"
                    + " PWR base, got " + pwrBaseBefore + " -> "
                    + kiPower.getBaseValue());
        }
        if (maxEnergy.getValue() <= poolBefore) {
            throw new IllegalStateException("an energy breakthrough must raise the"
                    + " ki pool");
        }
        // The main stat is no-cap too: a second breakthrough still grows it,
        // and the curve bites (smaller step than the first).
        BreakthroughGains.apply(player, "energy");
        double pwrSecond = kiPower.getBaseValue() - pwrBaseBefore - pwrFirst;
        if (pwrSecond <= 0.0D) {
            throw new IllegalStateException("a second energy breakthrough must still"
                    + " gain PWR (no cap), got " + pwrSecond);
        }
        if (!(pwrSecond < pwrFirst)) {
            throw new IllegalStateException("the no-cap curve must bite on PWR:"
                    + " first=" + pwrFirst + " second=" + pwrSecond);
        }

        BreakthroughGains.apply(player, "no_such_track");
        helper.succeed();
    }
}
//?}