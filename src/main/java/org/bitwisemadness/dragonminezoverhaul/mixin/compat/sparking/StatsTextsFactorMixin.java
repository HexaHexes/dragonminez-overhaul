//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat.sparking;

import com.dragonminez.common.stats.StatsData;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sparking's stats texts show the combined factor and the battle-power
 * line (charter issue #42, step 4): the multiplier text rewrites to the
 * fold of the native value with our factor, and the breakdown parts gain
 * our line. Gated on Sparking by the compat plugin.
 */
@Pseudo
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.StatsTexts",
        remap = false)
public abstract class StatsTextsFactorMixin {

    /**
     * The multiplier text shows the combined factor. The redirect
     * handler takes only the receiver: mixin reads any further handler
     * parameter as a capture of the enclosing method's arguments (the
     * pack boot on alpha.64 rejected the former {@code double} that
     * way), so the native multiplier is read from a fresh call site
     * inside the handler - a different site than the redirected one,
     * hence no recursion.
     *
     * @param statsData the viewer's stats
     * @return the combined factor
     */
    @Redirect(method = "tpMultiplier", at = @At(value = "INVOKE", target =
            "Lcom/dragonminez/common/stats/StatsData;"
                    + "getTpTotalMultiplier()D"),
            remap = false, require = 1, allow = 1)
    private static double overhaul$displayTotal(StatsData statsData) {
        double nativeTotal = statsData.getTpTotalMultiplier();
        return BpView.view(statsData).settings()
                .combine(nativeTotal, BpView.view(statsData).multiplier());
    }

    /**
     * The breakdown parts gain the battle-power line.
     *
     * @param statsData the viewer's stats
     * @param cir the callback (the breakdown parts list)
     */
    @Inject(method = "tpParts", at = @At("RETURN"), cancellable = true,
            remap = false, require = 1, allow = 1)
    private static void overhaul$breakdown(StatsData statsData,
            CallbackInfoReturnable<List<Component>> cir) {
        double factor = BpView.view(statsData).multiplier();
        List<Component> parts = cir.getReturnValue();
        parts.add(Component.translatable(
                "gui.dragonminez_overhaul.battle_power.factor",
                String.format(java.util.Locale.ROOT, "%.2f", factor)));
        cir.setReturnValue(parts);
    }
}
//?}
