//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.yami.dmzsparking.client.menu.frame.StatsPage;
import com.yami.dmzsparking.menu.CharacterFit;
import com.yami.dmzsparking.menu.FrameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The statistics band loses its Strike DMG row (owner ruling: strike
 * is melee now - one physical channel), the frame-screen sibling of
 * WP2's DMZ-screen removal ({@code StatisticsStrikeRowMixin}). The
 * band draws rows through one {@code listRow} call whose y feeds the
 * label, the value and the hover together, so one redirect parks row
 * 1 off the plate and shifts the rows below up by one row - the
 * hover dies with the parked y. The row's values stay correct in the
 * hexagon, where the strike corner now reads as the melee corner
 * through {@code StatsTextsSeamMixin}.
 */
@Mixin(value = StatsPage.class, remap = false)
public final class StatisticsStrikeRowFrameMixin {

    private StatisticsStrikeRowFrameMixin() {
    }

    /**
     * Compacts the band around the removed row.
     *
     * @param self the plate's screen (the redirect receiver)
     * @param box the right plate
     * @param row the band row index
     * @return the shifted y (row 1 parks off the plate)
     */
    @Redirect(method = "rightPlate", at = @At(value = "INVOKE",
            target = "Lcom/yami/dmzsparking/client/menu/frame/StatsPage;"
                    + "listRow(Lcom/yami/dmzsparking/menu/FrameRules$Box;I)F"),
            remap = false)
    private float cultivation$compactBand(StatsPage self, FrameRules.Box box,
            int row) {
        float y = CharacterFit.statsListRow(box, row);
        if (row == 1) {
            return y - 10000.0F;
        }
        if (row > 1) {
            return y - (CharacterFit.statsListRow(box, row)
                    - CharacterFit.statsListRow(box, row - 1));
        }
        return y;
    }
}
//?}
