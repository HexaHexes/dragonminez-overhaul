//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import com.dragonminez.common.stats.StatsData;
import com.dragonminez.server.util.GravityLogic;
import net.minecraft.world.entity.player.Player;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The combat-effect curves of the SPD surface (overhaul issue #1 WP2c).
 *
 * <p>Curve design derived from DragonMineZ-Overhaul by Lirou Mage
 * (GPL-3.0) - see CREDITS.txt: a logarithmic approach curve
 * ({@code ln(1+stat) / (2 x ln(1+reference)) x cap}) so each stat point
 * matters less as it grows, feeding cooldown reduction, ki attack speed,
 * and - through {@link #weightFactor} - the weight penalty on the speed
 * caps. Every number is a knob in {@code OverhaulConfig}.</p>
 */
public final class SpeedCurves {

    private SpeedCurves() {
    }

    /**
     * The shared log approach curve: 0 at no stat, exactly half the cap
     * at the reference, asymptotic to the cap.
     *
     * @param stat the effective stat value
     * @param reference the half-way stat value
     * @param cap the maximum effect
     * @return the effect in [0, cap]
     */
    public static double defenseStyleEffect(double stat, double reference, double cap) {
        if (cap <= 0.0D || reference <= 0.0D || !Double.isFinite(stat) || stat <= 0.0D) {
            return 0.0D;
        }
        double progress = Math.log1p(stat) / (2.0D * Math.log1p(reference));
        return Math.min(cap, Math.max(0.0D, progress * cap));
    }

    /**
     * The ki-attack cooldown reduction for one player: SPD scaled by
     * their power release, through the shared curve.
     *
     * @param data the player's stats
     * @return the reduction fraction in [0, cap]
     */
    public static double spdCooldownReduction(StatsData data) {
        return defenseStyleEffect(effectiveSpd(data),
                OverhaulConfig.speedCombatCurveReference(),
                OverhaulConfig.speedCooldownCap());
    }

    /**
     * The ki attack speed increase for one player (multiplier addend:
     * 0.375 means attacks are 1.375x as fast).
     *
     * @param data the player's stats
     * @return the increase fraction in [0, cap]
     */
    public static double spdAttackSpeedIncrease(StatsData data) {
        return defenseStyleEffect(effectiveSpd(data),
                OverhaulConfig.speedCombatCurveReference(),
                OverhaulConfig.speedAttackIncreaseCap());
    }

    /**
     * Applies a reduction to a cooldown length, never below one tick.
     *
     * @param ticks the stock cooldown
     * @param reduction the reduction fraction in [0, 1]
     * @return the reduced cooldown (>= 1)
     */
    public static int reduceTicks(int ticks, double reduction) {
        double kept = 1.0D - Math.min(1.0D, Math.max(0.0D, reduction));
        return Math.max(1, (int) Math.round(ticks * kept));
    }

    /**
     * The weight/gravity factor applied to the speed caps: 1.0 when
     * unburdened, shaving up to the configured maximum when DMZ's own
     * weight penalty applies.
     *
     * @param player the player (null-safe: no player = no penalty)
     * @return the cap multiplier in [1 - weightPenaltyMax, 1]
     */
    public static double weightFactor(Player player) {
        if (player == null) {
            return 1.0D;
        }
        double penalty = GravityLogic.getWeightPenaltyFactor(player);
        if (!Double.isFinite(penalty)) {
            return 1.0D;
        }
        double max = OverhaulConfig.speedWeightPenaltyMax();
        return 1.0D - Math.min(max, Math.max(0.0D, penalty));
    }

    private static double effectiveSpd(StatsData data) {
        if (data == null) {
            return 0.0D;
        }
        double spd = data.getStats().getStrikePower();
        double release = data.getResources().getPowerRelease() / 100.0D;
        return Math.max(0.0D, spd * release);
    }
}
//?}
