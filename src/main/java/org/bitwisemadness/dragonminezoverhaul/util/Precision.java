package org.bitwisemadness.dragonminezoverhaul.util;

/**
 * Rounding helpers for resource precision (stat rework, overhaul issue #1).
 *
 * <p>Pure arithmetic with no Minecraft or loader dependencies, so the unit
 * suite pins exactly the behaviour the resource mixin delegates to.</p>
 */
public final class Precision {

    private Precision() {
    }

    /**
     * Rounds a value to the nearest multiple of {@code step}.
     *
     * <p>With {@code step = 0.25} this is numerically identical to
     * DragonMineZ stock {@code round(v * 4) / 4}; with {@code step <= 0} the
     * raw value passes through unrounded.</p>
     *
     * @param value the raw value
     * @param step the rounding step; {@code <= 0} disables rounding
     * @return the value rounded to the step
     */
    public static float roundToStep(float value, double step) {
        if (step <= 0.0D) {
            return value;
        }
        return (float) (Math.round(value / step) * step);
    }
}
