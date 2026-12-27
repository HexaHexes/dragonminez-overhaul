//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.TpAwardScaling;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rewrites DragonMineZ's TP award at its single grant point (charter
 * issue #42, step 2): the raw input is captured at the head of
 * {@code calculateTPGain(int, TpSource)}, and at the return the native
 * result is rewritten through {@link TpAwardScaling#scale} - the
 * battle-power factor folded in per the configured stacking.
 *
 * <p>This is an <em>inject</em>, never a redirect: cultivation's reflow
 * mixin owns the redirect on the inner {@code getTpSourceMultiplier}
 * call inside this very method (A40.1), and two redirects on one call
 * site collide. Composition falls out of the coexistence - with
 * cultivation on, the native result already reads its neutral reflow
 * value, so our fold lands on {@code raw x combine(1, B)} exactly. The
 * raw input rides a thread-local because {@code StatsData} is a
 * long-lived capability object, not a per-call packet.</p>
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
     * Rewrites the native gain with the battle-power factor folded in.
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
        int adjusted = TpAwardScaling.scale(captured[0],
                cir.getReturnValueI(), source, self);
        if (adjusted != cir.getReturnValueI()) {
            cir.setReturnValue(adjusted);
        }
    }
}
//?}
