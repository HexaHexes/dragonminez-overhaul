//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Cooldowns;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;

/**
 * SPD combat scaling (overhaul issue #1 WP2c/WP2d): the ki-attack
 * cooldown event is rewritten before DMZ applies it, and strike/dash
 * cooldowns take their reduction through a pending queue - the events
 * fire before the cooldown exists, so the reduction is remembered and
 * applied on the first tick the cooldown is live (design derived from
 * DragonMineZ-Overhaul by Lirou Mage, GPL-3.0 - see CREDITS.txt).
 */
public final class SpdCombatScalingEvents {

    /** How long a remembered reduction waits for its cooldown. */
    private static final int STRIKE_PENDING_TTL = 1200;
    private static final int DASH_PENDING_TTL = 120;

    private static final Map<UUID, Map<String, Pending>> PENDING =
            new ConcurrentHashMap<>();

    private SpdCombatScalingEvents() {
    }

    /** One remembered reduction waiting for its cooldown to go live. */
    private record Pending(String cooldownKey, double reduction, int ticksRemaining) {

        private Pending aged() {
            return new Pending(cooldownKey, reduction, ticksRemaining - 1);
        }
    }

    /**
     * Shrinks the ki-attack cooldown by the player's SPD reduction
     * (game bus, server side).
     *
     * @param event the fire event carrying the stock cooldown
     */
    public static void onKiAttackFire(DMZEvent.KiAttackFireEvent event) {
        double reduction = SpeedCurves.spdCooldownReduction(event.getStatsData());
        if (reduction <= 0.0D) {
            return;
        }
        event.setCooldownTicks(
                SpeedCurves.reduceTicks(event.getCooldownTicks(), reduction));
    }

    /**
     * Remembers the strike cooldown reduction (the event fires before
     * DMZ starts the technique cooldown).
     *
     * @param event the cast event
     */
    public static void onStrikeCast(DMZEvent.StrikeAttackCastEvent event) {
        double reduction = SpeedCurves.spdCooldownReduction(event.getStatsData());
        if (reduction <= 0.0D || event.getStrike() == null
                || event.getStrike().getId() == null
                || event.getStrike().getId().isEmpty()) {
            return;
        }
        remember(event.getPlayer().getUUID(),
                "TechniqueCooldown_" + event.getStrike().getId(),
                reduction, STRIKE_PENDING_TTL);
    }

    /**
     * Remembers the dash cooldown reduction (DMZ's dash event, before
     * the dash cooldowns start).
     *
     * @param event the dash event
     */
    public static void onPlayerDash(DMZEvent.PlayerDashEvent event) {
        ServerPlayer player = event.getPlayer();
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElse(null);
        if (data == null) {
            return;
        }
        double reduction = SpeedCurves.spdCooldownReduction(data);
        if (reduction <= 0.0D) {
            return;
        }
        remember(player.getUUID(), Cooldowns.DASH_CD, reduction, DASH_PENDING_TTL);
        if (event.getDashType() == DMZEvent.PlayerDashEvent.DashType.DOUBLE) {
            remember(player.getUUID(), Cooldowns.DOUBLEDASH_CD, reduction,
                    DASH_PENDING_TTL);
        }
    }

    /**
     * Applies remembered reductions as soon as their cooldown is live,
     * aging the rest (game bus, server tick END).
     *
     * @param event the player tick
     */
    public static void reducePendingCooldowns(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        tickPending(player);
    }

    /**
     * The pending queue's core, exposed for the gametest: applies one
     * live cooldown reduction per pending entry, ages the rest.
     *
     * @param player the server player
     */
    public static void tickPending(net.minecraft.world.entity.player.Player player) {
        Map<String, Pending> pendingMap = PENDING.get(player.getUUID());
        if (pendingMap == null || pendingMap.isEmpty()) {
            return;
        }
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElse(null);
        if (data == null) {
            return;
        }
        for (Map.Entry<String, Pending> entry : pendingMap.entrySet()) {
            Pending pending = entry.getValue();
            int current = data.getCooldowns().getCooldown(pending.cooldownKey());
            if (current > 0) {
                data.getCooldowns().setCooldown(pending.cooldownKey(),
                        SpeedCurves.reduceTicks(current, pending.reduction()));
                pendingMap.remove(entry.getKey(), pending);
                continue;
            }
            Pending aged = pending.aged();
            if (aged.ticksRemaining() <= 0) {
                pendingMap.remove(entry.getKey(), pending);
            } else {
                pendingMap.replace(entry.getKey(), pending, aged);
            }
        }
        if (pendingMap.isEmpty()) {
            PENDING.remove(player.getUUID(), pendingMap);
        }
    }

    /**
     * Remembers a reduction for one cooldown key (called by the event
     * listeners; public as the gametest hook).
     *
     * @param playerId the player the cooldown belongs to
     * @param cooldownKey the DMZ cooldown key
     * @param reduction the reduction fraction to apply once live
     * @param ticksRemaining how long the memory waits
     */
    public static void remember(UUID playerId, String cooldownKey, double reduction,
                                int ticksRemaining) {
        if (reduction <= 0.0D || ticksRemaining <= 0) {
            return;
        }
        PENDING.computeIfAbsent(playerId, ignored -> new ConcurrentHashMap<>())
                .put(cooldownKey, new Pending(cooldownKey, reduction, ticksRemaining));
    }

    /**
     * @param playerId the player
     * @param cooldownKey the key
     * @return whether a reduction is queued for that cooldown (gametest)
     */
    public static boolean hasPending(UUID playerId, String cooldownKey) {
        Map<String, Pending> pendingMap = PENDING.get(playerId);
        return pendingMap != null && pendingMap.containsKey(cooldownKey);
    }

    /** Drops all pending state (logout cleanup hook). */
    public static void clearAll() {
        PENDING.clear();
    }
}
//?}
