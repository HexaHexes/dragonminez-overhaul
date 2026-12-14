//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.stats;

import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Strike damage becomes the melee channel (overhaul issue #1, WP2f):
 * strike moves remain but inflict melee damage, and STR is the sole
 * physical stat (stock lang already says STR increases melee damage).
 * One redirect per getter covers every consumer - the combat
 * `start*` methods, the clash, the technique previews and the stats
 * display all read through these three entry points, and the melee
 * family carries its own form/multiplier path, so forms keep boosting
 * strike hits through it. Design decision recorded on overhaul#1;
 * reported to ftb#23 as the damage-source shape.
 */
@Mixin(value = StatsData.class, remap = false)
public final class StrikeDamageChannelMixin {

    private StrikeDamageChannelMixin() {
    }

    @Inject(method = "getStrikeDamage", at = @At("HEAD"), cancellable = true)
    private void cultivation$strikeIsMelee(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(((StatsData) (Object) this).getMeleeDamage());
    }

    @Inject(method = "getStrikeDamageNoForms", at = @At("HEAD"), cancellable = true)
    private void cultivation$strikeBaseIsMeleeBase(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(((StatsData) (Object) this).getMeleeDamageNoMultipliers());
    }

    @Inject(method = "getMaxStrikeDamage", at = @At("HEAD"), cancellable = true)
    private void cultivation$maxStrikeIsMaxMelee(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(((StatsData) (Object) this).getMaxMeleeDamage());
    }

    /**
     * The offense aggregate behind the energy/stamina/health cost
     * ratios drops its strike term: the channel is melee's now and the
     * melee half already sits in the sum - one physical channel. The
     * receiver rides along because that is the redirect contract.
     */
    @Redirect(method = "getReducedOffense", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/StatsData;getStrikeDamageNoBonus()D"))
    private double cultivation$noStrikeOffense(StatsData stats) {
        return 0.0D;
    }
}
//?}
