//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeSystem;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prestige's line in the TP multiplier display (issue #1 WP5, owner
 * ruling "scale real TP gains"): the additive total gains prestige's
 * amount above x1, exactly like every other named component - so
 * DragonMineZ's own total reads base + prestige - while the awards
 * themselves are scaled once, at the award returns, inside
 * {@code TpGainScalingMixin}.
 *
 * <p>The source-layer inject the absorbed mod shipped is deliberately
 * absent: {@code getTpSourceMultiplier} feeds the award funnels, and a
 * second scaling there would double-count against the award fold.</p>
 */
@Mixin(value = StatsData.class, remap = false)
public abstract class StatsDataPrestigeTpMixin {

    /**
     * The additive total gains prestige's amount above x1.
     *
     * @param cir the callback (the additive total)
     */
    @Inject(method = "getTpAdditiveMultiplier", at = @At("RETURN"),
            cancellable = true, remap = false)
    private void overhaul$prestigeAdditive(
            CallbackInfoReturnable<Double> cir) {
        if (!PrestigeSystem.enabled()) {
            return;
        }
        double bonus = PrestigeSystem
                .tpMultiplier((StatsData) (Object) this) - 1.0D;
        if (bonus != 0.0D) {
            cir.setReturnValue(cir.getReturnValueD() + bonus);
        }
    }
}
//?}
