//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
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
 * The SPD speed surface (overhaul issue #1 WP2b): every server tick SPD
 * drives movement, attack and swim speed through {@link SpeedRamp}'s
 * curve - raw percent from the reference conversion, soft-cap squeeze,
 * and a sprint-held quadratic ramp above the base cap.
 *
 * <p>Curve design derived from DragonMineZ-Overhaul by Lirou Mage
 * (GPL-3.0) - see CREDITS.txt. Our tuning lives in
 * {@link OverhaulConfig}'s {@code speed} section. Server-side only: the
 * modifiers ride vanilla's attribute sync, so the client sees the result
 * without a mirror tick.</p>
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

    private static final String MOVE_NAME = "dragonminez_overhaul.spd_movement";
    private static final String ATTACK_NAME = "dragonminez_overhaul.spd_attack";
    private static final String SWIM_NAME = "dragonminez_overhaul.spd_swim";

    private static final Map<UUID, RampState> RAMP = new ConcurrentHashMap<>();

    private SpeedRevampEvents() {
    }

    /** Per-player ramp progress (ticks spent sprinting toward the cap). */
    private static final class RampState {
        private int ticks;
    }

    /**
     * Server tick (END phase): recompute every SPD modifier after DMZ's
     * own stat updates for the tick.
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
    }

    /**
     * Computes and applies the three SPD modifiers for one player.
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
        double spdPercent = SpeedRamp.scaledBonusPercent(spd, reference, referenceBonus);
        double strPercent = SpeedRamp.scaledBonusPercent(str, reference, referenceBonus);

        // Ramp: builds while sprinting, decays otherwise; the sprint skill
        // (active, levelled, power release ready, not stunned) shortens it.
        boolean sprinting = player.isSprinting();
        int effectiveTicks = effectiveRampTicks(data);
        RampState state = RAMP.computeIfAbsent(player.getUUID(), ignored -> new RampState());
        if (sprinting) {
            state.ticks = Math.min(effectiveTicks, state.ticks + 1);
        } else {
            state.ticks = Math.max(0, state.ticks - OverhaulConfig.speedRampDecay());
        }
        double progress = SpeedRamp.progress(state.ticks, effectiveTicks);
        // Weight/gravity shave the caps (WP2c): the heavier the load,
        // the less of the curve is reachable.
        double weight = SpeedCurves.weightFactor(player);
        double baseCap = OverhaulConfig.speedBaseCapPercent() * weight;

        // Movement: raw -> soft cap -> sprint ramp, then the player's
        // own limit (WP4) takes its share of the positive bonus.
        double rawMove = spdPercent * OverhaulConfig.speedMovementMultiplier();
        double cappedMove = SpeedRamp.softCap(rawMove,
                OverhaulConfig.speedMovementSoftCap() * weight, overflow);
        double moveBonus = applyLimit(player, SpeedRamp.ramped(cappedMove,
                baseCap, progress, sprinting));
        setModifier(moveSpeed, MOVE_UUID, MOVE_NAME, moveBonus / 100.0D);

        // Fluid running rides the same total speed (WP2d).
        FluidRun.apply(player, 100.0D + moveBonus);

        // Swim: the SPD/STR average, soft-capped; no sprint ramp.
        double rawSwim = SpeedRamp.scaledBonusPercent((spd + str) / 2.0D,
                reference, referenceBonus) * OverhaulConfig.speedSwimMultiplier();
        double swimBonus = applyLimit(player, SpeedRamp.softCap(rawSwim,
                OverhaulConfig.speedSwimSoftCap() * weight, overflow));
        setModifier(swimSpeed, SWIM_UUID, SWIM_NAME, swimBonus / 100.0D);

        // Attack: SPD minus half STR (heavy hitters swing slower), floored.
        if (OverhaulConfig.speedAttackChange()) {
            double attackBonus = SpeedRamp.attackBonusPercent(spdPercent, strPercent,
                    OverhaulConfig.speedAttackMeleeDecrease(),
                    OverhaulConfig.speedAttackMaxDecrease());
            setModifier(attackSpeed, ATTACK_UUID, ATTACK_NAME, attackBonus / 100.0D);
        } else {
            attackSpeed.removeModifier(ATTACK_UUID);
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

    /** Drops ramp state when a player leaves or respawns. */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        RAMP.remove(event.getEntity().getUUID());
        clear(event.getEntity());
    }

    /** The respawned entity is a fresh body: drop the stale ramp state. */
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        RAMP.remove(event.getEntity().getUUID());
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
        RAMP.remove(player.getUUID());
    }
}
//?}
