//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeSystem;
import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.TpAwardScaling;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rewrites DragonMineZ's TP awards with the battle-power factor (charter
 * issue #42, step 2; funnel coverage issue #70): one inject per entry
 * point, each rewriting the native result through
 * {@link TpAwardScaling#scale}. The event path enters at
 * {@code calculateTPGain(int, TpSource)} - raw input captured at its
 * head, riding a thread-local because {@code StatsData} is a long-lived
 * capability, not a per-call packet. The six pre-boosted funnels skip
 * that method entirely and enter at {@code applyTpBoosts(TpSource, int)}'s
 * adjusted return, where the raw input is the method parameter itself.
 *
 * <p>This is an <em>inject</em>, never a redirect: cultivation's reflow
 * mixin owns the redirect on the inner {@code getTpSourceMultiplier}
 * calls inside both methods (A40.1), and two redirects on one call site
 * collide. Composition falls out of the coexistence - with cultivation
 * on, the native result already reads its neutral reflow value, so our
 * fold lands on {@code raw x combine(1, B)} exactly.</p>
 *
 * <p>Prestige rides these same two returns (issue #1 WP5, owner ruling
 * "scale real TP gains"), folded immediately after the battle-power
 * scale so the chain is exactly raw x reflow x battle power x prestige -
 * one statement per return, no ordering question between mixins, and a
 * neutral fold (feature off, or a count of zero) leaves every cell of
 * the matrix byte-identical.</p>
 */
@Mixin(value = StatsData.class, remap = false)
public abstract class TpGainScalingMixin {

    @Unique
    private static final ThreadLocal<int[]> OVERHAUL$RAW =
            new ThreadLocal<>();

    /**
     * Captures the raw TP input before DragonMineZ applies its own
     * native multiplier.
     *
     * @param raw the raw TP input
     * @param source which of the eight sources the gain came from
     * @param cir the injection callback
     */
    @Inject(method = "calculateTPGain(ILcom/dragonminez/common/config/"
            + "TpSource;)I", at = @At("HEAD"), remap = false)
    private void overhaul$captureRaw(int raw, TpSource source,
            CallbackInfoReturnable<Integer> cir) {
        OVERHAUL$RAW.set(new int[] {raw});
    }

    /**
     * Rewrites the native gain with the battle-power factor and the
     * prestige multiplier folded in.
     *
     * @param raw the raw TP input (matches the head capture)
     * @param source which of the eight sources the gain came from
     * @param cir the callback (the adjusted gain)
     */
    @Inject(method = "calculateTPGain(ILcom/dragonminez/common/config/"
            + "TpSource;)I", at = @At("RETURN"), cancellable = true,
            remap = false)
    private void overhaul$scaleGain(int raw, TpSource source,
            CallbackInfoReturnable<Integer> cir) {
        int[] captured = OVERHAUL$RAW.get();
        OVERHAUL$RAW.remove();
        if (captured == null || captured[0] != raw) {
            return;
        }
        StatsData self = (StatsData) (Object) this;
        int adjusted = PrestigeSystem.foldAward(TpAwardScaling.scale(
                captured[0], cir.getReturnValueI(), source, self), self);
        if (adjusted != cir.getReturnValueI()) {
            cir.setReturnValue(adjusted);
        }
    }

    /**
     * Rewrites the boosted funnel gain (issue #70): hit, kill, craft,
     * mine, passive and travel all post a pre-boosted event that skips
     * {@code calculateTPGain}, so this return is their only grant point.
     * Ordinal 0 - the non-positive passthrough - stays untouched.
     *
     * @param source which of the eight sources the gain came from
     * @param gain the raw funnel input (the body never reassigns it)
     * @param cir the callback (the adjusted gain)
     */
    @Inject(method = "applyTpBoosts(Lcom/dragonminez/common/config/"
            + "TpSource;I)I", at = @At(value = "RETURN", ordinal = 1),
            cancellable = true, remap = false)
    private void overhaul$scaleBoost(TpSource source, int gain,
            CallbackInfoReturnable<Integer> cir) {
        StatsData self = (StatsData) (Object) this;
        int adjusted = PrestigeSystem.foldAward(
                TpAwardScaling.scale(gain, cir.getReturnValueI(),
                        source, self), self);
        if (adjusted != cir.getReturnValueI()) {
            cir.setReturnValue(adjusted);
        }
    }
}
//?}
