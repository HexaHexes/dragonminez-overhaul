//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.balance.BalanceReference;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The progression, TP cost and defense fixes of the balance-fix suite
 * (charter issue #42 step 3): each one substitutes the balance reference
 * for one of DragonMineZ's own caps, and each substitution falls through
 * to the native call while its switch is off - so a disabled config
 * answers DragonMineZ byte for byte.
 *
 * <p>The progression hook sits on the return rather than the source's
 * head inject. The native multiplier stays observable that way, which is
 * what lets the off-switch be proven a no-op instead of merely intended;
 * the native method is pure, so the two placements answer alike.</p>
 */
@Mixin(value = StatsData.class, remap = false)
public abstract class BalanceProgressionMixin {

    /**
     * Continues the TP-cost progression ratio past the reference instead
     * of letting DragonMineZ clamp it and take its square root.
     *
     * @param cir the callback (DragonMineZ's own multiplier)
     */
    @Inject(method = "getProgressionTpGainMultiplier()D",
            at = @At("RETURN"), cancellable = true, remap = false)
    private void overhaul$continueProgression(
            CallbackInfoReturnable<Double> cir) {
        StatsData self = (StatsData) (Object) this;
        cir.setReturnValue(BalanceReference.progressionMultiplier(
                OverhaulConfig.balanceFixProgression(),
                () -> BalanceReference.continuedProgression(self),
                cir.getReturnValueD()));
    }

    /**
     * Takes the cost curve's 5% knee from the reference total instead of
     * DragonMineZ's own total-stat cap.
     *
     * @param self the stats being priced
     * @return the knee base
     */
    @Redirect(method = "statCostVariableComponent(I)D", at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/StatsData;"
                    + "getConfiguredMaxTotalStats()I"), remap = false)
    private int overhaul$costKnee(StatsData self) {
        return BalanceReference.kneeBase(OverhaulConfig.balanceFixTpCost(),
                BalanceReference::totalReference,
                self.getConfiguredMaxTotalStats());
    }

    /**
     * Takes the defense reduction's denominator from the reference
     * instead of DragonMineZ's own per-stat cap.
     *
     * @param self the stats being reduced
     * @return the denominator
     */
    @Redirect(method = "getBaseDamageReduction(D)D", at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/StatsData;"
                    + "getConfiguredMaxValue()I"), remap = false)
    private int overhaul$defenseReference(StatsData self) {
        return BalanceReference.defenseDenominator(
                OverhaulConfig.balanceFixDefense(),
                BalanceReference::referenceLevel,
                self.getConfiguredMaxValue());
    }
}
//?}