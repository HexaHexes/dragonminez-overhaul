//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BalanceFixes;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BalanceReference;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.OverhaulConfigAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The progression, defense and TP-cost balance fixes (charter issue #42,
 * step 3; behaviour absorbed clean-room from the Battle Power TP
 * Multiplier's shipped bytecode), all on DragonMineZ's {@code StatsData}:
 *
 * <ul>
 * <li><b>Progression</b> - DragonMineZ's TP-gain multiplier stops meaning
 * anything past the configured stat cap; the override continues the
 * cost-based ratio beyond it through the balance reference (the
 * {@code fixProgressionScaling} knob).</li>
 * <li><b>TP cost</b> - the native cost curve's five-percent knee reads
 * the reference instead of the actual stat cap, so costs keep their shape
 * past the cap; purchase caps stay actual caps ({@code fixTpCostScaling}).</li>
 * <li><b>Defense</b> - the defense-reduction denominator reads the
 * reference instead of the actual defense stat ({@code fixDefenseScaling}).</li>
 * </ul>
 *
 * <p>Every hook gates on its own knob behind the suite's master switch
 * and the two redirects run {@code require = 0}: while the Battle Power
 * TP Multiplier jar is still deployed, its own redirects on the same
 * call sites win the race (our config runs at priority 2000), and a
 * conflict-skipped redirect succeeds zero times - only a zero minimum
 * survives that. The gametest suite pins the fixes' maths; the redirects
 * themselves take effect when the source jar drops at the cutover.</p>
 */
@Mixin(value = StatsData.class, remap = false)
public abstract class ProgressionBalanceMixin {

    /**
     * Continues the TP-gain-vs-cost ratio beyond the reference.
     *
     * @param cir the callback (the continued multiplier)
     */
    @Inject(method = "getProgressionTpGainMultiplier()D", at = @At("HEAD"),
            cancellable = true, remap = false, require = 1, allow = 1)
    private void overhaul$continueProgression(
            CallbackInfoReturnable<Double> cir) {
        if (BalanceFixes.active(
                org.bitwisemadness.dragonminezoverhaul.battlePowerTp.
                        OverhaulConfigAccess::fixProgressionScaling)) {
            cir.setReturnValue(BalanceReference.continuedProgression(
                    (StatsData) (Object) this));
        }
    }

    /**
     * Reads the TP-cost knee through the reference when the cost fix is
     * on; purchase caps stay actual caps.
     *
     * @param statsData the player's stats
     * @return the total the knee is measured against
     */
    @Redirect(method = "statCostVariableComponent(I)D",
            at = @At(value = "INVOKE", target =
                    "Lcom/dragonminez/common/stats/StatsData;"
                            + "getConfiguredMaxTotalStats()I"),
            remap = false, require = 0, allow = 1)
    private int overhaul$costKnee(StatsData statsData) {
        if (BalanceFixes.active(
                OverhaulConfigAccess::fixTpCostScaling)) {
            return BalanceFixes.totalReference();
        }
        return statsData.getConfiguredMaxTotalStats();
    }

    /**
     * Reads the defense-reduction denominator through the reference when
     * the defense fix is on.
     *
     * @param statsData the player's stats
     * @return the total the denominator is measured against
     */
    @Redirect(method = "getBaseDamageReduction(D)D",
            at = @At(value = "INVOKE", target =
                    "Lcom/dragonminez/common/stats/StatsData;"
                            + "getConfiguredMaxValue()I"),
            remap = false, require = 0, allow = 1)
    private int overhaul$defenseReference(StatsData statsData) {
        if (BalanceFixes.active(
                OverhaulConfigAccess::fixDefenseScaling)) {
            return OverhaulConfigAccess.balanceReferenceLevel();
        }
        return statsData.getConfiguredMaxValue();
    }
}
//?}
