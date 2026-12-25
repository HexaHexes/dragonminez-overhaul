//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.common.init.block.entity.DragonBallBlockEntity;
import org.bitwisemadness.dragonminezoverhaul.client.DormantState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The dormant ball's halo suppression (issue #49): the halo/glow around a
 * gathered dragon ball draws from DragonMineZ's anonymous render layer,
 * gated on the renderer's own {@code isGathered} helper - the same helper
 * boosts the lightmap for gathered balls. Answering {@code false} while
 * this viewer's cooldown runs suppresses both at their one shared gate:
 * the layer early-returns, the gathered glow never fires, and a player
 * who is not on cooldown still sees the halo exactly as DragonMineZ
 * draws it.
 */
@Mixin(value = com.dragonminez.client.init.blocks.renderer.DragonBallBlockRenderer.class,
        remap = false)
public abstract class DormantBallHaloMixin {

    /**
     * Reads gathered balls as plain balls while this viewer is dormant for
     * their set - the visual is advisory, the blockstate itself untouched.
     *
     * @param blockEntity the ball being drawn
     * @param cir the callback (the gathered verdict)
     */
    @Inject(method = "isGathered", at = @At("HEAD"), cancellable = true,
            remap = false)
    private static void overhaul$dormantHalo(DragonBallBlockEntity blockEntity,
            CallbackInfoReturnable<Boolean> cir) {
        if (DormantState.isDormant(blockEntity.getBallSetId())) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }
}
//?}
