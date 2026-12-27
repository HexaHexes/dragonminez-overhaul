//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.config.GeneralServerConfig;
import com.dragonminez.common.stats.StatsData;

/**
 * The balance reference's progression answer (charter issue #42, step 3;
 * behaviour absorbed clean-room from the Battle Power TP Multiplier's
 * shipped bytecode).
 *
 * <p>The TP-gain multiplier DragonMineZ computes from the TP-cost
 * progression ratio stops meaning anything once a player's stat total
 * passes the configured cap - the cost curve was tuned for the cap's
 * range. The reference continues that ratio beyond it: the cost the
 * curve <em>would</em> charge at the reference total versus the cost it
 * charges at the player's actual total, scaled by DragonMineZ's own
 * gain-to-cost ratio.</p>
 */
public final class BalanceReference {

    private BalanceReference() {
    }

    /**
     * Whether the native TP-cost curve's knee reads the reference.
     *
     * @return true when the balance fixes and the TP-cost fix are on
     */
    public static boolean referenceCost() {
        return BalanceFixes.active(
                OverhaulConfigAccess::fixTpCostScaling);
    }

    /**
     * The continued progression multiplier for one player: 1 plus the
     * gain-to-cost ratio times the cost ratio between the player's actual
     * total and the reference total.
     *
     * @param statsData the player's stats
     * @return the multiplier (never below 1)
     */
    public static double continuedProgression(StatsData statsData) {
        GeneralServerConfig server = ConfigManager.getServerConfig();
        GeneralServerConfig.GameplayConfig gameplay = server.getGameplay();
        double gainRatio = gameplay.getIncreaseTPGainRelativeToTPCost();
        if (gainRatio <= 0.0D
                || !server.getDynamicGrowth().isManualTpPurchasesEnabled()) {
            return 1.0D;
        }
        double globalMultiplier = gameplay.getGlobalTpCostMultiplier()
                * statsData.getRaceTpCostMultiplier();
        double attributeMultiplier =
                server.getDynamicGrowth().getAttributeTpCostMultiplier();
        int minTpCost = gameplay.getMinTPCost();
        int maxTpDiscount = gameplay.getMaxTPDiscount();
        long referenceTotal = (long) BalanceFixes.totalReference();
        double referenceCost = ProgressionCost.at(referenceTotal,
                referenceTotal, minTpCost, globalMultiplier, maxTpDiscount,
                attributeMultiplier);
        if (referenceCost <= 0.0D) {
            return 1.0D;
        }
        double actualCost = ProgressionCost.at(
                HighStatTotals.sum(statsData), referenceTotal, minTpCost,
                globalMultiplier, maxTpDiscount, attributeMultiplier);
        return 1.0D + gainRatio
                * Math.max(0.0D, actualCost / referenceCost);
    }
}
//?}
