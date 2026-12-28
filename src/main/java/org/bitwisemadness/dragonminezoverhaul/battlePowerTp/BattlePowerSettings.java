//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The TP scaling settings and the curve maths (charter issue #42, step
 * 1; behaviour absorbed clean-room from the Battle Power TP Multiplier's
 * shipped bytecode - every formula here was read from its arithmetic,
 * no code or constant tables copied).
 *
 * <p>The progressive curve passes through three configured anchors - a
 * battle power and the multiplier it should earn - interpolating in
 * log-battle-power space between them and following a power law above
 * the mid anchor. The exponent is derived from the anchor pair
 * ratios, not configured. An invalid configuration falls back to
 * {@link #BALANCED} rather than scaling on guessed numbers.</p>
 *
 * @param source which battle power the run reads
 * @param curve the battle-power-to-multiplier mapping
 * @param stacking how two multipliers fold into one
 * @param lowBattlePower the low anchor's battle power (must be positive)
 * @param lowMultiplier the low anchor's multiplier (must exceed 1)
 * @param midBattlePower the mid anchor's battle power (above the low)
 * @param midMultiplier the mid anchor's multiplier (above the low's)
 * @param targetBattlePower the target anchor's battle power (above the mid)
 * @param targetMultiplier the target anchor's multiplier (above the mid's)
 * @param cap the hard multiplier ceiling, or 0 for unlimited
 */
public record BattlePowerSettings(BattlePowerSource source,
        BattlePowerCurve curve, BattlePowerStacking stacking,
        double lowBattlePower, double lowMultiplier,
        double midBattlePower, double midMultiplier,
        double targetBattlePower, double targetMultiplier,
        double cap) {

    private static final Logger LOG =
            LoggerFactory.getLogger("dragonminez_overhaul");

    private static final String FALLBACK =
            "[battlePowerTp] Rejected {} = {}; using safe unscaled fallback";

    /** The legacy curve's battle power per one multiplier. */
    private static final double LEGACY_BP_PER_MULTIPLIER = 1_000_000.0D;

    /** The shipped balanced preset: the absorbed mod's own defaults. */
    public static final BattlePowerSettings BALANCED = new BattlePowerSettings(
            BattlePowerSource.BASE_FORM, BattlePowerCurve.PROGRESSIVE_POWER,
            BattlePowerStacking.ADDITIVE, 1000.0D, 1.1D, 10_000.0D, 1.25D,
            1.0E9D, 100.0D, 0.0D);

    /**
     * Whether this configuration can scale at all: every anchor strictly
     * ordered, every multiplier above the last, the cap either unlimited
     * or at least 1, and a derived exponent that exists.
     *
     * @return whether the curve maths may run on this configuration
     */
    public boolean valid() {
        return source != null && curve != null && stacking != null
                && finite(lowBattlePower) && finite(lowMultiplier)
                && finite(midBattlePower) && finite(midMultiplier)
                && finite(targetBattlePower) && finite(targetMultiplier)
                && finite(cap)
                && lowBattlePower > 0.0D
                && lowMultiplier > 1.0D
                && midBattlePower > lowBattlePower
                && midMultiplier > lowMultiplier
                && targetBattlePower > midBattlePower
                && targetMultiplier > midMultiplier
                && (cap == 0.0D || cap >= 1.0D)
                && finite(exponent()) && exponent() > 0.0D;
    }

    /**
     * The power-law exponent the mid-to-target anchor pair implies.
     *
     * @return the derived exponent
     */
    public double exponent() {
        return logRatio(targetMultiplier - 1.0D, midMultiplier - 1.0D)
                / logRatio(targetBattlePower, midBattlePower);
    }

    private static double logRatio(double a, double b) {
        double ratio = a / b;
        if (Double.isFinite(ratio) && ratio > 0.0D && ratio != 1.0D) {
            return Math.log(ratio);
        }
        return Math.log(a) - Math.log(b);
    }

    /**
     * The multiplier one battle power earns under this configuration.
     * An invalid configuration falls back to {@link #BALANCED} - the
     * caller reports the rejection once at config load.
     *
     * @param battlePower the battle power to scale
     * @return the multiplier (never below 1, capped when configured)
     */
    public double multiplier(double battlePower) {
        if (!valid()) {
            return BALANCED.multiplier(battlePower);
        }
        double bp = finiteNonnegative(battlePower);
        double result;
        if (curve == BattlePowerCurve.LEGACY_LINEAR) {
            result = Math.max(1.0D, bp / LEGACY_BP_PER_MULTIPLIER);
        } else if (bp <= lowBattlePower) {
            result = 1.0D + (lowMultiplier - 1.0D) * (bp / lowBattlePower);
        } else if (bp < midBattlePower) {
            result = lowMultiplier + (midMultiplier - lowMultiplier)
                    * logRatio(bp, lowBattlePower)
                    / logRatio(midBattlePower, lowBattlePower);
        } else if (bp == midBattlePower) {
            result = midMultiplier;
        } else if (bp == targetBattlePower) {
            result = targetMultiplier;
        } else {
            result = 1.0D + Math.exp(
                    Math.log(midMultiplier - 1.0D)
                            + exponent() * logRatio(bp, midBattlePower));
        }
        result = Math.max(1.0D, finiteNonnegative(result));
        if (cap != 0.0D) {
            result = Math.min(cap, result);
        }
        return result;
    }

    /**
     * Folds two multipliers into one under the stacking mode.
     *
     * @param n the first multiplier (the base, counted once when additive)
     * @param b the second multiplier (never below 1)
     * @return the combined multiplier
     */
    public double combine(double n, double b) {
        double base = finiteNonnegative(n);
        double boost = Math.max(1.0D, finiteNonnegative(b));
        double combined;
        if (stacking == BattlePowerStacking.ADDITIVE) {
            combined = base + boost - 1.0D;
        } else {
            combined = base * boost;
        }
        if (!Double.isFinite(combined)) {
            warn("combined multiplier", combined);
            return base;
        }
        return combined;
    }

    /**
     * Sanitises one numeric input: non-finite reads as zero (with the
     * rejection logged), negatives clamp to zero.
     *
     * @param value the raw input
     * @return the safe value
     */
    public static double finiteNonnegative(double value) {
        if (!Double.isFinite(value)) {
            warn("non-finite numeric input", value);
            return 0.0D;
        }
        return Math.max(0.0D, value);
    }

    private static void warn(String label, double value) {
        LOG.warn(FALLBACK, label, value);
    }

    private static boolean finite(double value) {
        return Double.isFinite(value);
    }

    /**
     * The preset name the command surface reports: BALANCED when this
     * record equals the balanced preset, LEGACY for the legacy mode
     * triple, CUSTOM otherwise.
     *
     * @return the preset name
     */
    public String preset() {
        if (equals(BALANCED)) {
            return "BALANCED";
        }
        if (source == BattlePowerSource.CURRENT_FORM
                && curve == BattlePowerCurve.LEGACY_LINEAR
                && stacking == BattlePowerStacking.MULTIPLICATIVE) {
            return "LEGACY";
        }
        return "CUSTOM";
    }

    /**
     * A config assembly's answer: the settings to run, and whether the
     * raw values had to be rejected (the caller reports that once).
     *
     * @param settings the settings to run
     * @param rejected whether the raw anchors failed validation
     */
    public record Resolved(BattlePowerSettings settings, boolean rejected) {
    }

    /**
     * The mode change the command surface performs: the same anchors and
     * cap under new mode settings.
     *
     * @param source the new source
     * @param curve the new curve
     * @param stacking the new stacking
     * @return the changed settings
     */
    public BattlePowerSettings modes(BattlePowerSource source,
            BattlePowerCurve curve, BattlePowerStacking stacking) {
        return new BattlePowerSettings(source, curve, stacking,
                lowBattlePower, lowMultiplier, midBattlePower,
                midMultiplier, targetBattlePower, targetMultiplier, cap);
    }

    /**
     * The number change the command surface performs: one of the seven
     * numeric fields replaced, the rest kept. Index 0..5 are the low/
     * mid/target anchor pairs, index 6 is the cap.
     *
     * @param index the numeric field to replace
     * @param value the new value
     * @return the changed settings
     */
    public BattlePowerSettings number(int index, double value) {
        return switch (index) {
            case 0 -> new BattlePowerSettings(source, curve, stacking,
                    value, lowMultiplier, midBattlePower, midMultiplier,
                    targetBattlePower, targetMultiplier, cap);
            case 1 -> new BattlePowerSettings(source, curve, stacking,
                    lowBattlePower, value, midBattlePower, midMultiplier,
                    targetBattlePower, targetMultiplier, cap);
            case 2 -> new BattlePowerSettings(source, curve, stacking,
                    lowBattlePower, lowMultiplier, value, midMultiplier,
                    targetBattlePower, targetMultiplier, cap);
            case 3 -> new BattlePowerSettings(source, curve, stacking,
                    lowBattlePower, lowMultiplier, midBattlePower, value,
                    targetBattlePower, targetMultiplier, cap);
            case 4 -> new BattlePowerSettings(source, curve, stacking,
                    lowBattlePower, lowMultiplier, midBattlePower,
                    midMultiplier, value, targetMultiplier, cap);
            case 5 -> new BattlePowerSettings(source, curve, stacking,
                    lowBattlePower, lowMultiplier, midBattlePower,
                    midMultiplier, targetBattlePower, value, cap);
            default -> new BattlePowerSettings(source, curve, stacking,
                    lowBattlePower, lowMultiplier, midBattlePower,
                    midMultiplier, targetBattlePower, targetMultiplier,
                    value);
        };
    }

    /**
     * Assembles settings from raw config values, falling back to
     * {@link #BALANCED} when the anchors fail validation - the fallback
     * the caller reports exactly once, no matter how often the config is
     * re-read.
     *
     * @param source which battle power the run reads
     * @param curve the battle-power-to-multiplier mapping
     * @param stacking how two multipliers fold into one
     * @param lowBattlePower the low anchor's battle power
     * @param lowMultiplier the low anchor's multiplier
     * @param midBattlePower the mid anchor's battle power
     * @param midMultiplier the mid anchor's multiplier
     * @param targetBattlePower the target anchor's battle power
     * @param targetMultiplier the target anchor's multiplier
     * @param cap the hard multiplier ceiling, or 0 for unlimited
     * @return the resolved settings and whether a rejection happened
     */
    public static Resolved of(BattlePowerSource source, BattlePowerCurve curve,
            BattlePowerStacking stacking, double lowBattlePower,
            double lowMultiplier, double midBattlePower,
            double midMultiplier, double targetBattlePower,
            double targetMultiplier, double cap) {
        BattlePowerSettings settings = new BattlePowerSettings(source, curve,
                stacking, lowBattlePower, lowMultiplier, midBattlePower,
                midMultiplier, targetBattlePower, targetMultiplier, cap);
        if (settings.valid()) {
            return new Resolved(settings, false);
        }
        return new Resolved(BALANCED, true);
    }
}
//?}
