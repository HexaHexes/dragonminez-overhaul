package org.bitwisemadness.dragonminezoverhaul.util;

/**
 * The no-cap curve (overhaul#1 WP3): a yield decays as the value it feeds
 * grows, but never stops and never caps - the DMZ {@code curveKnee}
 * pattern with our knobs (cultivation#4's "no upper bound on stat
 * cultivation" constraint).
 *
 * <p>{@code apply(base, value) = base x (knee / (value + knee))^exponent}:
 * full base at zero, {@code base / 2^exponent} once the value reaches the
 * knee (the point where it "starts biting"), asymptotic to zero beyond -
 * a very high stat keeps improving, just visibly slower.</p>
 *
 * <p>Pure math - no Minecraft types - so the unit suite grades it
 * directly.</p>
 */
public final class NoCapCurve {

    private NoCapCurve() {
    }

    /**
     * Curves a base yield by the current value.
     *
     * @param base the un-curved yield (non-positive disables the stream)
     * @param value the current value the yield feeds (clamped at 0)
     * @param exponent the decay steepness (0 = flat, no decay)
     * @param knee the value where the curve starts biting (floored at a
     *     hair above 0 so the division stays finite)
     * @return the curved yield, never negative, never capped
     */
    public static double apply(double base, double value, double exponent,
                               double knee) {
        if (base <= 0.0D) {
            return 0.0D;
        }
        double current = Math.max(0.0D, value);
        double k = Math.max(1.0E-6D, knee);
        double e = Math.max(0.0D, exponent);
        return base * Math.pow(k / (current + k), e);
    }
}
