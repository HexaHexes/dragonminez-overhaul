//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.client.gui.character.CharacterStatsScreen;
import com.dragonminez.client.util.NumberFormattingUtil;
import com.dragonminez.client.util.TextUtil;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The statistics menu loses its Strike DMG row (owner ruling: strike is
 * melee now - one physical channel). Two surfaces reference it and both
 * are cleaned here:
 *
 * <ul>
 * <li><b>The list view</b> ({@code renderStatisticsInfoList}): the row
 * index 1 is removed and the rows below shift up one 12px slot. The row's
 * Y is always {@code rowBase + index * 12} (rowBase = uiHeight/2 - 64),
 * so the index falls straight out of the stored value: row 1 parks
 * off-screen - no label, no hover, no tooltip - rows 2..7 shift, and the
 * value column follows. Tooltip cases keep their logical index, so every
 * surviving row keeps its own tooltip.</li>
 * <li><b>The hexagon view</b> ({@code renderStatisticsInfoHexagon}):
 * every strike_damage text (label and both tooltip lines) is re-keyed to
 * its melee_damage twin - the tooltip that quotes a scaling quotes STR's,
 * the melee channel's stat.</li>
 * </ul>
 *
 * <p>Client-array mixin rules and runClient verification apply; the
 * visual pass is the owner's in-game check.</p>
 */
@Mixin(value = CharacterStatsScreen.class, remap = false)
public final class StatisticsStrikeRowMixin {

    /** The screen's stats handle - declared on the target, so shadowing is legal. */
    @Shadow
    private StatsData statsData;

    private StatisticsStrikeRowMixin() {
    }

    /**
     * The first statistics row's Y ({@code uiHeight / 2 - 64}, the value
     * the target computes into its local), recovered from the active
     * screen so both handlers classify pixels the same way.
     *
     * @return the row base, or a sentinel that never matches a row
     */
    private static int cultivation$rowBase() {
        Screen screen = Minecraft.getInstance().screen;
        if (screen instanceof CharacterStatsScreen) {
            return cultivation$invoker(screen).cultivation$getUiHeight() / 2 - 64;
        }
        return Integer.MIN_VALUE;
    }

    /**
     * The invoker hop through {@code Object} - the runtime merge makes the
     * cast certain, but static analysis cannot see it (the pattern
     * {@link ScaledScreenInvoker} documents).
     *
     * @param screen the active screen
     * @return the UI-size invoker
     */
    private static ScaledScreenInvoker cultivation$invoker(Object screen) {
        return (ScaledScreenInvoker) screen;
    }

    /**
     * Compacts the list around the removed row: the stored row Y is
     * {@code rowBase + index * 12}, so the index is recoverable from the
     * value itself. Row 1 parks off-screen (label and hover die with it);
     * rows 2..7 shift up one slot.
     *
     * @param rowY the row's computed Y
     * @return the shifted Y
     */
    @ModifyVariable(method = "renderStatisticsInfoList", index = 48,
            at = @At(value = "STORE"))
    private int cultivation$compactRowY(int rowY) {
        int row = (rowY - cultivation$rowBase()) / 12;
        if (row == 1) {
            return rowY - 10000;
        }
        return row > 1 ? rowY - 12 : rowY;
    }

    /**
     * The value column follows the compacted rows: the Strike DMG value
     * (offset 12) is gone with its row, everything below shifts up one
     * slot, the header (above the base) passes through untouched.
     *
     * @param graphics the render target
     * @param font the font
     * @param text the value text
     * @param x the column x
     * @param y the row y
     * @param color the value colour
     * @param shadow the shadow flag
     */
    @Redirect(method = "renderStatisticsInfoList", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/client/util/TextUtil;drawCenteredStringWithBorder(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"))
    private void cultivation$compactValues(GuiGraphics graphics, Font font,
                                           Component text, int x, int y,
                                           int color, int shadow) {
        int offset = y - cultivation$rowBase();
        if (offset == 12) {
            return;
        }
        TextUtil.drawCenteredStringWithBorder(graphics, font, text, x,
                offset > 12 ? y - 12 : y, color, shadow);
    }

    /**
     * The hexagon view's strike texts become their melee twins: the label
     * reads Melee DMG and the tooltip lines carry melee_damage's wording -
     * with tooltip2 quoting STR scaling, the melee channel's stat, rather
     * than the SKP value the caller passed.
     *
     * @param screen the screen the text is built for
     * @param key the translation key
     * @param args the translation args
     * @return the (possibly re-keyed) component
     */
    @Redirect(method = "renderStatisticsInfoHexagon", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/client/gui/character/CharacterStatsScreen;tr(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent cultivation$meleeWording(CharacterStatsScreen screen,
                                                      String key, Object[] args) {
        if (key == null || !key.contains("strike_damage")) {
            return screen.tr(key, args);
        }
        String shifted = key.replace("strike_damage", "melee_damage");
        if (key.endsWith("tooltip2") && args != null && args.length > 0) {
            // A fresh array, not clone(): the mixin transformer chokes on
            // array-clone's invokevirtual form.
            Object[] fixed = new Object[args.length];
            System.arraycopy(args, 0, fixed, 0, args.length);
            fixed[0] = NumberFormattingUtil.formatUpToOneDecimal(
                    statsData.getStatScaling("STR"));
            return screen.tr(shifted, fixed);
        }
        return screen.tr(shifted, args);
    }
}
//?}
