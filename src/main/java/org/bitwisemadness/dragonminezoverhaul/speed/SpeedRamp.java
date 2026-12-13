//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

/**
 * The SPD speed curve as pure math (overhaul issue #1 WP2b).
 *
 * <p>Curve design derived from DragonMineZ-Overhaul by Lirou Mage
 * (GPL-3.0) - see CREDITS.txt. The shape: SPD converts to a bonus
 * percent against a reference value, the raw bonus is squeezed past a
 * soft cap by an overflow efficiency, and everything above the base cap
 * only unlocks through a quadratic sprint ramp. Every number is a
 * parameter here; {@code OverhaulConfig} supplies the knobs.</p>
 *
 * <p>Loader-neutral on purpose: no Minecraft or Forge types, so the
 * gametest pins the exact math without booting a server.</p>
 */
public final class SpeedRamp {

    private SpeedRamp() {
    }

    /**
     * Converts a raw SPD value into a bonus percent.
     *
     * @param spd the SPD stat value
     * @param reference the SPD granting {@code referenceBonus}
     * @param referenceBonus the bonus fraction at the reference (0.5 = +50%)
     * @return the bonus percent (never negative)
     */
    public static double scaledBonusPercent(double spd, double reference, double referenceBonus) {
        double safeSpd = Math.max(0.0D, spd);
        double safeReference = Math.max(1.0D, reference);
        double safeBonus = Math.max(0.0D, referenceBonus);
        return safeSpd / safeReference * safeBonus * 100.0D;
    }

    /**
     * The soft-cap squeeze: linear below the cap, then only
     * {@code efficiency} of the overflow applies.
     *
     * @param rawBonusPercent the raw bonus percent
     * @param softCapPercent the cap threshold
     * @param efficiency the fraction of overflow that still applies
     * @return the capped bonus percent
     */
    public static double softCap(double rawBonusPercent, double softCapPercent, double efficiency) {
        double bonus = Math.max(0.0D, rawBonusPercent);
        double cap = Math.max(0.0D, softCapPercent);
        if (bonus <= cap) {
            return bonus;
        }
        return cap + (bonus - cap) * Math.max(0.0D, efficiency);
    }

    /**
     * The sprint ramp: everything at or below the base cap is always
     * available; above it, {@code canKeepRamp} gates the unlock and
     * {@code progress} (0..1) fills the rest quadratically - slow at
     * first, snapping up as the ramp completes.
     *
     * @param allowedBonusPercent the soft-capped bonus percent
     * @param baseCapPercent the no-sprint cap
     * @param progress ramp progress in [0, 1]
     * @param canKeepRamp whether the player is currently sprinting
     * @return the effective bonus percent
     */
    public static double ramped(double allowedBonusPercent, double baseCapPercent,
                                double progress, boolean canKeepRamp) {
        double allowed = Math.max(0.0D, allowedBonusPercent);
        double baseCap = Math.max(0.0D, baseCapPercent);
        if (allowed <= baseCap) {
            return allowed;
        }
        if (!canKeepRamp) {
            return baseCap;
        }
        double clamped = Math.min(1.0D, Math.max(0.0D, progress));
        double curved = clamped * clamped;
        return baseCap + (allowed - baseCap) * curved;
    }

    /**
     * The attack-speed bonus: SPD's percent minus half of STR's (heavy
     * hitters swing slower), floored so the curve can never drop an
     * attack below the configured multiplier.
     *
     * @param spdPercent the SPD-derived bonus percent
     * @param strPercent the STR-derived bonus percent
     * @param meleeDecrease whether STR offsets at all
     * @param maxDecreaseMultiplier the lowest attack-speed multiplier (0.6 = 60%)
     * @return the attack-speed bonus percent (negative = slower swings)
     */
    public static double attackBonusPercent(double spdPercent, double strPercent,
                                            boolean meleeDecrease, double maxDecreaseMultiplier) {
        double speedBonus = Math.max(0.0D, spdPercent);
        double penalty = meleeDecrease ? Math.max(0.0D, strPercent) * 0.5D : 0.0D;
        double floorPercent = (Math.min(1.0D, Math.max(0.0D, maxDecreaseMultiplier)) - 1.0D) * 100.0D;
        return Math.max(floorPercent, speedBonus - penalty);
    }

    /**
     * Ramp progress from elapsed sprint ticks against the player's
     * effective ramp length (the sprint skill shortens it).
     *
     * @param elapsedTicks ticks spent ramping
     * @param effectiveRampTicks the ticks this player needs for a full ramp
     * @return progress in [0, 1]
     */
    public static double progress(double elapsedTicks, double effectiveRampTicks) {
        double effective = Math.max(1.0D, effectiveRampTicks);
        return Math.min(1.0D, Math.max(0.0D, elapsedTicks) / effective);
    }
}
//?}
