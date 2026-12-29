//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import com.dragonminez.common.init.EntityAttributes;
import com.dragonminez.common.init.MainEffects;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Status;
import com.dragonminez.common.stats.skills.Skills;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.PacketDistributor;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;
import org.bitwisemadness.dragonminezoverhaul.network.SyncSpeedLimitS2C;

/**
 * The SPD speed surface (overhaul issue #1 WP2b): every server tick four
 * attribute modifiers - move, attack, swim and flight - are recomputed
 * from SPD through {@link SpeedRamp}'s curve: raw percent from the
 * reference conversion, soft-cap squeeze, and a sprint-held quadratic
 * ramp above the base cap. Registered at {@code LOWEST} so it runs after
 * DragonMineZ's own stat update (its player tick sits at the default
 * priority); the empty-attack sprint grace arrives through
 * {@code EmptyAttackSprintGraceMixin}.
 *
 * <p>Curve design derived from DragonMineZ-Overhaul by Lirou Mage
 * (GPL-3.0) - see CREDITS.txt. Our tuning lives in
 * {@link OverhaulConfig}'s {@code speed} section. The modifiers ride
 * vanilla's attribute sync; the client mirror
 * ({@code SpeedRevampClientEvents}) keeps the ramp and the combat grace
 * local so fluid-running and sprint restore feel immediate.</p>
 */
public final class SpeedRevampEvents {

    /** Stable modifier id: the SPD movement bonus. */
    public static final UUID MOVE_UUID =
            UUID.fromString("5f1d0a3e-9c47-4b2a-8e6d-1a2b3c4d5e6f");
    /** Stable modifier id: the SPD attack-speed bonus. */
    public static final UUID ATTACK_UUID =
            UUID.fromString("6a2e1b4f-8d56-4c31-9f7e-2b3c4d5e6f70");
    /** Stable modifier id: the SPD swim-speed bonus. */
    public static final UUID SWIM_UUID =
            UUID.fromString("7b3f2c50-9e67-4d42-8a8f-3c4d5e6f7081");
    /** Stable modifier id: the SPD flight-speed bonus. */
    public static final UUID FLY_UUID =
            UUID.fromString("9d5b4e72-b089-4f64-8c01-5e6f70819203");

    /**
     * Player-data key of the empty-attack sprint grace: DMZ's attack
     * request writes {@link #ATTACK_GRACE_TICKS} on an empty swing and
     * drops it the moment the swing connects.
     */
    public static final String ATTACK_GRACE_TAG =
            "dragonminez_overhaul.empty_attack_sprint_grace";
    /** Ticks an empty swing keeps the ramp counting as sprinting (WP2b). */
    public static final int ATTACK_GRACE_TICKS = 8;

    private static final String MOVE_NAME = "dragonminez_overhaul.spd_movement";
    private static final String ATTACK_NAME = "dragonminez_overhaul.spd_attack";
    private static final String SWIM_NAME = "dragonminez_overhaul.spd_swim";
    private static final String FLY_NAME = "dragonminez_overhaul.spd_flight";

    /** Search flight only counts as fast while clearly moving (DMZ's own bar). */
    private static final double SEARCH_FAST_FLIGHT_THRESHOLD_SQR = 0.55D * 0.55D;

    private static final Map<UUID, RampState> RAMP = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FLIGHT_RAMP = new ConcurrentHashMap<>();

    private SpeedRevampEvents() {
    }

    /** Per-player ramp progress (ticks spent sprinting toward the cap). */
    private static final class RampState {
        private int ticks;
    }

    /**
     * Server tick (END phase, {@code LOWEST} priority): recompute every
     * SPD modifier after DragonMineZ's own stat updates for the tick,
     * then apply the sprint-exhaustion extra.
     *
     * @param event the player tick
     */
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElse(null);
        if (data == null || !data.getStatus().isHasCreatedCharacter()) {
            clear(player);
            return;
        }
        applySpeedRevamp(player, data);
        suppressSprintExhaustion(player);
    }

    /**
     * Computes and applies the four SPD modifiers for one player.
     * Public so the gametest can drive it without waiting for a tick.
     *
     * @param player the player receiving the modifiers
     * @param data their stats
     */
    public static void applySpeedRevamp(Player player, StatsData data) {
        if (!OverhaulConfig.speedEnabled()) {
            clear(player);
            return;
        }
        AttributeInstance moveSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
        AttributeInstance swimSpeed = player.getAttribute(ForgeMod.SWIM_SPEED.get());
        if (moveSpeed == null || attackSpeed == null || swimSpeed == null) {
            return;
        }

        int spd = data.getStats().getStrikePower();
        int str = data.getStats().getStrength();
        double reference = OverhaulConfig.speedReferenceValue();
        double referenceBonus = OverhaulConfig.speedReferenceBonus();
        double overflow = OverhaulConfig.speedOverflowEfficiency();
        double strPercent = SpeedRamp.scaledBonusPercent(str, reference, referenceBonus);

        // Ramp: builds while sprinting (an empty swing's grace counts),
        // decays otherwise; the sprint skill shortens the full ramp.
        boolean sprinting = countsAsSprintingForRamp(player);
        int effectiveTicks = effectiveRampTicks(data);
        RampState state = RAMP.computeIfAbsent(player.getUUID(), ignored -> new RampState());
        state.ticks = SpeedRamp.stepRamp(state.ticks, sprinting, effectiveTicks,
                OverhaulConfig.speedRampDecay());

        // Movement: raw -> soft cap -> sprint ramp, then the player's
        // own limit (WP4) takes its share of the positive bonus.
        double moveBonus = movementBonusPercent(player, data, state.ticks, sprinting);
        setModifier(moveSpeed, MOVE_UUID, MOVE_NAME, moveBonus / 100.0D);

        // Fluid running rides the same total speed (WP2d).
        FluidRun.apply(player, 100.0D + moveBonus);

        // Swim: the SPD/STR average, soft-capped; no sprint ramp.
        double rawSwim = SpeedRamp.scaledBonusPercent((spd + str) / 2.0D,
                reference, referenceBonus) * OverhaulConfig.speedSwimMultiplier();
        double swimBonus = applyLimit(player, SpeedRamp.softCap(rawSwim,
                OverhaulConfig.speedSwimSoftCap() * SpeedCurves.weightFactor(player),
                overflow));
        setModifier(swimSpeed, SWIM_UUID, SWIM_NAME, swimBonus / 100.0D);

        // Attack: SPD minus half STR (heavy hitters swing slower), floored.
        if (OverhaulConfig.speedAttackChange()) {
            double attackBonus = SpeedRamp.attackBonusPercent(
                    SpeedRamp.scaledBonusPercent(spd, reference, referenceBonus),
                    strPercent,
                    OverhaulConfig.speedAttackMeleeDecrease(),
                    OverhaulConfig.speedAttackMaxDecrease());
            setModifier(attackSpeed, ATTACK_UUID, ATTACK_NAME, attackBonus / 100.0D);
        } else {
            attackSpeed.removeModifier(ATTACK_UUID);
        }

        // Flight: the fourth channel, gated on DragonMineZ's fly effect.
        applyFlightRevamp(player, data);
    }

    /**
     * The movement-channel curve, shared by the server engine and the
     * client mirror: SPD percent, movement multiplier, gravity-scaled
     * soft cap, gravity-scaled base cap through the sprint ramp, then
     * the player's radial limit.
     *
     * @param player the bonus holder
     * @param data their stats
     * @param rampTicks their current ramp ticks
     * @param canKeepRamp whether the ramp may open above the base cap
     * @return the movement bonus percent
     */
    public static double movementBonusPercent(Player player, StatsData data,
                                              int rampTicks, boolean canKeepRamp) {
        double reference = OverhaulConfig.speedReferenceValue();
        double referenceBonus = OverhaulConfig.speedReferenceBonus();
        double spdPercent = SpeedRamp.scaledBonusPercent(
                data.getStats().getStrikePower(), reference, referenceBonus);
        double weight = SpeedCurves.weightFactor(player);
        double progress = SpeedRamp.progress(rampTicks, effectiveRampTicks(data));
        double rawMove = spdPercent * OverhaulConfig.speedMovementMultiplier();
        double cappedMove = SpeedRamp.softCap(rawMove,
                OverhaulConfig.speedMovementSoftCap() * weight,
                OverhaulConfig.speedOverflowEfficiency());
        return applyLimit(player, SpeedRamp.ramped(cappedMove,
                OverhaulConfig.speedBaseCapPercent() * weight, progress, canKeepRamp));
    }

    /**
     * The flight channel (WP2b): while DragonMineZ's fly effect is on,
     * SPD paired with the ki power stat drives the {@code FLY_SPEED}
     * attribute through the mode multiplier, soft cap and the
     * fast-flight ramp. DragonMineZ's own flight code reads this
     * attribute on both sides, so the modifier is the whole seam.
     *
     * @param player the flying player
     * @param data their stats
     */
    private static void applyFlightRevamp(Player player, StatsData data) {
        AttributeInstance flySpeed = player.getAttribute(EntityAttributes.FLY_SPEED.get());
        if (flySpeed == null) {
            return;
        }
        UUID playerId = player.getUUID();
        if (!player.hasEffect(MainEffects.FLY.get())) {
            flySpeed.removeModifier(FLY_UUID);
            FLIGHT_RAMP.remove(playerId);
            return;
        }

        boolean combatFlight = data.getStatus().getFlightMode() == Status.FLIGHT_COMBAT;
        boolean aura = isFastFlightAuraActive(player, data, combatFlight);
        int effectiveTicks = effectiveRampTicks(data);
        int flightTicks = FLIGHT_RAMP.getOrDefault(playerId, 0);
        flightTicks = SpeedRamp.stepRamp(flightTicks, aura, effectiveTicks,
                OverhaulConfig.speedRampDecay());
        FLIGHT_RAMP.put(playerId, flightTicks);

        double reference = OverhaulConfig.speedReferenceValue();
        double referenceBonus = OverhaulConfig.speedReferenceBonus();
        double paired = SpeedRamp.scaledBonusPercent(
                (data.getStats().getStrikePower() + data.getStats().getKiPower()) / 2.0D,
                reference, referenceBonus);
        double multiplier = combatFlight
                ? OverhaulConfig.speedFlightMultiplier()
                : OverhaulConfig.speedSearchFlightMultiplier();
        double weight = SpeedCurves.weightFactor(player);
        double rawFlight = paired * multiplier;
        double cappedFlight = SpeedRamp.softCap(rawFlight,
                OverhaulConfig.speedFlightSoftCap() * weight,
                OverhaulConfig.speedOverflowEfficiency());
        double progress = SpeedRamp.progress(flightTicks, effectiveTicks);
        double flightBonus = applyLimit(player, SpeedRamp.ramped(cappedFlight,
                OverhaulConfig.speedFlightBaseCapPercent() * weight, progress, true));
        setModifier(flySpeed, FLY_UUID, FLY_NAME, flightBonus / 100.0D);
    }

    /**
     * Mirrors DragonMineZ's fast-flight aura for the ramp: the fly
     * skill must be active and the player sprinting - combat flight
     * always counts, search flight only above DMZ's own speed bar.
     *
     * @param player the flying player
     * @param data their stats
     * @param combatFlight whether combat flight mode is active
     * @return whether the flight ramp builds this tick
     */
    private static boolean isFastFlightAuraActive(Player player, StatsData data,
                                                  boolean combatFlight) {
        if (!data.getSkills().isSkillActive("fly") || !player.isSprinting()) {
            return false;
        }
        return combatFlight
                || player.getDeltaMovement().lengthSqr() > SEARCH_FAST_FLIGHT_THRESHOLD_SQR;
    }

    /**
     * Whether this tick counts as ramping: sprinting counts (and eats
     * any grace left by an empty swing); otherwise the grace counts and
     * ticks down. The grace keeps a swing from breaking the ramp while
     * the client corrects its sprint state (WP2b, 8-tick window).
     *
     * @param player the player
     * @return whether the ramp builds this tick
     */
    private static boolean countsAsSprintingForRamp(Player player) {
        if (player.isSprinting()) {
            markAttackGrace(player, false);
            return true;
        }
        int grace = attackGraceTicks(player);
        if (grace <= 0) {
            return false;
        }
        player.getPersistentData().putInt(ATTACK_GRACE_TAG, grace - 1);
        return true;
    }

    /**
     * Starts or drops the empty-attack sprint grace (called by
     * {@code EmptyAttackSprintGraceMixin} on DMZ's attack request).
     *
     * @param player the player
     * @param grace true to start the {@link #ATTACK_GRACE_TICKS} grace,
     *     false to drop it (the swing connected)
     */
    public static void markAttackGrace(Player player, boolean grace) {
        if (grace) {
            player.getPersistentData().putInt(ATTACK_GRACE_TAG, ATTACK_GRACE_TICKS);
        } else {
            player.getPersistentData().remove(ATTACK_GRACE_TAG);
        }
    }

    /**
     * @param player the player
     * @return the grace ticks left (gametest/inspection hook)
     */
    public static int attackGraceTicks(Player player) {
        return player.getPersistentData().getInt(ATTACK_GRACE_TAG);
    }

    /**
     * Stops vanilla sprint hunger drain while the sprint-exhaustion
     * extra is on: movement balance comes from SPD instead (WP2b).
     *
     * @param player the player
     */
    public static void suppressSprintExhaustion(Player player) {
        if (OverhaulConfig.speedSprintExhaustionSuppression() && player.isSprinting()
                && player.getFoodData().getExhaustionLevel() > 0.0F) {
            player.getFoodData().setExhaustion(0.0F);
        }
    }

    /**
     * The ramp length in ticks for this player: the configured base,
     * shortened up to 50% by an active sprint skill (level 10), or the
     * plain base while the skill is off/unusable.
     *
     * @param data the player's stats
     * @return the ticks a full ramp takes
     */
    public static int effectiveRampTicks(StatsData data) {
        int base = OverhaulConfig.speedRampTicks();
        Skills skills = data.getSkills();
        int level = skills.getSkillLevel("sprint");
        if (level <= 0 || !skills.isSkillActive("sprint")
                || data.getResources().getPowerRelease() < 5
                || data.getStatus().isStunned()) {
            return base;
        }
        int cappedLevel = Math.min(10, level);
        return Math.max(1, (int) Math.ceil(base * (1.0D - cappedLevel * 0.05D)));
    }

    /**
     * @param player the player
     * @return the current ramp ticks (gametest/inspection hook)
     */
    public static int currentRampTicks(Player player) {
        RampState state = RAMP.get(player.getUUID());
        return state == null ? 0 : state.ticks;
    }

    /**
     * @param player the player
     * @return the current fast-flight ramp ticks (gametest hook)
     */
    public static int currentFlightRampTicks(Player player) {
        return FLIGHT_RAMP.getOrDefault(player.getUUID(), 0);
    }

    /** Drops ramp state when a player leaves or respawns. */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        RAMP.remove(event.getEntity().getUUID());
        FLIGHT_RAMP.remove(event.getEntity().getUUID());
        clear(event.getEntity());
    }

    /** The respawned entity is a fresh body: drop the stale ramp state. */
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        RAMP.remove(event.getEntity().getUUID());
        FLIGHT_RAMP.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) {
            syncLimit(player);
        }
    }

    /** A new body inherits the governor from the original (WP4). */
    public static void onPlayerClone(PlayerEvent.Clone event) {
        SpeedLimitState.copy(event.getOriginal(), event.getEntity());
    }

    /** The first join carries the stored limit to the fresh client. */
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncLimit(player);
        }
    }

    /**
     * Sends the server's stored limit to one player's client mirror.
     *
     * @param player the player to sync
     */
    private static void syncLimit(ServerPlayer player) {
        OverhaulNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncSpeedLimitS2C(SpeedLimitState.get(player)));
    }

    /**
     * The movement-limit factor (WP4): the player's self-imposed
     * limit scales the positive bonuses the speed surface grants -
     * derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0), see
     * CREDITS.txt. Disabled (or no limit held) means untouched.
     *
     * @param player the bonus holder
     * @param bonus the soft-capped bonus percent
     * @return the bonus the limit allows through
     */
    private static double applyLimit(Player player, double bonus) {
        if (!OverhaulConfig.speedLimitEnabled()) {
            return bonus;
        }
        return Math.max(0.0D, bonus) * SpeedLimitState.get(player) / 100.0D;
    }

    private static void setModifier(AttributeInstance instance, UUID id, String name,
                                    double value) {
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null && Math.abs(existing.getAmount() - value) < 1.0E-9D) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(id);
        }
        instance.addPermanentModifier(
                new AttributeModifier(id, name, value, AttributeModifier.Operation.MULTIPLY_BASE));
    }

    private static void clear(Player player) {
        AttributeInstance moveSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (moveSpeed != null) {
            moveSpeed.removeModifier(MOVE_UUID);
        }
        AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attackSpeed != null) {
            attackSpeed.removeModifier(ATTACK_UUID);
        }
        AttributeInstance swimSpeed = player.getAttribute(ForgeMod.SWIM_SPEED.get());
        if (swimSpeed != null) {
            swimSpeed.removeModifier(SWIM_UUID);
        }
        AttributeInstance flySpeed = player.getAttribute(EntityAttributes.FLY_SPEED.get());
        if (flySpeed != null) {
            flySpeed.removeModifier(FLY_UUID);
        }
        RAMP.remove(player.getUUID());
        FLIGHT_RAMP.remove(player.getUUID());
        markAttackGrace(player, false);
    }
}
//?}
