//? if forge {
package org.bitwisemadness.dragonminezoverhaul.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * Server configuration for DragonMine Z: Overhaul.
 *
 * <p>Forge-only while M1 targets the pack's loader node: the config-spec
 * class differs per loader and every node that ships features registers its
 * own. Registered from the mod constructor; reads before the config loads
 * fall back to the stock-compatible default, so early calls behave exactly
 * like DragonMineZ does today.</p>
 */
public final class OverhaulConfig {

    /** Stock-compatible rounding step: DMZ rounds resources to quarters. */
    public static final double STOCK_STORAGE_STEP = 0.25D;

    /** Server config file name ({@code config/dragonminez_overhaul-server.toml}). */
    public static final String FILE_NAME = "dragonminez_overhaul-server.toml";

    /** The server spec; registered via {@link #register()}. */
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.DoubleValue RESOURCE_STORAGE_STEP;

    // Speed surface (WP2b): SPD drives movement/attack/swim speed through
    // a ramped, soft-capped curve. Curve design derived from DragonMineZ
    // Overhaul by Lirou Mage (GPL-3.0) - see CREDITS.txt; numbers are ours.
    private static final ForgeConfigSpec.BooleanValue SPEED_ENABLED;
    private static final ForgeConfigSpec.BooleanValue SPEED_LIMIT_ENABLED;
    private static final ForgeConfigSpec.DoubleValue SPEED_REFERENCE_VALUE;
    private static final ForgeConfigSpec.DoubleValue SPEED_REFERENCE_BONUS;
    private static final ForgeConfigSpec.DoubleValue SPEED_MOVEMENT_MULTIPLIER;
    private static final ForgeConfigSpec.DoubleValue SPEED_SWIM_MULTIPLIER;
    private static final ForgeConfigSpec.BooleanValue SPEED_ATTACK_CHANGE;
    private static final ForgeConfigSpec.BooleanValue SPEED_ATTACK_MELEE_DECREASE;
    private static final ForgeConfigSpec.DoubleValue SPEED_ATTACK_MAX_DECREASE;
    private static final ForgeConfigSpec.DoubleValue SPEED_BASE_CAP_PERCENT;
    private static final ForgeConfigSpec.DoubleValue SPEED_MOVEMENT_SOFT_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_SWIM_SOFT_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_OVERFLOW_EFFICIENCY;
    private static final ForgeConfigSpec.IntValue SPEED_RAMP_TICKS;
    private static final ForgeConfigSpec.IntValue SPEED_RAMP_DECAY;
    private static final ForgeConfigSpec.DoubleValue SPEED_COOLDOWN_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_ATTACK_INCREASE_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_COMBAT_CURVE_REFERENCE;
    private static final ForgeConfigSpec.DoubleValue SPEED_WEIGHT_PENALTY_MAX;
    private static final ForgeConfigSpec.BooleanValue SPEED_FLUID_RUN;
    private static final ForgeConfigSpec.DoubleValue SPEED_FLUID_RUN_THRESHOLD;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_CURVE_EXPONENT;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_CURVE_KNEE;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_HEALTH;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_ARMOR;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_SPEED;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_DAMAGE;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_KI;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_KI_POWER;
    private static final ForgeConfigSpec.DoubleValue BREAKTHROUGH_SPIRITUAL;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Resource storage precision").push("resources");
        RESOURCE_STORAGE_STEP = builder
                .comment("Rounding step for ki, stamina and poise storage, in resource units.",
                        "0 disables rounding (raw float storage); 0.25 matches DragonMineZ stock",
                        "quarter-unit behaviour. See the stat rework (overhaul issue #1).")
                .defineInRange("resourceStorageStep", STOCK_STORAGE_STEP, 0.0D, 1.0D);
        builder.pop();

        builder.comment("SPD speed surface: movement, attack and swim speed scale",
                "with SPD through a ramped, soft-capped curve (overhaul issue #1",
                "WP2b). All values are knobs - defaults are our tuning.").push("speed");
        SPEED_ENABLED = builder
                .comment("Master switch: false removes every SPD speed modifier (stock DMZ feel).")
                .define("enabled", true);
        SPEED_LIMIT_ENABLED = builder
                .comment("The radial speed limiter under Sprint (WP4): the",
                        "player-capped percent of the SPD movement and swim",
                        "bonuses; false hides the control and ignores held",
                        "limits.")
                .define("limitEnabled", true);
        SPEED_REFERENCE_VALUE = builder
                .comment("SPD value that grants the reference bonus below.")
                .defineInRange("referenceValue", 10000.0D, 1.0D, 1.0E9D);
        SPEED_REFERENCE_BONUS = builder
                .comment("Movement bonus at the reference SPD: 0.5 means +50%.")
                .defineInRange("referenceBonus", 0.5D, 0.0D, 100.0D);
        SPEED_MOVEMENT_MULTIPLIER = builder
                .comment("Multiplier on the raw movement bonus before soft cap and ramp.")
                .defineInRange("movementBonusMultiplier", 1.0D, 0.0D, 100.0D);
        SPEED_SWIM_MULTIPLIER = builder
                .comment("Multiplier on the swim bonus (swim uses the SPD/STR average).")
                .defineInRange("swimBonusMultiplier", 0.5D, 0.0D, 100.0D);
        SPEED_ATTACK_CHANGE = builder
                .comment("When false, SPD does not modify attack speed.")
                .define("attackSpeedChange", true);
        SPEED_ATTACK_MELEE_DECREASE = builder
                .comment("When true, STR reduces the attack speed SPD grants (heavy hitters swing slower).")
                .define("attackSpeedMeleeDecrease", true);
        SPEED_ATTACK_MAX_DECREASE = builder
                .comment("Lowest attack-speed multiplier the curve may produce: 0.6 = never below 60%.")
                .defineInRange("attackMaxDecrease", 0.6D, 0.0D, 1.0D);
        SPEED_BASE_CAP_PERCENT = builder
                .comment("Bonus percent reachable without sprinting; above this the",
                        "sprint ramp (quadratic ease-in over rampTicks) unlocks the rest.")
                .defineInRange("baseCapPercent", 100.0D, 0.0D, 1.0E6D);
        SPEED_MOVEMENT_SOFT_CAP = builder
                .comment("Movement bonus above this percent is squeezed by the overflow",
                        "efficiency instead of applying fully.")
                .defineInRange("movementSoftCapPercent", 1200.0D, 0.0D, 1.0E6D);
        SPEED_SWIM_SOFT_CAP = builder
                .comment("Swim bonus soft cap, same squeeze rule as movement.")
                .defineInRange("swimSoftCapPercent", 500.0D, 0.0D, 1.0E6D);
        SPEED_OVERFLOW_EFFICIENCY = builder
                .comment("Fraction of bonus above the soft cap that still applies:",
                        "0.0005 means 0.05% of the overflow.")
                .defineInRange("softCapOverflowEfficiency", 0.0005D, 0.0D, 1.0D);
        SPEED_RAMP_TICKS = builder
                .comment("Sprint ticks to unlock the full bonus above the base cap.",
                        "The sprint skill shortens this (up to 50% faster at level 10).")
                .defineInRange("rampTicks", 80, 1, 1000000);
        SPEED_RAMP_DECAY = builder
                .comment("Ramp ticks lost per tick spent not sprinting.")
                .defineInRange("rampDecayTicks", 1, 1, 1000000);
        SPEED_COOLDOWN_CAP = builder
                .comment("Maximum ki-attack cooldown reduction from SPD: 0.75 = 75%.")
                .defineInRange("cooldownReductionCap", 0.75D, 0.0D, 1.0D);
        SPEED_ATTACK_INCREASE_CAP = builder
                .comment("Maximum ki attack speed increase from SPD: 0.75 = +75%.")
                .defineInRange("attackSpeedIncreaseCap", 0.75D, 0.0D, 100.0D);
        SPEED_COMBAT_CURVE_REFERENCE = builder
                .comment("SPD value at the half-way point of the log curve feeding",
                        "cooldown reduction and attack speed (at the reference the",
                        "effect is exactly half the cap).")
                .defineInRange("combatCurveReference", 10000.0D, 1.0D, 1.0E9D);
        SPEED_WEIGHT_PENALTY_MAX = builder
                .comment("Maximum fraction the weight/gravity penalty may shave off",
                        "the speed caps: 0.3 = overweight costs up to 30%.")
                .defineInRange("weightPenaltyMax", 0.3D, 0.0D, 1.0D);
        SPEED_FLUID_RUN = builder
                .comment("When true, sprinting fast enough skims across water and lava.")
                .define("fluidRunEnabled", true);
        SPEED_FLUID_RUN_THRESHOLD = builder
                .comment("Total speed percent (100 = base) needed to skim: 500 = a",
                        "5x speed build starts running on fluids.")
                .defineInRange("fluidRunThresholdPercent", 500.0D, 100.0D, 100000.0D);
        builder.pop();

        builder.comment("Breakthrough gains (WP3): what a realm breakthrough",
                "writes onto the holder's attributes, per ladder track. Every",
                "amount passes through the no-cap curve first - the higher the",
                "attribute already is, the smaller the step, never a cap - and",
                "lands as an additive modifier (DMZ derives health from battle",
                "power; we compose with that base, never overwrite it).").push("breakthrough");
        BREAKTHROUGH_CURVE_EXPONENT = builder
                .comment("Decay steepness of the no-cap curve (0 = flat gains).")
                .defineInRange("curveExponent", 1.5D, 0.0D, 10.0D);
        BREAKTHROUGH_CURVE_KNEE = builder
                .comment("The attribute value where the curve starts biting.")
                .defineInRange("curveKnee", 100.0D, 1.0D, 1000000.0D);
        builder.push("physical");
        BREAKTHROUGH_HEALTH = builder
                .comment("Vanilla max health per physical breakthrough.")
                .defineInRange("health", 2.0D, 0.0D, 1024.0D);
        BREAKTHROUGH_ARMOR = builder
                .comment("Vanilla armor per physical breakthrough.")
                .defineInRange("armor", 0.5D, 0.0D, 30.0D);
        BREAKTHROUGH_SPEED = builder
                .comment("Vanilla movement speed per physical breakthrough.")
                .defineInRange("speed", 0.002D, 0.0D, 1.0D);
        BREAKTHROUGH_DAMAGE = builder
                .comment("Vanilla attack damage per physical breakthrough.")
                .defineInRange("damage", 1.0D, 0.0D, 1024.0D);
        builder.pop();
        builder.push("energy");
        BREAKTHROUGH_KI = builder
                .comment("DMZ max-ki (dragonminez:max_energy) per energy",
                        "breakthrough; skipped with a log if DMZ lacks it.")
                .defineInRange("ki", 5.0D, 0.0D, 1000000.0D);
        BREAKTHROUGH_KI_POWER = builder
                .comment("DMZ ki power (dragonminez:ki_power, the PWR main",
                        "stat) per energy breakthrough; skipped with a log",
                        "if DMZ lacks it.")
                .defineInRange("kiPower", 1.0D, 0.0D, 1000000.0D);
        builder.pop();
        builder.push("spiritual");
        BREAKTHROUGH_SPIRITUAL = builder
                .comment("Our spiritual attribute per spiritual breakthrough.")
                .defineInRange("spiritual", 1.0D, 0.0D, 10000.0D);
        builder.pop();
        builder.pop();
        SPEC = builder.build();
    }

    private OverhaulConfig() {
    }

    /** Registers the server config; called from the mod constructor. */
    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC, FILE_NAME);
    }

    /**
     * @return the breakthrough no-cap curve exponent
     */
    public static double breakthroughCurveExponent() {
        return SPEC.isLoaded() ? BREAKTHROUGH_CURVE_EXPONENT.get() : 1.5D;
    }

    /**
     * @return the breakthrough no-cap curve knee
     */
    public static double breakthroughCurveKnee() {
        return SPEC.isLoaded() ? BREAKTHROUGH_CURVE_KNEE.get() : 100.0D;
    }

    /**
     * @return max health per physical breakthrough
     */
    public static double breakthroughHealth() {
        return SPEC.isLoaded() ? BREAKTHROUGH_HEALTH.get() : 2.0D;
    }

    /**
     * @return armor per physical breakthrough
     */
    public static double breakthroughArmor() {
        return SPEC.isLoaded() ? BREAKTHROUGH_ARMOR.get() : 0.5D;
    }

    /**
     * @return movement speed per physical breakthrough
     */
    public static double breakthroughSpeed() {
        return SPEC.isLoaded() ? BREAKTHROUGH_SPEED.get() : 0.002D;
    }

    /**
     * @return attack damage per physical breakthrough
     */
    public static double breakthroughDamage() {
        return SPEC.isLoaded() ? BREAKTHROUGH_DAMAGE.get() : 1.0D;
    }

    /**
     * @return max ki per energy breakthrough
     */
    public static double breakthroughKi() {
        return SPEC.isLoaded() ? BREAKTHROUGH_KI.get() : 5.0D;
    }

    /**
     * @return ki power (PWR) per energy breakthrough
     */
    public static double breakthroughKiPower() {
        return SPEC.isLoaded() ? BREAKTHROUGH_KI_POWER.get() : 1.0D;
    }

    /**
     * @return spiritual attribute per spiritual breakthrough
     */
    public static double breakthroughSpiritual() {
        return SPEC.isLoaded() ? BREAKTHROUGH_SPIRITUAL.get() : 1.0D;
    }

    /**
     * The configured resource rounding step.
     *
     * @return the step, or {@link #STOCK_STORAGE_STEP} while the config is
     *     not loaded yet (keeps login-time reads stock-compatible)
     */
    public static double storageStep() {
        if (!SPEC.isLoaded()) {
            return STOCK_STORAGE_STEP;
        }
        return RESOURCE_STORAGE_STEP.get();
    }

    /** @return whether SPD modifies movement/attack/swim speed */
    public static boolean speedEnabled() {
        return !SPEC.isLoaded() || SPEED_ENABLED.get();
    }

    /**
     * @return whether the radial speed limiter runs (WP4)
     */
    public static boolean speedLimitEnabled() {
        return !SPEC.isLoaded() || SPEED_LIMIT_ENABLED.get();
    }

    /** @return the SPD value granting {@link #speedReferenceBonus()} */
    public static double speedReferenceValue() {
        return SPEC.isLoaded() ? SPEED_REFERENCE_VALUE.get() : 10000.0D;
    }

    /** @return the movement bonus fraction at the reference SPD (0.5 = +50%) */
    public static double speedReferenceBonus() {
        return SPEC.isLoaded() ? SPEED_REFERENCE_BONUS.get() : 0.5D;
    }

    /** @return multiplier on the raw movement bonus */
    public static double speedMovementMultiplier() {
        return SPEC.isLoaded() ? SPEED_MOVEMENT_MULTIPLIER.get() : 1.0D;
    }

    /** @return multiplier on the swim bonus */
    public static double speedSwimMultiplier() {
        return SPEC.isLoaded() ? SPEED_SWIM_MULTIPLIER.get() : 0.5D;
    }

    /** @return whether SPD modifies attack speed */
    public static boolean speedAttackChange() {
        return !SPEC.isLoaded() || SPEED_ATTACK_CHANGE.get();
    }

    /** @return whether STR offsets the attack-speed bonus */
    public static boolean speedAttackMeleeDecrease() {
        return !SPEC.isLoaded() || SPEED_ATTACK_MELEE_DECREASE.get();
    }

    /** @return the lowest attack-speed multiplier the curve may produce */
    public static double speedAttackMaxDecrease() {
        return SPEC.isLoaded() ? SPEED_ATTACK_MAX_DECREASE.get() : 0.6D;
    }

    /** @return bonus percent reachable without sprinting */
    public static double speedBaseCapPercent() {
        return SPEC.isLoaded() ? SPEED_BASE_CAP_PERCENT.get() : 100.0D;
    }

    /** @return movement soft-cap threshold in bonus percent */
    public static double speedMovementSoftCap() {
        return SPEC.isLoaded() ? SPEED_MOVEMENT_SOFT_CAP.get() : 1200.0D;
    }

    /** @return swim soft-cap threshold in bonus percent */
    public static double speedSwimSoftCap() {
        return SPEC.isLoaded() ? SPEED_SWIM_SOFT_CAP.get() : 500.0D;
    }

    /** @return the fraction of above-cap bonus that still applies */
    public static double speedOverflowEfficiency() {
        return SPEC.isLoaded() ? SPEED_OVERFLOW_EFFICIENCY.get() : 0.0005D;
    }

    /** @return sprint ticks to unlock the full bonus above the base cap */
    public static int speedRampTicks() {
        return SPEC.isLoaded() ? SPEED_RAMP_TICKS.get() : 80;
    }

    /** @return the max ki-attack cooldown reduction from SPD */
    public static double speedCooldownCap() {
        return SPEC.isLoaded() ? SPEED_COOLDOWN_CAP.get() : 0.75D;
    }

    /** @return the max ki attack speed increase from SPD */
    public static double speedAttackIncreaseCap() {
        return SPEC.isLoaded() ? SPEED_ATTACK_INCREASE_CAP.get() : 0.75D;
    }

    /** @return the log-curve reference for combat effects */
    public static double speedCombatCurveReference() {
        return SPEC.isLoaded() ? SPEED_COMBAT_CURVE_REFERENCE.get() : 10000.0D;
    }

    /** @return whether fast sprinting skims across fluids */
    public static boolean speedFluidRunEnabled() {
        return !SPEC.isLoaded() || SPEED_FLUID_RUN.get();
    }

    /** @return the total-speed percent needed to skim */
    public static double speedFluidRunThreshold() {
        return SPEC.isLoaded() ? SPEED_FLUID_RUN_THRESHOLD.get() : 500.0D;
    }
    /** @return the max cap fraction the weight penalty may remove */
    public static double speedWeightPenaltyMax() {
        return SPEC.isLoaded() ? SPEED_WEIGHT_PENALTY_MAX.get() : 0.3D;
    }
    /** @return ramp ticks lost per tick not sprinting */
    public static int speedRampDecay() {
        return SPEC.isLoaded() ? SPEED_RAMP_DECAY.get() : 1;
    }
}
//?}
