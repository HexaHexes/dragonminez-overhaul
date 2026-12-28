//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.balance.HighStatTotals;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The high-stat long-cap layer of the balance-fix suite (charter issue
 * #42 step 3): once six times the configured stat cap stops fitting an
 * int, DragonMineZ's level, assignable remainder, purchase count and
 * recursive price all answer wrong. Each handler falls through to
 * DragonMineZ while the suite is off or the cap still fits an int, so a
 * stock configuration runs DragonMineZ's own code untouched.
 */
@Mixin(value = StatsData.class, remap = false)
public abstract class BalanceHighStatMixin {

    /**
     * The race's starting stat total, private in DragonMineZ - the level
     * curve needs it and cannot see it otherwise.
     *
     * @return never returns; the shadow body is replaced at merge time
     */
    @Shadow
    private int getInitialTotalStats() {
        throw new AssertionError("StatsData.getInitialTotalStats shadow");
    }

    /**
     * Levels off the real six-stat total once that total no longer fits
     * an int; below it DragonMineZ's own level stands.
     *
     * @param cir the callback (DragonMineZ's own level)
     */
    @Inject(method = "getLevel()I", at = @At("HEAD"), cancellable = true,
            remap = false)
    private void overhaul$longLevel(CallbackInfoReturnable<Integer> cir) {
        StatsData self = (StatsData) (Object) this;
        if (!OverhaulConfig.balanceFixesEnabled()
                || !HighStatTotals.needed(self)
                || HighStatTotals.sum(self) <= Integer.MAX_VALUE) {
            return;
        }
        cir.setReturnValue(
                HighStatTotals.level(self, this.getInitialTotalStats()));
    }

    /**
     * Subtracts the assignable remainder from the long cap instead of
     * DragonMineZ's int cap, which overflows exactly when needed.
     *
     * @param cir the callback (DragonMineZ's own remainder)
     */
    @Inject(method = "getRemainingAssignableStats()I",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void overhaul$longRemaining(
            CallbackInfoReturnable<Integer> cir) {
        StatsData self = (StatsData) (Object) this;
        if (!OverhaulConfig.balanceFixesEnabled()
                || !HighStatTotals.needed(self)) {
            return;
        }
        cir.setReturnValue(HighStatTotals.remaining(self));
    }

    /**
     * Counts what the budget still buys against the long cap; DragonMineZ
     * compares against an int cap that has already overflowed.
     *
     * @param amount how many stats are wanted
     * @param budget the TP left to spend
     * @param stat the stat being bought (unused by the count)
     * @param cir the callback (DragonMineZ's own count)
     */
    @Inject(method = "calculateStatIncrease(IFI)I", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void overhaul$longPurchase(int amount, float budget, int stat,
            CallbackInfoReturnable<Integer> cir) {
        StatsData self = (StatsData) (Object) this;
        if (!OverhaulConfig.balanceFixesEnabled()
                || !HighStatTotals.needed(self)) {
            return;
        }
        cir.setReturnValue(HighStatTotals.affordable(self, amount, budget));
    }

    /**
     * Prices the next stats against the long cap; the recursive total is
     * saturated at {@link Integer#MAX_VALUE} as DragonMineZ saturates it.
     *
     * @param amount how many stats are wanted
     * @param stat the stat being priced (unused by the price)
     * @param cir the callback (DragonMineZ's own price)
     */
    @Inject(method = "calculateRecursiveCost(II)I", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void overhaul$longPrice(int amount, int stat,
            CallbackInfoReturnable<Integer> cir) {
        StatsData self = (StatsData) (Object) this;
        if (!OverhaulConfig.balanceFixesEnabled()
                || !HighStatTotals.needed(self)) {
            return;
        }
        cir.setReturnValue(HighStatTotals.recursiveCost(self, amount));
    }

    /**
     * Hands the cost curve the real six-stat total while a past-int
     * price is in flight; with none in flight the value stands.
     *
     * @param totalDragonMinez the total the curve computed
     * @return the long total when one is pending, else the input
     */
    @ModifyVariable(method = "statCostVariableComponent(I)D",
            at = @At("STORE"), index = 2, remap = false)
    private double overhaul$longCostNumerator(double totalDragonMinez) {
        return HighStatTotals.costTotal(totalDragonMinez);
    }
}
//?}