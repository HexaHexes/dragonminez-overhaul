//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.combat;

import com.dragonminez.common.combat.clash.StrikeClash;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The clash power weighs {@code melee + strike} (overhaul issue #1):
 * with the strike channel collapsed into melee that sum would count
 * the one physical channel twice, so the strike term returns zero and
 * the clash keeps weighing melee exactly once.
 *
 * <p>The sum lives in {@code lambda$power$1} - the {@code map} lambda
 * inside {@code power}; the synthetic name is stable for this jar, the
 * same pattern {@link StrikeDamageTypeMixin} relies on. The handler is
 * static because the lambda method is.</p>
 */
@Mixin(value = StrikeClash.class, remap = false)
public final class StrikeClashPowerMixin {

    private StrikeClashPowerMixin() {
    }

    /**
     * The strike half of the clash power - gone with the channel.
     *
     * @param stats the clashant's stats (the term is zero either way)
     * @return zero, leaving the melee half untouched
     */
    @Redirect(method = "lambda$power$1", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/StatsData;getStrikeDamage()D"))
    private static double cultivation$noStrikePower(StatsData stats) {
        return 0.0D;
    }
}
//?}
