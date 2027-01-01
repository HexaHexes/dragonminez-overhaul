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
     * The right plate shows the combined factor. The redirect handler
     * takes only the receiver: mixin reads any further handler
     * parameter as a capture of the enclosing method's arguments (the
     * pack boot on alpha.64 rejected the former {@code double} that
     * way), so the native multiplier is read from a fresh call site
     * inside the handler - a different site than the redirected one,
     * hence no recursion.
     *
     * @param statsData the viewer's stats
     * @return the combined factor
     */
    @Redirect(method = "rightPlate", at = @At(value = "INVOKE", target =
            "Lcom/dragonminez/common/stats/StatsData;"
                    + "getTpTotalMultiplier()D"),
            remap = false, require = 1, allow = 1)
    private double overhaul$displayTotal(StatsData statsData) {
        double nativeTotal = statsData.getTpTotalMultiplier();
        return BpView.view(statsData).settings()
                .combine(nativeTotal, BpView.view(statsData).multiplier());
    }
}
//?}
