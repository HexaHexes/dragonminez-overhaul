//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.common.combat.util.Minecraft_DMZ;
import com.dragonminez.client.events.DMZClientEvent;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.speed.FluidRun;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRamp;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRevampEvents;

/**
 * The SPD ramp's client mirror (overhaul issue #1 WP2b): mirrors the
 * server's sprint-held ramp locally, restores sprint after an empty
 * swing (8-tick grace), and holds it down for 8 ticks after a real hit
 * - so fluid-running and sprint feel immediate between server updates.
 * Design derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) -
 * see CREDITS.txt.
 *
 * <p>Registered through the client-only bus subscriber annotation, so a
 * dedicated server never loads this class.</p>
 */
@Mod.EventBusSubscriber(modid = DragonMineZOverhaul.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpeedRevampClientEvents {

    /** Ticks an empty swing keeps local sprint alive (the server grace's mirror). */
    private static final int EMPTY_ATTACK_SPRINT_GRACE_TICKS =
            SpeedRevampEvents.ATTACK_GRACE_TICKS;
    /** Ticks a connected hit blocks the local sprint restore. */
    private static final int ENTITY_HIT_SPRINT_CANCEL_TICKS =
            SpeedRevampEvents.ATTACK_GRACE_TICKS;

    private static int rampTicks;
    private static int emptyAttackGraceTicks;
    private static int entityHitCancelTicks;
    private static boolean wasSprinting;

    private SpeedRevampClientEvents() {
    }

    /**
     * Client tick (END phase): step the local ramp, feed the grace
     * counters, and skim fluids on the mirrored total speed.
     *
     * @param event the client tick
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!OverhaulConfig.speedEnabled() || player == null
                || minecraft.level == null) {
            resetRampState();
            return;
        }
        StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player)
                .resolve()
                .orElse(null);
        if (data == null || !data.getStatus().isHasCreatedCharacter()) {
            resetRampState();
            return;
        }

        boolean sprintingForRamp = player.isSprinting();
        if (!sprintingForRamp && shouldRestoreSprintAfterEmptyAttack(minecraft, player)) {
            player.setSprinting(true);
            sprintingForRamp = true;
        }

        rampTicks = SpeedRamp.stepRamp(rampTicks, sprintingForRamp,
                SpeedRevampEvents.effectiveRampTicks(data),
                OverhaulConfig.speedRampDecay());
        if (emptyAttackGraceTicks > 0) {
            emptyAttackGraceTicks--;
        }
        if (entityHitCancelTicks > 0) {
            entityHitCancelTicks--;
        }
        wasSprinting = sprintingForRamp;

        double moveBonus = SpeedRevampEvents.movementBonusPercent(
                player, data, rampTicks, sprintingForRamp);
        FluidRun.apply(player, 100.0D + moveBonus);
    }

    /**
     * DMZ's own melee target result: empty swings earn the grace, real
     * hits cancel sprint for the cancel window instead.
     *
     * @param event the attack hit carrying the resolved targets
     */
    @SubscribeEvent
    public static void onPlayerAttackHit(DMZClientEvent.PlayerAttackHit event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.getPlayer() == null || event.getPlayer() != player) {
            return;
        }
        if (event.getTargets().isEmpty()) {
            if (wasSprinting || player.isSprinting()) {
                emptyAttackGraceTicks = EMPTY_ATTACK_SPRINT_GRACE_TICKS;
            }
            return;
        }
        emptyAttackGraceTicks = 0;
        entityHitCancelTicks = ENTITY_HIT_SPRINT_CANCEL_TICKS;
        player.setSprinting(false);
    }

    // Empty swings only restore sprint while the player still means to run.
    private static boolean shouldRestoreSprintAfterEmptyAttack(Minecraft minecraft,
                                                               LocalPlayer player) {
        if (!wasSprinting || entityHitCancelTicks > 0 || !isTryingToRun(player)) {
            return false;
        }
        boolean attackIsActive = minecraft.options.keyAttack.isDown();
        if (minecraft instanceof Minecraft_DMZ dmzMinecraft) {
            attackIsActive = attackIsActive || dmzMinecraft.getSwingProgress() < 0.98F;
        }
        if (!attackIsActive) {
            return false;
        }
        if (emptyAttackGraceTicks <= 0) {
            emptyAttackGraceTicks = EMPTY_ATTACK_SPRINT_GRACE_TICKS;
        }
        return true;
    }

    private static boolean isTryingToRun(LocalPlayer player) {
        return player.input != null
                && player.input.forwardImpulse > 0.0F
                && !player.input.shiftKeyDown
                && !player.isPassenger()
                && !player.isUsingItem();
    }

    private static void resetRampState() {
        rampTicks = 0;
        emptyAttackGraceTicks = 0;
        entityHitCancelTicks = 0;
        wasSprinting = false;
    }
}
//?}
