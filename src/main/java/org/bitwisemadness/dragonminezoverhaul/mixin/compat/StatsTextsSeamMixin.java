//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat;

import com.dragonminez.common.stats.StatsData;
import java.util.Locale;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRamp;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The narrow strike/speed display seam (owner rulings: "remove Strike
 * DMG entirely, in favor of Melee DMG" and "the speed stat ...
 * derived from SPD instead of ... STR").
 *
 * <p>The first attempt opened Sparking's whole OverhaulGate - correct
 * for the strike re-key, but the gate also switches battle power,
 * quests, fight odds, the scale warning and SelfTest's expectations
 * (all written for the original overhaul's content, which this pack
 * does not carry). Reverted; this mixin takes only the display
 * decisions instead, with the gate left closed:</p>
 *
 * <ul>
 * <li>the statistics list's strike row is parked by
 * {@code StatisticsStrikeRowFrameMixin} (the sibling of WP2's DMZ-screen
 * removal);</li>
 * <li>every {@code strike_damage} key maps to its {@code melee_damage}
 * twin, so the hexagon's strike corner becomes the melee corner -
 * values and all (our channel mixin already makes the strike getters
 * return melee);</li>
 * <li>the list's Speed row shows the SpeedRamp curve over the SPD stat
 * as a percent, not DMZ's resistance-based {@code getSpeed}.</li>
 * </ul>
 *
 * <p>All three targets are package-private, hence the string
 * {@code @Mixin} form and fully-disambiguated method descriptors (the
 * bare {@code statistic} selector once resolved to the wrong overload
 * and crashed the character menu).</p>
 */
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.StatsTexts",
        remap = false)
public final class StatsTextsSeamMixin {

    private StatsTextsSeamMixin() {
    }

    /**
     * The Speed row's value comes from SPD (the SpeedRamp curve), not
     * DMZ's resistance-based speed system.
     *
     * @param data the viewer's stats
     * @param row the statistics row
     * @param cir the callback (the SPD percent on the speed row)
     */
    @Inject(method = "valueText", at = @At("HEAD"), cancellable = true,
            remap = false)
    private static void cultivation$spdSpeedRow(StatsData data, int row,
            CallbackInfoReturnable<String> cir) {
        if (row == 7 && OverhaulConfig.speedEnabled()) {
            cir.setReturnValue(String.format(Locale.ROOT, "%.1f",
                    spdFraction(data) * 100.0D) + "%");
        }
    }

    /**
     * Strike keys wear their melee twins: this pack's rule is one
     * physical channel, so the hexagon's strike corner reads as the
     * melee corner (values included - the channel mixin points the
     * strike getters at melee).
     *
     * @param key the translation key
     * @param cir the callback (the re-keyed string)
     */
    @Inject(method = "statistic(Ljava/lang/String;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void cultivation$strikeIsMeleeKey(String key,
            CallbackInfoReturnable<String> cir) {
        if (key != null && key.contains("strike_damage")) {
            cir.setReturnValue(key.replace("strike_damage", "melee_damage"));
        }
    }

    /**
     * The (now melee) corner's tooltip quotes STR scaling - its own
     * text says Strength - rather than the SKP scaling the strike
     * corner used to carry.
     *
     * @param data the viewer's stats
     * @param stat the scaling key asked for
     * @return the scaling to quote
     */
    @Redirect(method = "hexCorner(Lcom/dragonminez/common/stats/StatsData;I)"
            + "Lcom/yami/dmzsparking/client/menu/frame/StatsTexts$Tip;",
            at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/StatsData;"
                    + "getStatScaling(Ljava/lang/String;)D"), remap = false)
    private static double cultivation$meleeQuotesStr(StatsData data,
            String stat) {
        return data.getStatScaling("SKP".equals(stat) ? "STR" : stat);
    }

    /**
     * @param data the viewer's stats
     * @return the SPD curve's fraction at the viewer's stat
     */
    private static double spdFraction(StatsData data) {
        return SpeedRamp.scaledBonusPercent(
                data.getStats().getStrikePower(),
                OverhaulConfig.speedReferenceValue(),
                OverhaulConfig.speedReferenceBonus());
    }
}
//?}
