//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeSystem;
import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.stats.StatsData;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpSnapshot;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The character stats screen's battle-power line (charter issue #42,
 * step 4): the existing "Multiplier" row keeps its label (A40 canon) and
 * shows the combined factor - DragonMineZ's native source multiplier
 * folded with ours and with prestige - and the tooltip gains one line
 * quoting our factor alone.
 *
 * <p>The row's one {@code getTpSourceMultiplier} call is the redirect
 * target: DragonMineZ 2.2.1 no longer calls {@code getTpTotalMultiplier}
 * from this screen at all, so the earlier target never matched and the
 * handler's captured-result shape was not a legal {@code @Redirect}
 * either (the pack's client crash of 2026-12-30 - fixed here). The
 * handler computes the native figure itself at a fresh call site, the
 * same shape cultivation's reflow redirect uses.</p>
 *
 * <p>Both rewrites no-op when no snapshot has arrived: the display reads
 * the synced view, never the server-only calculators. The fold order is
 * battle power first, prestige outermost - the award chain's order.</p>
 */
@Mixin(value = com.dragonminez.client.gui.character.CharacterStatsScreen.class,
        remap = false)
public abstract class StatsScreenFactorMixin {

    @Shadow(remap = false)
    private StatsData statsData;

    /**
     * The multiplier row shows DragonMineZ's native source multiplier
     * folded with the battle-power factor and the prestige multiplier.
     *
     * @param statsData the screen's stats
     * @param source the displayed TP source
     * @return the combined factor
     */
    @Redirect(method = "renderTpMultiplierInfo(Lnet/minecraft/client/gui/"
            + "GuiGraphics;II)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/dragonminez/common/stats/StatsData;"
                            + "getTpSourceMultiplier(Lcom/dragonminez/common"
                            + "/config/TpSource;)D"),
            remap = false, require = 1, allow = 1)
    private double overhaul$combinedTotal(StatsData statsData,
            TpSource source) {
        double nativeTotal = statsData.getTpSourceMultiplier(source);
        BpSnapshot view = BpView.view(statsData);
        double combined = view.settings()
                .combine(nativeTotal, view.multiplier());
        return combined * PrestigeSystem.tpMultiplier(statsData);
    }

    /**
     * The tooltip gains the battle-power line (AQUA, like the native
     * boost rows).
     *
     * @param lines the tooltip's line list
     * @return the list with our line appended
     */
    @ModifyArg(method = "renderTpMultiplierInfo(Lnet/minecraft/client/gui/"
            + "GuiGraphics;II)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/dragonminez/client/util/TextUtil;"
                            + "renderAdvancedTooltip(Lnet/minecraft/client/gui/"
                            + "GuiGraphics;Lnet/minecraft/client/gui/Font;IIII"
                            + "Lnet/minecraft/network/chat/Component;"
                            + "Ljava/util/List;Ljava/util/List;I)V"),
            index = 8, remap = false, require = 1, allow = 1)
    private List<Component> overhaul$appendFactorLine(List<Component> lines) {
        if (this.statsData == null) {
            return lines;
        }
        double factor = BpView.view(this.statsData).multiplier();
        lines.add(Component.translatable(
                "gui.dragonminez_overhaul.battle_power.factor",
                String.format(java.util.Locale.ROOT, "%.2f", factor))
                .withStyle(net.minecraft.ChatFormatting.AQUA));
        return lines;
    }
}
//?}
