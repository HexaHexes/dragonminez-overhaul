//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat.sparking;

import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sparking's stats page shows the combined factor (charter issue #42,
 * step 4): the page's right plate reads DragonMineZ's total multiplier,
 * rewritten here to the fold of the native value with our battle-power
 * factor. Gated on Sparking by the compat plugin - Sparking ships in
 * this pack, so the surface is live.
 */
@Pseudo
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.StatsPage",
        remap = false)
public abstract class StatsPageFactorMixin {

    /**
     * The right plate shows the combined factor.
     *
     * @param statsData the viewer's stats
     * @param nativeTotal DragonMineZ's own total multiplier
     * @return the combined factor
     */
    @Redirect(method = "rightPlate", at = @At(value = "INVOKE", target =
            "Lcom/dragonminez/common/stats/StatsData;"
                    + "getTpTotalMultiplier()D"),
            remap = false, require = 1, allow = 1)
    private double overhaul$displayTotal(StatsData statsData,
            double nativeTotal) {
        return BpView.view(statsData).settings()
                .combine(nativeTotal, BpView.view(statsData).multiplier());
    }
}
//?}
