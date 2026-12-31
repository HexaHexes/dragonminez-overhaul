//? if forge {
package org.bitwisemadness.dragonminezoverhaul.config;

import com.dragonminez.common.config.ConfigManager;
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
    private static final ForgeConfigSpec.DoubleValue SPEED_FLIGHT_SOFT_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_FLIGHT_BONUS_MULTIPLIER;
    private static final ForgeConfigSpec.DoubleValue SPEED_SEARCH_FLIGHT_BONUS_MULTIPLIER;
    private static final ForgeConfigSpec.DoubleValue SPEED_FLIGHT_BASE_CAP_PERCENT;
    private static final ForgeConfigSpec.DoubleValue SPEED_OVERFLOW_EFFICIENCY;
    private static final ForgeConfigSpec.IntValue SPEED_RAMP_TICKS;
    private static final ForgeConfigSpec.IntValue SPEED_RAMP_DECAY;
    private static final ForgeConfigSpec.BooleanValue SPEED_SPRINT_EXHAUSTION_SUPPRESSION;
    private static final ForgeConfigSpec.DoubleValue SPEED_COOLDOWN_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_ATTACK_INCREASE_CAP;
    private static final ForgeConfigSpec.DoubleValue SPEED_COMBAT_CURVE_REFERENCE;
    private static final ForgeConfigSpec.DoubleValue SPEED_WEIGHT_PENALTY_MAX;
    private static final ForgeConfigSpec.BooleanValue SPEED_FLUID_RUN;
    private static final ForgeConfigSpec.DoubleValue SPEED_FLUID_RUN_THRESHOLD;

    // Dragon ball wish cooldown timers (charter issue #36 step 1). The hour
    // defaults are the source mod's shipped values; the scope knob is stored as
    // its name so this package stays free of feature-package imports.
    private static final ForgeConfigSpec.BooleanValue DB_COOLDOWNS_ENABLED;
    private static final ForgeConfigSpec.BooleanValue DB_DORMANT_VISUAL;
    private static final ForgeConfigSpec.IntValue DB_SYNC_INTERVAL_TICKS;

    // Battle power TP scaling (charter issue #42): TP gains scale with
    // battle power through three configured anchors. Behaviour absorbed
    // clean-room from the Battle Power TP Multiplier's shipped bytecode.
    private static final ForgeConfigSpec.BooleanValue BP_ENABLED;
    private static final ForgeConfigSpec.ConfigValue<String> BP_SOURCE;
    private static final ForgeConfigSpec.ConfigValue<String> BP_CURVE;
    private static final ForgeConfigSpec.ConfigValue<String> BP_STACKING;
    private static final ForgeConfigSpec.DoubleValue BP_LOW_ANCHOR_BP;
    private static final ForgeConfigSpec.DoubleValue BP_LOW_ANCHOR_MULT;
    private static final ForgeConfigSpec.DoubleValue BP_MID_ANCHOR_BP;
    private static final ForgeConfigSpec.DoubleValue BP_MID_ANCHOR_MULT;
    private static final ForgeConfigSpec.DoubleValue BP_TARGET_ANCHOR_BP;
    private static final ForgeConfigSpec.DoubleValue BP_TARGET_ANCHOR_MULT;
    private static final ForgeConfigSpec.DoubleValue BP_MAX_MULTIPLIER;

    // Balance fixes: behaviour absorbed clean-room from the Battle Power
    // TP Multiplier's shipped bytecode (charter issue #42).
    /** DragonMineZ's shipped progression reference, until config reads. */
    private static final int DMZ_REFERENCE_FALLBACK = 10_000;
    private static final ForgeConfigSpec.BooleanValue BF_ENABLED;
    private static final ForgeConfigSpec.IntValue BF_REFERENCE_LEVEL;
    private static final ForgeConfigSpec.BooleanValue BF_GRAVITY;
    private static final ForgeConfigSpec.BooleanValue BF_PROGRESSION;
    private static final ForgeConfigSpec.BooleanValue BF_DEFENSE;
    private static final ForgeConfigSpec.BooleanValue BF_TP_COST;
    private static final ForgeConfigSpec.IntValue DB_EARTH_COOLDOWN_HOURS;
    private static final ForgeConfigSpec.IntValue DB_NAMEK_COOLDOWN_HOURS;
    private static final ForgeConfigSpec.IntValue DB_SUPER_COOLDOWN_HOURS;
    private static final ForgeConfigSpec.BooleanValue DB_SHOW_COOLDOWN_MESSAGE;
    private static final ForgeConfigSpec.ConfigValue<String> DB_PERSONAL_COOLDOWN_SCOPE;

    // Quest marker surface (charter issue #28 step 1, issue #29): the
    // server locator's cadence, budget and cache knobs. Defaults carry the
    // absorbed mod's compile-time constants.
    private static final ForgeConfigSpec.BooleanValue MARKERS_ENABLED;
    private static final ForgeConfigSpec.BooleanValue MARKERS_SHOW_NON_LOCATION;
    private static final ForgeConfigSpec.IntValue MARKERS_SEARCH_BUDGET_TICKS;
    private static final ForgeConfigSpec.IntValue MARKERS_CACHE_TTL_MS;
    private static final ForgeConfigSpec.IntValue MARKERS_REFRESH_INTERVAL_TICKS;
    private static final ForgeConfigSpec.DoubleValue MARKERS_ARRIVAL_RADIUS;
    private static final ForgeConfigSpec.BooleanValue ROUTE_GUIDE_ENABLED;
    private static final ForgeConfigSpec.IntValue ROUTE_GUIDE_MAX_HOPS;
    private static final ForgeConfigSpec.IntValue ROUTE_GUIDE_CACHE_TTL_MS;
    private static final ForgeConfigSpec.BooleanValue ROUTE_GUIDE_SHOW_LOCKED;
    private static final ForgeConfigSpec.BooleanValue STORY_BRIDGE_ENABLED;
    private static final ForgeConfigSpec.BooleanValue STORY_BRIDGE_PREFER_STORY;
    private static final ForgeConfigSpec.BooleanValue HUD_ENABLED;
    private static final ForgeConfigSpec.DoubleValue HUD_ARROW_SCALE;
    private static final ForgeConfigSpec.BooleanValue HUD_SHOW_LABEL;
    private static final ForgeConfigSpec.BooleanValue HUD_SHOW_DISTANCE;
    private static final ForgeConfigSpec.ConfigValue<String> HUD_DISTANCE_UNIT;
    private static final ForgeConfigSpec.DoubleValue HUD_ARRIVAL_RADIUS;
    private static final ForgeConfigSpec.ConfigValue<String> HUD_POSITION;
    private static final ForgeConfigSpec.BooleanValue MAP_XAERO_ENABLED;
    private static final ForgeConfigSpec.ConfigValue<String> MAP_WAYPOINT_COLOR;
    private static final ForgeConfigSpec.BooleanValue MAP_HOPS_AS_WAYPOINTS;
    private static final ForgeConfigSpec.BooleanValue MAP_CLEAR_ON_LOGOUT;
    private static final ForgeConfigSpec.BooleanValue RADAR_ENABLED;
    private static final ForgeConfigSpec.BooleanValue RADAR_SHOW_EARTH;
    private static final ForgeConfigSpec.BooleanValue RADAR_SHOW_NAMEK;
    private static final ForgeConfigSpec.BooleanValue RADAR_SHOW_FUSED;
    private static final ForgeConfigSpec.ConfigValue<String> RADAR_COLOR;
    private static final ForgeConfigSpec.IntValue RADAR_REFRESH_TICKS;
    private static final ForgeConfigSpec.BooleanValue PRESTIGE_ENABLED;
    private static final ForgeConfigSpec.IntValue PRESTIGE_REQUIRED_LEVEL;
    private static final ForgeConfigSpec.DoubleValue PRESTIGE_SCALE_BONUS;
    private static final ForgeConfigSpec.DoubleValue PRESTIGE_TP_BONUS;
    private static final ForgeConfigSpec.DoubleValue PRESTIGE_MASTERY_BONUS;
    private static final ForgeConfigSpec.DoubleValue PRESTIGE_STORY_REWARD_BONUS;
    private static final ForgeConfigSpec.DoubleValue PRESTIGE_STORY_DIFFICULTY_INCREASE;
    private static final ForgeConfigSpec.BooleanValue PRESTIGE_KEEP_SKILLS;
    private static final ForgeConfigSpec.BooleanValue PRESTIGE_KEEP_FORMS;
    private static final ForgeConfigSpec.BooleanValue PRESTIGE_BONUSES_LOST;
    private static final ForgeConfigSpec.DoubleValue PRESTIGE_STAT_PERCENTAGE_CONVERT;
    private static final ForgeConfigSpec.BooleanValue PRESTIGE_RESET_QUESTS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Resource storage precision").push("resources");
        RESOURCE_STORAGE_STEP = builder
                .comment("Rounding step for ki, stamina and poise storage, in resource units.",
                        "0 disables rounding (raw float storage); 0.25 matches DragonMineZ stock",
                        "quarter-unit behaviour. See the stat rework (overhaul issue #1).")
                .defineInRange("resourceStorageStep", STOCK_STORAGE_STEP, 0.0D, 1.0D);
        builder.pop();

        builder.comment("SPD speed surface: movement, attack, swim and flight speed",
                "scale with SPD through a ramped, soft-capped curve (overhaul",
                "issue #1 WP2b). All values are knobs - defaults are our tuning.").push("speed");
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
        SPEED_FLIGHT_BONUS_MULTIPLIER = builder
                .comment("Multiplier on the flight bonus (SPD paired with the ki power",
                        "stat): combat flight takes the full curve, matching the",
                        "movement channel's scale.")
                .defineInRange("flightBonusMultiplier", 1.0D, 0.0D, 100.0D);
        SPEED_SEARCH_FLIGHT_BONUS_MULTIPLIER = builder
                .comment("Multiplier for search flight: the utility hover mode takes a",
                        "smaller share so exploration pacing stays close to stock",
                        "DragonMineZ (0.25 = a quarter of the paired bonus).")
                .defineInRange("searchFlightBonusMultiplier", 0.25D, 0.0D, 100.0D);
        SPEED_FLIGHT_SOFT_CAP = builder
                .comment("Flight bonus soft cap, same squeeze rule as movement. Sits",
                        "under DragonMineZ's own 4x fly-speed clamp (300%) so the",
                        "overflow efficiency governs flight before the clamp bites.")
                .defineInRange("flightSoftCapPercent", 250.0D, 0.0D, 1.0E6D);
        SPEED_FLIGHT_BASE_CAP_PERCENT = builder
                .comment("Flight bonus reachable without a completed fast-flight ramp;",
                        "above this the ramp gates the rest, same rule as movement.")
                .defineInRange("flightBaseCapPercent", 100.0D, 0.0D, 1.0E6D);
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
        SPEED_SPRINT_EXHAUSTION_SUPPRESSION = builder
                .comment("When true, sprinting drains no hunger exhaustion - movement",
                        "balance comes from SPD instead (the Overhaul extra, config-",
                        "gated per the WP2b map).")
                .define("sprintExhaustionSuppression", true);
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

        builder.comment("Dragon ball wish cooldown timers (charter issue #36).",
                "Timers run per ball set; a completed wish starts one and the",
                "rest of the set's balls stay on cooldown until it lapses.")
                .push("dbCooldowns");
        DB_COOLDOWNS_ENABLED = builder
                .comment("Master switch: false keeps DragonMineZ's stock wish flow",
                        "and writes no timer data at all.")
                .define("enabled", true);
        DB_EARTH_COOLDOWN_HOURS = builder
                .comment("Earth set cooldown in hours (0..87600 = 0..3650 days).")
                .defineInRange("earthCooldownHours", 24, 0, 87600);
        DB_NAMEK_COOLDOWN_HOURS = builder
                .comment("Namek set cooldown in hours (0..87600 = 0..3650 days).")
                .defineInRange("namekCooldownHours", 48, 0, 87600);
        DB_SUPER_COOLDOWN_HOURS = builder
                .comment("Super set cooldown in hours (0..87600 = 0..3650 days).")
                .defineInRange("superCooldownHours", 72, 0, 87600);
        DB_SHOW_COOLDOWN_MESSAGE = builder
                .comment("Tell the player how long is left when a wish is blocked.")
                .define("showCooldownMessage", true);
        DB_DORMANT_VISUAL = builder
                .comment("While a player's cooldown runs, that player sees the",
                        "set's dragon balls as dormant stone. Other players see",
                        "them normally; the visual is advisory only (issue #49).")
                .define("dormantVisual", true);
        DB_SYNC_INTERVAL_TICKS = builder
                .comment("Server ticks between wish-cooldown clock syncs while",
                        "any cooldown runs; the client counts down between",
                        "syncs. Login and every timer change sync at once.")
                .defineInRange("syncIntervalTicks", 100, 20, 1200);
        DB_PERSONAL_COOLDOWN_SCOPE = builder
                .comment("Which account a personal timer belongs to: AUTO, ACCOUNT",
                        "or CHARACTER. The pack ships neither character-profile",
                        "provider, so every value resolves to the account path",
                        "today (charter issue #36 section 4).")
                .define("personalCooldownScope", "AUTO",
                        value -> value instanceof String name
                                && ("AUTO".equals(name) || "ACCOUNT".equals(name)
                                        || "CHARACTER".equals(name)));
        builder.pop();

        builder.comment("Battle power TP scaling (charter issue #42).",
                "Scales TP gains by battle power through three anchors;")
                .push("battlePowerTp");
        BP_ENABLED = builder
                .comment("Master switch: false keeps DragonMineZ's stock TP",
                        "awards - the scaling factor stays 1.0 everywhere.")
                .define("enabled", true);
        BP_SOURCE = builder
                .comment("Which battle power scales the run: BASE_FORM (the",
                        "underlying strength, transformations excluded) or",
                        "CURRENT_FORM (the worn form counts). The absorbed",
                        "mod's `transformations off|on` command sets exactly",
                        "this - pinned from its bytecode, no separate toggle.")
                .define("source", "BASE_FORM",
                        value -> value instanceof String name
                                && ("BASE_FORM".equals(name)
                                        || "CURRENT_FORM".equals(name)));
        BP_CURVE = builder
                .comment("The battle-power-to-multiplier mapping:",
                        "PROGRESSIVE_POWER (curved through the anchors) or",
                        "LEGACY_LINEAR (one multiplier per million BP).")
                .define("curve", "PROGRESSIVE_POWER",
                        value -> value instanceof String name
                                && ("PROGRESSIVE_POWER".equals(name)
                                        || "LEGACY_LINEAR".equals(name)));
        BP_STACKING = builder
                .comment("How two multipliers fold into one: ADDITIVE (the",
                        "base counts once) or MULTIPLICATIVE (they compound).")
                .define("stacking", "ADDITIVE",
                        value -> value instanceof String name
                                && ("ADDITIVE".equals(name)
                                        || "MULTIPLICATIVE".equals(name)));
        BP_LOW_ANCHOR_BP = builder
                .comment("The low anchor: battle power that earns exactly the",
                        "low multiplier. Below it the multiplier scales in",
                        "linearly from 1.")
                .defineInRange("lowAnchorBattlePower", 1000.0D, 0.0D,
                        Double.MAX_VALUE);
        BP_LOW_ANCHOR_MULT = builder
                .comment("The low anchor's multiplier (must exceed 1).")
                .defineInRange("lowAnchorMultiplier", 1.1D, 1.0D,
                        Double.MAX_VALUE);
        BP_MID_ANCHOR_BP = builder
                .comment("The mid anchor: battle power that earns exactly the",
                        "mid multiplier (must sit above the low anchor).")
                .defineInRange("midAnchorBattlePower", 10_000.0D, 0.0D,
                        Double.MAX_VALUE);
        BP_MID_ANCHOR_MULT = builder
                .comment("The mid anchor's multiplier (must exceed the low",
                        "anchor's).")
                .defineInRange("midAnchorMultiplier", 1.25D, 1.0D,
                        Double.MAX_VALUE);
        BP_TARGET_ANCHOR_BP = builder
                .comment("The target anchor: battle power that earns exactly",
                        "the target multiplier (must sit above the mid).")
                .defineInRange("targetBattlePower", 1.0E9D, 0.0D,
                        Double.MAX_VALUE);
        BP_TARGET_ANCHOR_MULT = builder
                .comment("The target anchor's multiplier (must exceed the",
                        "mid anchor's).")
                .defineInRange("targetMultiplier", 100.0D, 1.0D,
                        Double.MAX_VALUE);
        BP_MAX_MULTIPLIER = builder
                .comment("Hard ceiling on the multiplier; 0 = unlimited.")
                .defineInRange("maxBattlePowerMultiplier", 0.0D, 0.0D,
                        Double.MAX_VALUE);
        builder.pop();

        builder.comment("High-level balance fixes (charter issue #42).",
                "Decouple selected formulas from DragonMineZ's actual",
                "maxValue via the balance reference level - reference",
                "only, never changes DragonMineZ's real level/stat cap.")
                .push("balanceFixes");
        BF_ENABLED = builder
                .comment("Master switch: false keeps every formula on",
                        "DragonMineZ's stock maths.")
                .define("enabled", true);
        BF_REFERENCE_LEVEL = builder
                .comment("Balance reference only. Does not change",
                        "DragonMineZ's actual level/stat cap. The shipped",
                        "-1 follows DragonMineZ's own progression",
                        "reference live; 1000 up overrides it. The",
                        "override maximum keeps the six-stat total",
                        "inside int range.")
                .defineInRange("balanceReferenceLevel", -1, -1,
                        357913941);
        BF_GRAVITY = builder
                .comment("Machine limit reads through the balance reference.")
                .define("fixGravityScaling", true);
        BF_PROGRESSION = builder
                .comment("Continue the TP-cost-based progression ratio",
                        "beyond the balance reference. Disabling this turns",
                        "off the continued progression override; TP-cost",
                        "reference scaling is controlled separately by",
                        "fixTpCostScaling.")
                .define("fixProgressionScaling", true);
        BF_DEFENSE = builder
                .comment("Use the reference for the defense-reduction",
                        "denominator, not the actual defense stat.")
                .define("fixDefenseScaling", true);
        BF_TP_COST = builder
                .comment("Use the reference for the native TP cost curve's",
                        "5% knee. Purchase caps remain actual caps.")
                .define("fixTpCostScaling", true);
        builder.pop();

        builder.comment("Quest markers (charter issue #28, step 1).",
                "The server locates the tracked quest's next objective and",
                "syncs it to the client; disabled sends nothing at all.")
                .push("markers");
        MARKERS_ENABLED = builder
                .comment("Master switch: false sends no marker packets and runs",
                        "no searches.")
                .define("enabled", true);
        MARKERS_SHOW_NON_LOCATION = builder
                .comment("Objectives without a location (kill counts, deliveries)",
                        "normally get no marker; true points at the objective's",
                        "best-known anchor anyway.")
                .define("showNonLocationObjectives", false);
        MARKERS_SEARCH_BUDGET_TICKS = builder
                .comment("Server-thread ticks one player's search may spend per",
                        "refresh; heavier work defers to the next cycle. New knob,",
                        "no source-mod counterpart - the absorbed mod bounded",
                        "searches by offloading them instead.")
                .defineInRange("searchBudgetTicks", 5, 1, 100);
        MARKERS_CACHE_TTL_MS = builder
                .comment("How long a located target stays cached before a",
                        "re-search; the absorbed mod re-searched empty results",
                        "every 60 seconds.")
                .defineInRange("cacheTtlMs", 60_000, 1_000, 3_600_000);
        MARKERS_REFRESH_INTERVAL_TICKS = builder
                .comment("How often the tracked quest is re-evaluated; the absorbed",
                        "mod evaluated every 40 ticks.")
                .defineInRange("refreshIntervalTicks", 40, 1, 1_200);
        MARKERS_ARRIVAL_RADIUS = builder
                .comment("Distance in blocks at which a marker reads as arrived;",
                        "the absorbed mod's HUD showed \"here\" inside 6 blocks.")
                .defineInRange("arrivalRadiusM", 6.0D, 0.0D, 1_000.0D);
        builder.pop();

        builder.comment("Cross-dimension route guide (charter issue #28, step 2).",
                "When the marker points into another dimension, the server",
                "chains the space-pod destinations between here and there.")
                .push("routeGuide");
        ROUTE_GUIDE_ENABLED = builder
                .comment("Master switch: false sends no route hops at all.")
                .define("enabled", true);
        ROUTE_GUIDE_MAX_HOPS = builder
                .comment("Longest pod chain the guide will offer; a longer",
                        "route falls back to the plain marker.")
                .defineInRange("maxHops", 4, 1, 16);
        ROUTE_GUIDE_CACHE_TTL_MS = builder
                .comment("How long a computed route stays cached before a",
                        "recompute; an unlock-state change re-keys it at once.")
                .defineInRange("cacheTtlMs", 60_000, 1_000, 3_600_000);
        ROUTE_GUIDE_SHOW_LOCKED = builder
                .comment("false (default): locked destinations never appear in",
                        "a route. true: they show as grayed stops, matching",
                        "DragonMine Z's own pod menu.")
                .define("showLockedDestinations", false);
        builder.pop();

        builder.comment("Story-target bridge (charter issue #28, step 3).",
                "With DMZ Sparking installed, its current story target",
                "outranks the tracked quest's marker.")
                .push("storyBridge");
        STORY_BRIDGE_ENABLED = builder
                .comment("Master switch: false never reads the story tracker.")
                .define("enabled", true);
        STORY_BRIDGE_PREFER_STORY = builder
                .comment("true: a present story target replaces the quest",
                        "marker. false: the quest marker always shows.")
                .define("preferStoryOverQuest", true);
        builder.pop();

        builder.comment("Marker HUD (charter issue #28, step 4).",
                "The arrow, label and distance drawn from the synced",
                "marker, route hops and story target.")
                .push("hud");
        HUD_ENABLED = builder
                .comment("Master switch: false draws no marker HUD at all.")
                .define("enabled", true);
        HUD_ARROW_SCALE = builder
                .comment("Size multiplier for the direction arrow.")
                .defineInRange("arrowScale", 1.0D, 0.25D, 4.0D);
        HUD_SHOW_LABEL = builder
                .comment("Show the target's label under the arrow.")
                .define("showLabel", true);
        HUD_SHOW_DISTANCE = builder
                .comment("Show the distance line, or the \"here\" state when",
                        "the target is within the arrival radius.")
                .define("showDistance", true);
        HUD_DISTANCE_UNIT = builder
                .comment("How distances read: \"blocks\" or \"meters\".")
                .define("distanceUnit", "blocks",
                        value -> value instanceof String name
                                && ("blocks".equals(name) || "meters".equals(name)));
        HUD_ARRIVAL_RADIUS = builder
                .comment("Distance in blocks at which the HUD reads \"here\".")
                .defineInRange("arrivalRadiusM", 8.0D, 0.0D, 100.0D);
        HUD_POSITION = builder
                .comment("Screen anchor for the marker cluster.")
                .define("position", "top-center",
                        value -> value instanceof String name
                                && ("top-center".equals(name)
                                        || "top-left".equals(name)
                                        || "top-right".equals(name)));
        builder.pop();

        builder.comment("Map waypoints (charter issue #28, step 5).",
                "Transient gold waypoints on Xaero's maps for the marker,",
                "route hops and radar balls - never saved to the list.")
                .push("map");
        MAP_XAERO_ENABLED = builder
                .comment("Master switch for the Xaero waypoint bridge.")
                .define("xaero.enabled", true);
        MAP_WAYPOINT_COLOR = builder
                .comment("Xaero waypoint color name (gold by default).")
                .define("waypointColor", "gold",
                        value -> value instanceof String name
                                && name.matches("[a-z_]+"));
        MAP_HOPS_AS_WAYPOINTS = builder
                .comment("Also pin the route hops that are in the player's",
                        "own dimension.")
                .define("hopsAsWaypoints", true);
        MAP_CLEAR_ON_LOGOUT = builder
                .comment("Drop our waypoints when the client logs out.")
                .define("clearOnLogout", true);
        builder.pop();

        builder.comment("Radar ball waypoints (charter issue #28, step 6).",
                "One transient waypoint per ball the held Dragon Radar",
                "tracks, straight from DragonMine Z's radar state.")
                .push("radarWaypoints");
        RADAR_ENABLED = builder
                .comment("Master switch: false never reads the radar state.")
                .define("enabled", true);
        RADAR_SHOW_EARTH = builder
                .comment("Show balls while the Earth radar is held.")
                .define("showEarth", true);
        RADAR_SHOW_NAMEK = builder
                .comment("Show balls while the Namek radar is held.")
                .define("showNamek", true);
        RADAR_SHOW_FUSED = builder
                .comment("Show balls while the fused radar is held.")
                .define("showFused", true);
        RADAR_COLOR = builder
                .comment("Xaero waypoint color name for the balls.")
                .define("color", "gold", value -> value instanceof String name
                        && name.matches("[a-z_]+"));
        RADAR_REFRESH_TICKS = builder
                .comment("Client ticks between radar state re-reads.")
                .defineInRange("refreshTicks", 1, 1, 100);
        builder.pop();

        builder.comment("Prestige (issue #1 WP5, absorbed from Dragon Mine Z:",
                "Overhaul by lirou-coder, GPL-3.0 - see CREDITS.txt).",
                "Every value is a knob; 0 requiredLevel follows DragonMineZ's",
                "own level cap.")
                .push("prestige");
        PRESTIGE_ENABLED = builder
                .comment("Master switch: false disables prestige entirely -",
                        "the button hides and the TP line reads 1.0.")
                .define("enabled", true);
        PRESTIGE_REQUIRED_LEVEL = builder
                .comment("Level required before the prestige button unlocks.",
                        "0 = follow DragonMineZ's configured level cap.")
                .defineInRange("requiredLevel", 0, 0, Integer.MAX_VALUE);
        PRESTIGE_SCALE_BONUS = builder
                .comment("Scale multiplier gained per prestige.",
                        "final = 1 + count * this.")
                .defineInRange("scaleBonusPerPrestige", 0.1D, 0.0D, 100.0D);
        PRESTIGE_TP_BONUS = builder
                .comment("TP multiplier gained per prestige. Scales real TP",
                        "gains at the award returns (owner ruling).",
                        "final = 1 + count * this.")
                .defineInRange("tpBonusPerPrestige", 1.0D, 0.0D, 100.0D);
        PRESTIGE_MASTERY_BONUS = builder
                .comment("Form mastery multiplier gained per prestige.",
                        "final = 1 + count * this.")
                .defineInRange("masteryBonusPerPrestige", 1.0D, 0.0D, 100.0D);
        PRESTIGE_STORY_REWARD_BONUS = builder
                .comment("Story reward multiplier gained per prestige.",
                        "final = 1 + count * this.")
                .defineInRange("storyRewardBonusPerPrestige", 0.5D, 0.0D, 100.0D);
        PRESTIGE_STORY_DIFFICULTY_INCREASE = builder
                .comment("Story difficulty multiplier gained per prestige.",
                        "final = 1 + count * this.")
                .defineInRange("storyDifficultyIncreasePerPrestige", 0.25D, 0.0D, 100.0D);
        PRESTIGE_KEEP_SKILLS = builder
                .comment("Keep non-passive skills across a prestige.")
                .define("keepSkillsOnPrestige", true);
        PRESTIGE_KEEP_FORMS = builder
                .comment("Keep forms and stack forms across a prestige.")
                .define("keepFormsOnPrestige", false);
        PRESTIGE_BONUSES_LOST = builder
                .comment("Clear bonus stats (racial zenkai included) on prestige.")
                .define("bonusesLostOnPrestige", true);
        PRESTIGE_STAT_PERCENTAGE_CONVERT = builder
                .comment("Fraction of distributed stats converted into",
                        "attribute points on prestige (0.05 = 5%).")
                .defineInRange("statPercentageConvertOnPrestige", 0.05D, 0.0D, 1.0D);
        PRESTIGE_RESET_QUESTS = builder
                .comment("Reset story quests on prestige.")
                .define("resetQuestsOnPrestige", true);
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

    /** @return whether SPD modifies movement/attack/swim/flight speed */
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

    /** @return multiplier on the paired SPD/ki-power flight bonus */
    public static double speedFlightMultiplier() {
        return SPEC.isLoaded() ? SPEED_FLIGHT_BONUS_MULTIPLIER.get() : 1.0D;
    }

    /** @return multiplier on the search (utility) flight bonus */
    public static double speedSearchFlightMultiplier() {
        return SPEC.isLoaded() ? SPEED_SEARCH_FLIGHT_BONUS_MULTIPLIER.get() : 0.25D;
    }

    /** @return flight soft-cap threshold in bonus percent */
    public static double speedFlightSoftCap() {
        return SPEC.isLoaded() ? SPEED_FLIGHT_SOFT_CAP.get() : 250.0D;
    }

    /** @return flight bonus percent reachable without a completed ramp */
    public static double speedFlightBaseCapPercent() {
        return SPEC.isLoaded() ? SPEED_FLIGHT_BASE_CAP_PERCENT.get() : 100.0D;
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
    /** @return whether sprinting drains no hunger exhaustion */
    public static boolean speedSprintExhaustionSuppression() {
        return !SPEC.isLoaded() || SPEED_SPRINT_EXHAUSTION_SUPPRESSION.get();
    }

    /**
     * @return whether the dragon ball wish timers run at all (charter issue
     *     #36); false keeps DragonMineZ's stock wish flow
     */
    public static boolean dbCooldownsEnabled() {
        return !SPEC.isLoaded() || DB_COOLDOWNS_ENABLED.get();
    }

    /**
     * @return the Earth set cooldown in hours, 0..87600 (0..3650 days)
     */
    public static int earthCooldownHours() {
        return SPEC.isLoaded() ? DB_EARTH_COOLDOWN_HOURS.get() : 24;
    }

    /**
     * @return the Namek set cooldown in hours, 0..87600 (0..3650 days)
     */
    public static int namekCooldownHours() {
        return SPEC.isLoaded() ? DB_NAMEK_COOLDOWN_HOURS.get() : 48;
    }

    /**
     * @return the Super set cooldown in hours, 0..87600 (0..3650 days)
     */
    public static int superCooldownHours() {
        return SPEC.isLoaded() ? DB_SUPER_COOLDOWN_HOURS.get() : 72;
    }

    /** @return whether a blocked wish tells the player the time left */
    public static boolean showCooldownMessage() {
        return !SPEC.isLoaded() || DB_SHOW_COOLDOWN_MESSAGE.get();
    }

    /**
     * @return whether the viewer's dormant ball visual runs (issue #49);
     *     off sends no sync packets and the render branch answers false
     */
    public static boolean dormantVisual() {
        return !SPEC.isLoaded() || DB_DORMANT_VISUAL.get();
    }

    /** @return server ticks between the wish-cooldown clock syncs */
    public static int dbSyncIntervalTicks() {
        return SPEC.isLoaded() ? DB_SYNC_INTERVAL_TICKS.get() : 100;
    }

    /**
     * @return whether the battle power TP scaling runs at all (charter
     *     issue #42); false keeps DragonMineZ's stock TP awards
     */
    public static boolean battlePowerTpEnabled() {
        return !SPEC.isLoaded() || BP_ENABLED.get();
    }

    /** @return the configured source name (BASE_FORM or CURRENT_FORM) */
    public static String battlePowerSource() {
        return SPEC.isLoaded() ? BP_SOURCE.get() : "BASE_FORM";
    }

    /** @return the configured curve name (PROGRESSIVE_POWER or LEGACY_LINEAR) */
    public static String battlePowerCurve() {
        return SPEC.isLoaded() ? BP_CURVE.get() : "PROGRESSIVE_POWER";
    }

    /** @return the configured stacking name (ADDITIVE or MULTIPLICATIVE) */
    public static String battlePowerStacking() {
        return SPEC.isLoaded() ? BP_STACKING.get() : "ADDITIVE";
    }

    /** @return the low anchor's battle power */
    public static double bpLowAnchorBattlePower() {
        return SPEC.isLoaded() ? BP_LOW_ANCHOR_BP.get() : 1000.0D;
    }

    /** @return the low anchor's multiplier */
    public static double bpLowAnchorMultiplier() {
        return SPEC.isLoaded() ? BP_LOW_ANCHOR_MULT.get() : 1.1D;
    }

    /** @return the mid anchor's battle power */
    public static double bpMidAnchorBattlePower() {
        return SPEC.isLoaded() ? BP_MID_ANCHOR_BP.get() : 10_000.0D;
    }

    /** @return the mid anchor's multiplier */
    public static double bpMidAnchorMultiplier() {
        return SPEC.isLoaded() ? BP_MID_ANCHOR_MULT.get() : 1.25D;
    }

    /** @return the target anchor's battle power */
    public static double bpTargetAnchorBattlePower() {
        return SPEC.isLoaded() ? BP_TARGET_ANCHOR_BP.get() : 1.0E9D;
    }

    /** @return the target anchor's multiplier */
    public static double bpTargetAnchorMultiplier() {
        return SPEC.isLoaded() ? BP_TARGET_ANCHOR_MULT.get() : 100.0D;
    }

    /** @return the hard multiplier ceiling, or 0 for unlimited */
    public static double bpMaxMultiplier() {
        return SPEC.isLoaded() ? BP_MAX_MULTIPLIER.get() : 0.0D;
    }

    /**
     * @return whether the balance-fix suite runs at all (charter issue
     *     #42); false keeps every formula on DragonMineZ's stock maths
     */
    public static boolean balanceFixesEnabled() {
        return !SPEC.isLoaded() || BF_ENABLED.get();
    }

    /**
     * The balance reference level: reference only - never changes
     * DragonMineZ's actual level/stat cap. The shipped sentinel (-1)
     * follows DragonMineZ's own progression reference live, so a
     * server that retunes it stays anchored; a value of 1000 or
     * more overrides it.
     *
     * @return the per-stat reference level
     */
    public static int balanceReferenceLevel() {
        if (!SPEC.isLoaded()) {
            return DMZ_REFERENCE_FALLBACK;
        }
        int override = BF_REFERENCE_LEVEL.get();
        return override >= 1000 ? override : liveReferenceLevel();
    }

    /**
     * DragonMineZ's live progression reference, clamped to the same
     * bounds the override accepts so the six-stat total always fits
     * an int; the fallback matches DragonMineZ's shipped default for
     * the window where its config is not readable yet.
     *
     * @return the live reference level
     */
    private static int liveReferenceLevel() {
        try {
            Integer live = ConfigManager.getServerConfig().getGameplay()
                    .getProgressionReferenceLevel();
            if (live != null) {
                return Math.max(1000,
                        Math.min(357913941, live.intValue()));
            }
        } catch (RuntimeException dragonMinezNotReady) {
            // DragonMineZ's config is unreadable - its own default.
        }
        return DMZ_REFERENCE_FALLBACK;
    }

    /** @return whether the gravity machine limit reads the reference */
    public static boolean fixGravityScaling() {
        return !SPEC.isLoaded() || BF_GRAVITY.get();
    }

    /** @return whether the progression ratio continues past the reference */
    public static boolean fixProgressionScaling() {
        return !SPEC.isLoaded() || BF_PROGRESSION.get();
    }

    /** @return whether the defense denominator reads the reference */
    public static boolean fixDefenseScaling() {
        return !SPEC.isLoaded() || BF_DEFENSE.get();
    }

    /** @return whether the TP-cost knee reads the reference */
    public static boolean fixTpCostScaling() {
        return !SPEC.isLoaded() || BF_TP_COST.get();
    }

    /**
     * Writes the balance-fix knobs in one pass (the command surface's
     * preset flow) - the caller saves the spec.
     *
     * @param enabled the master switch
     * @param gravity the gravity fix
     * @param progression the progression fix
     * @param defense the defense fix
     * @param tpCost the TP-cost fix
     */
    public static void setBalanceFixes(boolean enabled, boolean gravity,
            boolean progression, boolean defense, boolean tpCost) {
        if (!SPEC.isLoaded()) {
            return;
        }
        BF_ENABLED.set(enabled);
        BF_GRAVITY.set(gravity);
        BF_PROGRESSION.set(progression);
        BF_DEFENSE.set(defense);
        BF_TP_COST.set(tpCost);
    }

    /** @param enabled the master switch's new value (command surface) */
    public static void setBalanceFixesEnabled(boolean enabled) {
        if (SPEC.isLoaded()) {
            BF_ENABLED.set(enabled);
        }
    }

    /** @param level the reference level's new value (command surface) */
    public static void setBalanceReferenceLevel(int level) {
        if (SPEC.isLoaded()) {
            BF_REFERENCE_LEVEL.set(level);
        }
    }

    /** @param on the gravity fix's new value (command surface) */
    public static void setFixGravityScaling(boolean on) {
        if (SPEC.isLoaded()) {
            BF_GRAVITY.set(on);
        }
    }

    /** @param on the progression fix's new value (command surface) */
    public static void setFixProgressionScaling(boolean on) {
        if (SPEC.isLoaded()) {
            BF_PROGRESSION.set(on);
        }
    }

    /** @param on the defense fix's new value (command surface) */
    public static void setFixDefenseScaling(boolean on) {
        if (SPEC.isLoaded()) {
            BF_DEFENSE.set(on);
        }
    }

    /** @param on the TP-cost fix's new value (command surface) */
    public static void setFixTpCostScaling(boolean on) {
        if (SPEC.isLoaded()) {
            BF_TP_COST.set(on);
        }
    }

    /** Persists the config spec to disk (the command save flow). */
    public static void saveBalanceSpec() {
        if (SPEC.isLoaded()) {
            SPEC.save();
        }
    }

    /**
     * Writes a battle-power settings record back into the config values
     * (the command surface's persistence) - the caller saves the spec.
     *
     * @param source the source name
     * @param curve the curve name
     * @param stacking the stacking name
     * @param lowBattlePower the low anchor's battle power
     * @param lowMultiplier the low anchor's multiplier
     * @param midBattlePower the mid anchor's battle power
     * @param midMultiplier the mid anchor's multiplier
     * @param targetBattlePower the target anchor's battle power
     * @param targetMultiplier the target anchor's multiplier
     * @param cap the hard multiplier ceiling
     */
    public static void saveBpSettings(String source, String curve,
            String stacking, double lowBattlePower, double lowMultiplier,
            double midBattlePower, double midMultiplier,
            double targetBattlePower, double targetMultiplier, double cap) {
        if (!SPEC.isLoaded()) {
            return;
        }
        BP_SOURCE.set(source);
        BP_CURVE.set(curve);
        BP_STACKING.set(stacking);
        BP_LOW_ANCHOR_BP.set(lowBattlePower);
        BP_LOW_ANCHOR_MULT.set(lowMultiplier);
        BP_MID_ANCHOR_BP.set(midBattlePower);
        BP_MID_ANCHOR_MULT.set(midMultiplier);
        BP_TARGET_ANCHOR_BP.set(targetBattlePower);
        BP_TARGET_ANCHOR_MULT.set(targetMultiplier);
        BP_MAX_MULTIPLIER.set(cap);
    }

    /**
     * The {@code personalCooldownScope} knob as written: one of
     * {@code AUTO}, {@code ACCOUNT} or {@code CHARACTER}. Kept a String so
     * this package does not depend on the feature package that owns the enum.
     *
     * @return the configured identity name
     */
    public static String personalCooldownScope() {
        return SPEC.isLoaded() ? DB_PERSONAL_COOLDOWN_SCOPE.get() : "AUTO";
    }

    /** Master switch for the quest marker sync; false sends nothing. */
    public static boolean markersEnabled() {
        return !SPEC.isLoaded() || MARKERS_ENABLED.get();
    }

    /** Whether location-less objectives point at their best-known anchor. */
    public static boolean markersShowNonLocationObjectives() {
        return SPEC.isLoaded() && MARKERS_SHOW_NON_LOCATION.get();
    }

    /** Server-thread ticks one player's search may spend per refresh. */
    public static int markersSearchBudgetTicks() {
        return SPEC.isLoaded() ? MARKERS_SEARCH_BUDGET_TICKS.get() : 5;
    }

    /** How long a located target stays cached before a re-search. */
    public static int markersCacheTtlMs() {
        return SPEC.isLoaded() ? MARKERS_CACHE_TTL_MS.get() : 60_000;
    }

    /** How often the tracked quest is re-evaluated, in server ticks. */
    public static int markersRefreshIntervalTicks() {
        return SPEC.isLoaded() ? MARKERS_REFRESH_INTERVAL_TICKS.get() : 40;
    }

    /** Distance in blocks at which a marker reads as arrived. */
    public static double markersArrivalRadiusM() {
        return SPEC.isLoaded() ? MARKERS_ARRIVAL_RADIUS.get() : 6.0D;
    }

    /** Master switch for the cross-dimension route guide. */
    public static boolean routeGuideEnabled() {
        return !SPEC.isLoaded() || ROUTE_GUIDE_ENABLED.get();
    }

    /** Longest pod chain the guide offers before falling back. */
    public static int routeGuideMaxHops() {
        return SPEC.isLoaded() ? ROUTE_GUIDE_MAX_HOPS.get() : 4;
    }

    /** How long a computed route stays cached. */
    public static int routeGuideCacheTtlMs() {
        return SPEC.isLoaded() ? ROUTE_GUIDE_CACHE_TTL_MS.get() : 60_000;
    }

    /** Whether locked destinations may appear in a route. */
    public static boolean routeGuideShowLockedDestinations() {
        return SPEC.isLoaded() && ROUTE_GUIDE_SHOW_LOCKED.get();
    }

    /** Master switch for the DMZ Sparking story-target bridge. */
    public static boolean storyBridgeEnabled() {
        return !SPEC.isLoaded() || STORY_BRIDGE_ENABLED.get();
    }

    /** Whether a present story target replaces the quest marker. */
    public static boolean storyBridgePreferStory() {
        return !SPEC.isLoaded() || STORY_BRIDGE_PREFER_STORY.get();
    }

    /** Master switch for the marker HUD. */
    public static boolean hudEnabled() {
        return !SPEC.isLoaded() || HUD_ENABLED.get();
    }

    /** Size multiplier for the direction arrow. */
    public static double hudArrowScale() {
        return SPEC.isLoaded() ? HUD_ARROW_SCALE.get() : 1.0D;
    }

    /** Whether the target's label is drawn. */
    public static boolean hudShowLabel() {
        return !SPEC.isLoaded() || HUD_SHOW_LABEL.get();
    }

    /** Whether the distance or here line is drawn. */
    public static boolean hudShowDistance() {
        return !SPEC.isLoaded() || HUD_SHOW_DISTANCE.get();
    }

    /** How distances read: {@code blocks} or {@code meters}. */
    public static String hudDistanceUnit() {
        return SPEC.isLoaded() ? HUD_DISTANCE_UNIT.get() : "blocks";
    }

    /** Distance in blocks at which the HUD reads "here". */
    public static double hudArrivalRadiusM() {
        return SPEC.isLoaded() ? HUD_ARRIVAL_RADIUS.get() : 8.0D;
    }

    /** Screen anchor for the marker cluster. */
    public static String hudPosition() {
        return SPEC.isLoaded() ? HUD_POSITION.get() : "top-center";
    }

    /** Master switch for the Xaero waypoint bridge. */
    public static boolean mapXaeroEnabled() {
        return !SPEC.isLoaded() || MAP_XAERO_ENABLED.get();
    }

    /** Xaero waypoint color name for our waypoints. */
    public static String mapWaypointColor() {
        return SPEC.isLoaded() ? MAP_WAYPOINT_COLOR.get() : "gold";
    }

    /** Whether route hops in the player's dimension get waypoints. */
    public static boolean mapHopsAsWaypoints() {
        return !SPEC.isLoaded() || MAP_HOPS_AS_WAYPOINTS.get();
    }

    /** Whether logout drops our waypoints. */
    public static boolean mapClearOnLogout() {
        return !SPEC.isLoaded() || MAP_CLEAR_ON_LOGOUT.get();
    }

    /** Master switch for the radar ball waypoints. */
    public static boolean radarWaypointsEnabled() {
        return !SPEC.isLoaded() || RADAR_ENABLED.get();
    }

    /** Whether balls show while the Earth radar is held. */
    public static boolean radarShowEarth() {
        return !SPEC.isLoaded() || RADAR_SHOW_EARTH.get();
    }

    /** Whether balls show while the Namek radar is held. */
    public static boolean radarShowNamek() {
        return !SPEC.isLoaded() || RADAR_SHOW_NAMEK.get();
    }

    /** Whether balls show while the fused radar is held. */
    public static boolean radarShowFused() {
        return !SPEC.isLoaded() || RADAR_SHOW_FUSED.get();
    }

    /** Xaero waypoint color name for the radar balls. */
    public static String radarColor() {
        return SPEC.isLoaded() ? RADAR_COLOR.get() : "gold";
    }

    /** Client ticks between radar state re-reads. */
    public static int radarRefreshTicks() {
        return SPEC.isLoaded() ? RADAR_REFRESH_TICKS.get() : 1;
    }

    /** Master switch for the prestige feature. */
    public static boolean prestigeEnabled() {
        return !SPEC.isLoaded() || PRESTIGE_ENABLED.get();
    }

    /** Level needed to prestige; 0 = DragonMineZ's configured level cap. */
    public static int prestigeRequiredLevel() {
        return SPEC.isLoaded() ? PRESTIGE_REQUIRED_LEVEL.get() : 0;
    }

    /** Scale multiplier gained per prestige. */
    public static double prestigeScaleBonusPerPrestige() {
        return SPEC.isLoaded() ? PRESTIGE_SCALE_BONUS.get() : 0.1D;
    }

    /** TP multiplier gained per prestige (award-return scaling). */
    public static double prestigeTpBonusPerPrestige() {
        return SPEC.isLoaded() ? PRESTIGE_TP_BONUS.get() : 1.0D;
    }

    /** Form mastery multiplier gained per prestige. */
    public static double prestigeMasteryBonusPerPrestige() {
        return SPEC.isLoaded() ? PRESTIGE_MASTERY_BONUS.get() : 1.0D;
    }

    /** Story reward multiplier gained per prestige. */
    public static double prestigeStoryRewardBonusPerPrestige() {
        return SPEC.isLoaded() ? PRESTIGE_STORY_REWARD_BONUS.get() : 0.5D;
    }

    /** Story difficulty multiplier gained per prestige. */
    public static double prestigeStoryDifficultyIncreasePerPrestige() {
        return SPEC.isLoaded() ? PRESTIGE_STORY_DIFFICULTY_INCREASE.get() : 0.25D;
    }

    /** Whether non-passive skills survive a prestige. */
    public static boolean prestigeKeepSkills() {
        return !SPEC.isLoaded() || PRESTIGE_KEEP_SKILLS.get();
    }

    /** Whether forms and stack forms survive a prestige. */
    public static boolean prestigeKeepForms() {
        return SPEC.isLoaded() && PRESTIGE_KEEP_FORMS.get();
    }

    /** Whether bonus stats clear on prestige. */
    public static boolean prestigeBonusesLost() {
        return !SPEC.isLoaded() || PRESTIGE_BONUSES_LOST.get();
    }

    /** Fraction of distributed stats converted to attribute points. */
    public static double prestigeStatPercentageConvert() {
        return SPEC.isLoaded() ? PRESTIGE_STAT_PERCENTAGE_CONVERT.get() : 0.05D;
    }

    /** Whether story quests reset on prestige. */
    public static boolean prestigeResetQuests() {
        return !SPEC.isLoaded() || PRESTIGE_RESET_QUESTS.get();
    }
}
//?}
