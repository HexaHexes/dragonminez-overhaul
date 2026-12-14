//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.speed;

import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.techniques.KiAttackData;
import com.dragonminez.common.stats.techniques.TechniqueDispatcher;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedCurves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * SPD boosts ki attack speed (overhaul issue #1 WP2c): the dispatcher's
 * speed read is multiplied by {@code 1 + spdAttackIncrease}. Design
 * derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) - see
 * CREDITS.txt.
 *
 * <p>The redirect only receives the speed's receiver, so the stats come
 * from a HEAD capture into a static field (one server thread; the
 * capture is written and read within the same dispatch).</p>
 *
 * <p>{@code executeKiAttack} returns {@code boolean}, so the HEAD
 * capture must take {@link CallbackInfoReturnable} - a plain
 * {@code CallbackInfo} fails at mixin apply time (the pack crash that
 * shipped with alpha.19; gametest never loads this class). The capture
 * does not cancel, so the original return proceeds untouched.</p>
 */
@Mixin(value = TechniqueDispatcher.class, remap = false)
public abstract class KiAttackSpeedMixin {

    /** The stats of the dispatch currently running. */
    private static StatsData cultivation$currentStats;

    private KiAttackSpeedMixin() {
    }

    @Inject(method = "executeKiAttack", at = @At("HEAD"))
    private static void cultivation$captureStats(LivingEntity owner, Level level,
                                                KiAttackData data, StatsData statsData,
                                                float chargeMultiplier,
                                                CallbackInfoReturnable<Boolean> cir) {
        cultivation$currentStats = statsData;
    }

    @Redirect(method = "executeKiAttack", remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/techniques/KiAttackData;getSpeed()F"))
    private static float cultivation$boostKiAttackSpeed(KiAttackData kiAttack) {
        StatsData stats = cultivation$currentStats;
        cultivation$currentStats = null;
        if (stats == null) {
            return kiAttack.getSpeed();
        }
        return (float) (kiAttack.getSpeed()
                * (1.0D + SpeedCurves.spdAttackSpeedIncrease(stats)));
    }
}
//?}
