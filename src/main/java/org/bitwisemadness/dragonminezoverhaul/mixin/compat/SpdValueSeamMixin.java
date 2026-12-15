//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat;

import com.dragonminez.common.stats.StatsData;
import java.util.Locale;
import net.minecraftforge.fml.ModList;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRamp;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The speed <i>value</i> half of the OverhaulGate seam (owner report:
 * "the speed stat on the right pane is derived from STR instead of
 * SPD"). With the gate open, Sparking's statistics band shows its
 * re-keyed Speed row through {@code OverhaulStats.speed}, which
 * reflectively asks the absent {@code dmzrevamp} helper and falls back
 * to {@code getStrikeDamage} - and our channel mixin makes that melee,
 * i.e. STR. This pair fills the hole with our own SPD expression: the
 * SpeedRamp curve over the SPD stat, the same knob-driven fraction the
 * movement surface applies, shown as a percent like DMZ's native speed
 * row (and a percent-scaled maximum in the row's tooltip).
 */
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.StatsTexts",
        remap = false)
public final class SpdValueSeamMixin {

    private SpdValueSeamMixin() {
    }

    /**
     * The re-keyed row's value comes from SPD, not from the strike
     * getter the reflective fallback lands on.
     *
     * @param data the viewer's stats
     * @param row the statistics row
     * @param cir the callback (the SPD percent when this is row one)
     */
    @Inject(method = "valueText", at = @At("HEAD"), cancellable = true,
            remap = false)
    private static void cultivation$spdValue(StatsData data, int row,
            CallbackInfoReturnable<String> cir) {
        if (row == 1 && ourOverhaulLoaded()) {
            cir.setReturnValue(spdPercent(data));
        }
    }

    /**
     * The row's tooltip maximum is the top of the SPD curve, not the
     * melee maximum the reflective fallback returns.
     *
     * @param data the viewer's stats
     * @return the maximum as a percent number
     */
    @Redirect(method = "statistic", at = @At(value = "INVOKE",
            target = "Lcom/yami/dmzsparking/client/menu/frame/"
                    + "OverhaulStats;maxSpeed(Lcom/dragonminez/common/"
                    + "stats/StatsData;)D"), remap = false)
    private static double cultivation$spdMax(StatsData data) {
        return SpeedRamp.scaledBonusPercent(data.getConfiguredMaxValue(),
                OverhaulConfig.speedReferenceValue(),
                OverhaulConfig.speedReferenceBonus()) * 100.0D;
    }

    /**
     * @param data the viewer's stats
     * @return the SPD speed fraction as DMZ's percent wording
     */
    private static String spdPercent(StatsData data) {
        double fraction = SpeedRamp.scaledBonusPercent(
                data.getStats().getStrikePower(),
                OverhaulConfig.speedReferenceValue(),
                OverhaulConfig.speedReferenceBonus());
        return String.format(Locale.ROOT, "%.1f", fraction * 100.0D) + "%";
    }

    /**
     * @return true when our overhaul is present - the same condition
     *     the OverhaulGate seam opens the branches with
     */
    private static boolean ourOverhaulLoaded() {
        return ModList.get() != null
                && ModList.get().isLoaded("dragonminez_overhaul");
    }
}
//?}
