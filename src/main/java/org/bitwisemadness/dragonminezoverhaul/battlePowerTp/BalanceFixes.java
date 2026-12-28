//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

import java.util.function.BooleanSupplier;

/**
 * The balance-fix gate (charter issue #42, step 3): the master switch and
 * the per-fix knobs in one place, so every mixin's guard reads the same
 * way. All four fixes default on - the defaults are today's shipped
 * behaviour - and the master switch turns the whole suite off without
 * touching the knobs.
 */
public final class BalanceFixes {

    /** The six stats the reference total spans. */
    private static final int STATS = 6;

    private BalanceFixes() {
    }

    /**
     * The gate every fix mixin consults: the master switch on and the
     * fix's own knob on.
     *
     * @param fix the fix's knob supplier
     * @return true when that fix may rewrite its formula
     */
    public static boolean active(BooleanSupplier fix) {
        return OverhaulConfig.balanceFixesEnabled() && fix.getAsBoolean();
    }

    /**
     * The balance reference's total-stat equivalent: the per-stat
     * reference level times the six stats it spans. The level is
     * DragonMineZ's live reference unless the knob overrides it, and
     * the override maximum (357913941) keeps this total just inside
     * int range - the largest total DragonMineZ's int paths can hold.
     *
     * @return the reference total
     */
    public static int totalReference() {
        return OverhaulConfig.balanceReferenceLevel() * STATS;
    }
}
//?}
