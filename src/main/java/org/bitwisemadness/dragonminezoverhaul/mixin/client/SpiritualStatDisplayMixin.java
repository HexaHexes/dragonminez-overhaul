//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.client.gui.character.CharacterStatsScreen;
import com.dragonminez.client.util.TextUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bitwisemadness.dragonminezoverhaul.init.ModAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The spiritual stat's display row (overhaul issue #1, WP2): a
 * "Spiritual: N" line in the stats menu's right column, below the
 * three realm ladders - cultivation's ladder block occupies
 * uiHeight/2 + 90..110 (its CharacterStatsLadderMixin), this line sits
 * at +120: a cross-repo coordinate contract noted in both PRs.
 *
 * <p>It is a value display, not a button: spiritual has no TP
 * purchase (no stat grows through TP - the owner's rule) - it grows
 * with spiritual meditation (M2), so there is nothing to click. The
 * coordinates are captured from `renderGravityInfo`'s own layout
 * reads - deliberately a different method than the ladder mixin uses,
 * because two mixins cannot redirect the same instruction.</p>
 */
@Mixin(value = CharacterStatsScreen.class, remap = false)
public final class SpiritualStatDisplayMixin {

    private static final int LINE_COLOR = 0xFFD8B8FF;
    /** Below the ladder block (uiHeight/2 + 90..110 from cultivation). */
    private static final int LINE_OFFSET = 120;
    private static final int COLUMN_OFFSET = 137;

    private static int cultivation$uiWidth;
    private static int cultivation$uiHeight;

    private SpiritualStatDisplayMixin() {
    }

    @Redirect(method = "renderGravityInfo", remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/client/gui/character/CharacterStatsScreen;getUiWidth()I"))
    private int cultivation$captureUiWidth(CharacterStatsScreen screen) {
        int width = invoker(screen).cultivation$getUiWidth();
        cultivation$uiWidth = width;
        return width;
    }

    @Redirect(method = "renderGravityInfo", remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/client/gui/character/CharacterStatsScreen;getUiHeight()I"))
    private int cultivation$captureUiHeight(CharacterStatsScreen screen) {
        int height = invoker(screen).cultivation$getUiHeight();
        cultivation$uiHeight = height;
        return height;
    }

    @Inject(method = "renderGravityInfo", remap = false, at = @At("RETURN"))
    private void cultivation$renderSpiritual(GuiGraphics graphics, int mouseX,
                                             int mouseY, CallbackInfo ci) {
        if (cultivation$uiWidth == 0 || cultivation$uiHeight == 0) {
            return;
        }
        if (Minecraft.getInstance().player == null) {
            return;
        }
        var spiritual = Minecraft.getInstance().player
                .getAttribute(ModAttributes.SPIRITUAL.get());
        if (spiritual == null) {
            return;
        }
        Component line = Component.translatable(
                "gui.dragonminez_overhaul.spiritual.display",
                (long) spiritual.getValue());
        TextUtil.drawStringWithBorder(graphics, Minecraft.getInstance().font, line,
                cultivation$uiWidth - COLUMN_OFFSET,
                cultivation$uiHeight / 2 + LINE_OFFSET, LINE_COLOR);
    }

    // The cast lives behind an Object-typed parameter: SpotBugs does
    // not infer argument provenance across calls, so the runtime merge
    // stays undetectable here (the same pattern as the ladder mixin).
    private static ScaledScreenInvoker invoker(Object screen) {
        return (ScaledScreenInvoker) screen;
    }
}
//?}
