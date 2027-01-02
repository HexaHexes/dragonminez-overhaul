//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat.sparking;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeSystem;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sparking's prestige seam (issue #1 WP5, the Sparking replacement rule):
 * the statistics frame's two gated reads answer from our config and our
 * multipliers instead of the inert {@code OverhaulGate} +
 * {@code LevelingRevampConfig} pair the pack never satisfies - the
 * switch this replacement flips, documented here and nowhere else. The
 * frame's ungated reflections ({@code count}, {@code canPrestige}, the
 * tip multipliers, the confirmation screen) already resolve against our
 * fork-named classes, so these two injects are the whole seam; the gate
 * itself stays closed.
 *
 * <p>Both targets are static, so both handlers are static. The plugin
 * routes this file on Sparking's presence like the rest of the
 * {@code compat.sparking} set.</p>
 */
@Pseudo
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.OverhaulStats",
        remap = false)
public abstract class OverhaulStatsPrestigeSeamMixin {

    /**
     * Prestige's master switch reads our knob (and the foreign-mod
     * check), not the gate.
     *
     * @param cir the callback (whether prestige shows)
     */
    @Inject(method = "prestigeEnabled()Z", at = @At("HEAD"),
            cancellable = true, remap = false)
    private static void overhaul$prestigeEnabled(
            CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(PrestigeSystem.enabled());
    }

    /**
     * The TP line's prestige multiplier reads ours.
     *
     * @param data the viewer's stats
     * @param cir the callback (the multiplier)
     */
    @Inject(method = "prestigeTp(Lcom/dragonminez/common/stats/"
            + "StatsData;)D", at = @At("RETURN"), cancellable = true,
            remap = false)
    private static void overhaul$prestigeTp(StatsData data,
            CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(PrestigeSystem.tpMultiplier(data));
    }
}
//?}
