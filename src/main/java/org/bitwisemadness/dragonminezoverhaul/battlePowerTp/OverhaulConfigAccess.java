//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * Method-reference bridge between the balance-fix mixins and the config:
 * mixin classes keep their imports minimal, and the gates read as
 * {@code BalanceFixes.active(OverhaulConfigAccess::fixX)}.
 */
public final class OverhaulConfigAccess {

    private OverhaulConfigAccess() {
    }

    /** @return whether the progression fix is on */
    public static boolean fixProgressionScaling() {
        return OverhaulConfig.fixProgressionScaling();
    }

    /** @return whether the TP-cost fix is on */
    public static boolean fixTpCostScaling() {
        return OverhaulConfig.fixTpCostScaling();
    }

    /** @return whether the defense fix is on */
    public static boolean fixDefenseScaling() {
        return OverhaulConfig.fixDefenseScaling();
    }

    /** @return whether the gravity fix is on */
    public static boolean fixGravityScaling() {
        return OverhaulConfig.fixGravityScaling();
    }

    /** @return the per-stat balance reference level */
    public static int balanceReferenceLevel() {
        return OverhaulConfig.balanceReferenceLevel();
    }
}
//?}
