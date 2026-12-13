//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * Fluid running (overhaul issue #1 WP2d): a player fast enough on the
 * SPD curve skims across water and lava instead of sinking - sprinting
 * only, above the configured total-speed threshold, with the surface
 * found under the feet. Server-side mechanics (authoritative position
 * and motion) plus step particles/sounds every 0.6 blocks travelled.
 * Design derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) -
 * see CREDITS.txt.
 */
public final class FluidRun {

    /** Horizontal distance between step effects. */
    private static final double STEP_DISTANCE = 0.6D;
    /** How far below the feet a runnable surface may sit. */
    private static final double SURFACE_SEARCH_BELOW = 0.35D;
    /** Height window above the surface where skimming counts. */
    private static final double SURFACE_ABOVE = 0.4D;
    private static final double SURFACE_BELOW = 0.08D;

    private static final Map<UUID, VisualState> VISUALS = new ConcurrentHashMap<>();

    private FluidRun() {
    }

    /** Tracks step-effect spacing per player. */
    private static final class VisualState {
        private double lastX;
        private double lastZ;
        private double stepDistance;

        private VisualState(double x, double z) {
            this.lastX = x;
            this.lastZ = z;
        }
    }

    /**
     * Attempts to keep the player on the fluid surface (server tick,
     * after the speed modifiers are applied).
     *
     * @param player the sprinting player
     * @param totalSpeedPercent their total speed percent (100 = base)
     */
    public static void apply(Player player, double totalSpeedPercent) {
        if (skip(player, totalSpeedPercent)) {
            clear(player);
            return;
        }
        BlockPos fluidPos = findSurface(player);
        if (fluidPos == null) {
            clear(player);
            return;
        }
        Level level = player.level();
        FluidState fluidState = level.getFluidState(fluidPos);
        double surfaceY = fluidPos.getY() + fluidState.getHeight(level, fluidPos);
        double playerY = player.getY();
        if (playerY < surfaceY - SURFACE_BELOW || playerY > surfaceY + SURFACE_ABOVE) {
            clear(player);
            return;
        }
        Vec3 movement = player.getDeltaMovement();
        if (movement.y < 0.0D) {
            player.setDeltaMovement(movement.x, 0.0D, movement.z);
        }
        if (playerY < surfaceY) {
            player.setPos(player.getX(), surfaceY, player.getZ());
        }
        player.setOnGround(true);
        player.fallDistance = 0.0F;
        emitStepEffects(player, fluidState, surfaceY);
    }

    /**
     * @param player the player
     * @return whether this player currently has skim state (gametest hook)
     */
    public static boolean hasVisuals(Player player) {
        return VISUALS.containsKey(player.getUUID());
    }

    /** Drops all skim state (logout/respawn cleanup hook). */
    public static void clearAll() {
        VISUALS.clear();
    }

    // All the "not skimming right now" reasons in one place (also
    // keeps apply's complexity inside the checkstyle budget).
    private static boolean skip(Player player, double totalSpeedPercent) {
        return !OverhaulConfig.speedFluidRunEnabled()
                || totalSpeedPercent < OverhaulConfig.speedFluidRunThreshold()
                || !player.isSprinting()
                || player.isShiftKeyDown()
                || player.isSwimming()
                || player.isPassenger();
    }
    private static BlockPos findSurface(Player player) {
        Level level = player.level();
        BlockPos feet = BlockPos.containing(
                player.getX(), player.getY() - 0.05D, player.getZ());
        if (isRunnableFluid(level, feet)) {
            return feet;
        }
        BlockPos lower = BlockPos.containing(
                player.getX(), player.getY() - SURFACE_SEARCH_BELOW, player.getZ());
        return isRunnableFluid(level, lower) ? lower : null;
    }

    // Only real water or lava fluid states count as runnable surfaces.
    private static boolean isRunnableFluid(Level level, BlockPos pos) {
        FluidState state = level.getFluidState(pos);
        return !state.isEmpty() && (state.is(FluidTags.WATER) || state.is(FluidTags.LAVA));
    }

    private static void emitStepEffects(Player player, FluidState fluidState,
                                        double surfaceY) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        VisualState state = VISUALS.computeIfAbsent(player.getUUID(),
                ignored -> new VisualState(player.getX(), player.getZ()));
        double dx = player.getX() - state.lastX;
        double dz = player.getZ() - state.lastZ;
        state.lastX = player.getX();
        state.lastZ = player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (!Double.isFinite(distance) || distance <= 0.001D) {
            return;
        }
        state.stepDistance += distance;
        if (state.stepDistance < STEP_DISTANCE) {
            return;
        }
        state.stepDistance %= STEP_DISTANCE;
        boolean lava = fluidState.is(FluidTags.LAVA);
        BlockState particleState = lava
                ? Blocks.LAVA.defaultBlockState() : Blocks.WATER.defaultBlockState();
        SoundEvent sound = lava
                ? SoundEvents.POINTED_DRIPSTONE_DRIP_LAVA
                : SoundEvents.POINTED_DRIPSTONE_DRIP_WATER;
        float pitch = lava ? 0.85F : 1.15F;
        serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                        particleState), player.getX(), surfaceY + 0.04D, player.getZ(),
                8, player.getBbWidth() * 0.35D, 0.02D,
                player.getBbWidth() * 0.35D, 0.03D);
        serverLevel.playSound(null, player.getX(), surfaceY, player.getZ(),
                sound, SoundSource.PLAYERS, 0.45F, pitch);
    }

    private static void clear(Player player) {
        if (!player.level().isClientSide()) {
            VISUALS.remove(player.getUUID());
        }
    }
}
//?}
