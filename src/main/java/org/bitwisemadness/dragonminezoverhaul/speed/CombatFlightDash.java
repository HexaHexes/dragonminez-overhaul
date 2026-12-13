//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import com.dragonminez.common.config.CombatConfig;
import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.init.MainEffects;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.StatsSyncS2C;
import com.dragonminez.common.network.S2C.TriggerAnimationS2C;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Cooldowns;
import com.dragonminez.common.stats.character.Status;
import com.dragonminez.common.util.ComboManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.DashImpulseS2C;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;

/**
 * The combat-flight double dash (overhaul issue #1 WP2e): while combat
 * flight is active and the first dash is on cooldown, a second dash
 * input bursts forward - distance scales with the movement-speed
 * attribute, a ki cost from DMZ's baseline drain is paid, both dash
 * cooldowns start, and the client gets an explicit impulse signal.
 * Design derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) -
 * see CREDITS.txt. The lock-on rush variant is deliberately not
 * absorbed (their subsystem); this is the plain impulse dash.
 */
public final class CombatFlightDash {

    private CombatFlightDash() {
    }

    /**
     * Attempts the combat-flight double dash.
     *
     * @param player the dashing player (server side)
     * @param zInput forward input (-1..1)
     * @param xInput strafe input (-1..1)
     * @param data their stats
     * @return true when the input was consumed (dash happened, or the
     *     player is in a state where the dash is intentionally inert)
     */
    public static boolean tryDoubleDash(Player player, float zInput, float xInput,
                                        StatsData data) {
        if (!ready(player, data)) {
            return false;
        }
        if (player.hasEffect(MainEffects.STUN.get()) || data.getStatus().isStunned()) {
            return true;
        }
        Cooldowns cooldowns = data.getCooldowns();
        boolean doubleDash = cooldowns.hasCooldown(Cooldowns.DASH_ACTIVE)
                && !cooldowns.hasCooldown(Cooldowns.DOUBLEDASH_CD);
        if (!doubleDash) {
            return true;
        }
        return execute(player, zInput, xInput, data, ConfigManager.getCombatConfig());
    }

    // All the "is this dash even applicable" gates in one place (also
    // keeps tryDoubleDash inside the checkstyle complexity budget).
    private static boolean ready(Player player, StatsData data) {
        if (!OverhaulConfig.speedEnabled() || player == null || data == null
                || !data.getStatus().isHasCreatedCharacter()) {
            return false;
        }
        if (!data.getSkills().isSkillActive("fly")
                || data.getStatus().getFlightMode() != Status.FLIGHT_COMBAT) {
            return false;
        }
        return !ComboManager.canTeleport(player.getUUID())
                && !isPerfectEvasionWindow(data);
    }

    private static boolean execute(Player player, float zInput, float xInput,
                                   StatsData data, CombatConfig config) {
        boolean passive = player.isCreative() || player.isSpectator();
        int kiCost = passive ? 0
                : (int) Math.ceil(config.getBaselineFormDrain() * 0.25D);
        double distance = groundDashDistance(player);
        if (!passive && (data.getResources().getCurrentEnergy() < kiCost
                || player.getFoodData().getFoodLevel() <= 3)) {
            return true;
        }
        if (kiCost > 0) {
            data.getResources().removeEnergy(kiCost);
        }
        applyMotion(player, zInput, xInput, distance);
        applyCooldownsAndEffects(player, data, config);
        if (player instanceof ServerPlayer serverPlayer) {
            notifyClientImpulse(serverPlayer, xInput, zInput, data);
            NetworkHandler.sendToTrackingEntityAndSelf(
                    new StatsSyncS2C(serverPlayer), serverPlayer);
        }
        sendDashAnimation(player, xInput, zInput);
        return true;
    }

    /**
     * Sends the impulse signal when a combat-flight dash completes
     * (the mixin's post-grant hook; re-checks the state itself).
     *
     * @param player the dashing player
     * @param xInput strafe input
     * @param zInput forward input
     * @param data their stats
     */
    public static void notifyClientImpulse(ServerPlayer player, float xInput,
                                           float zInput, StatsData data) {
        if (player == null || data == null
                || !data.getSkills().isSkillActive("fly")
                || data.getStatus().getFlightMode() != Status.FLIGHT_COMBAT) {
            return;
        }
        OverhaulNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new DashImpulseS2C(directionFromInput(xInput, zInput)));
    }

    /**
     * The dash distance: the movement-speed attribute scales a 4-block
     * base, doubled dashes go half again as far.
     *
     * @param player the dashing player
     * @return the distance in blocks
     */
    public static double groundDashDistance(Player player) {
        double movementScale = player.getAttributeValue(
                net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                / 0.1D;
        return 4.0D * movementScale * 1.5D;
    }

    /**
     * @param xInput strafe input
     * @param zInput forward input
     * @return the impulse direction id (0 forward, 1 back, 2 left, 3 right)
     */
    public static int directionFromInput(float xInput, float zInput) {
        if (zInput > 0.0F) {
            return 0;
        }
        if (zInput < 0.0F) {
            return 1;
        }
        if (xInput < 0.0F) {
            return 2;
        }
        if (xInput > 0.0F) {
            return 3;
        }
        return 0;
    }

    private static void applyMotion(Player player, float zInput, float xInput,
                                    double distance) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        Vec3 right = forward.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
        Vec3 direction = forward.scale(zInput).add(right.scale(xInput));
        if (direction.lengthSqr() <= 1.0E-6D) {
            direction = forward;
        } else {
            direction = direction.normalize();
        }
        Vec3 current = player.getDeltaMovement();
        double serverSpeed = player.getPersistentData().getDouble("dmz_server_speed");
        double speedBase = Math.max(current.length(), serverSpeed);
        double dashSpeed = Math.min(3.8D,
                Math.max(0.55D, distance * 0.3D + speedBase * 2.5D));
        Vec3 dash = direction.scale(dashSpeed);
        player.setDeltaMovement(current.x + dash.x, 0.0D, current.z + dash.z);
        player.fallDistance = 0.0F;
        player.hasImpulse = true;
    }

    private static void applyCooldownsAndEffects(Player player, StatsData data,
                                                 CombatConfig config) {
        int dashTicks = config.getDashCooldownSeconds() * 20;
        int doubleDashTicks = config.getDoubleDashCooldownSeconds() * 20;
        Cooldowns cooldowns = data.getCooldowns();
        cooldowns.setCooldown(Cooldowns.DASH_CD, dashTicks);
        cooldowns.setCooldown(Cooldowns.DOUBLEDASH_CD, doubleDashTicks);
        cooldowns.removeCooldown(Cooldowns.DASH_ACTIVE);
        player.addEffect(new MobEffectInstance(MainEffects.DOUBLEDASH_CD.get(),
                doubleDashTicks, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MainEffects.DASH_CD.get(),
                dashTicks, 0, false, false, true));
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.POOF, player.getX(),
                    player.getY() + 0.5D, player.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5F,
                1.5F + player.getRandom().nextFloat() * 0.3F);
    }

    private static void sendDashAnimation(Player player, float xInput, float zInput) {
        int variant = directionFromInput(xInput, zInput) + 4;
        NetworkHandler.sendToTrackingEntityAndSelf(
                new TriggerAnimationS2C(player.getUUID(),
                        TriggerAnimationS2C.AnimationType.DASH, variant, player.getId()),
                player);
    }

    private static boolean isPerfectEvasionWindow(StatsData data) {
        CombatConfig config = ConfigManager.getCombatConfig();
        if (!config.getEnablePerfectEvasion()) {
            return false;
        }
        long lastHurt = data.getStatus().getLastHurtTime();
        return lastHurt > 0L
                && System.currentTimeMillis() - lastHurt <= config.getPerfectEvasionWindowMs();
    }
}
//?}
