//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.common.init.block.entity.DragonBallBlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import org.bitwisemadness.dragonminezoverhaul.client.DormantState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The dormant ball's stone look (issue #49, owner-directed 2026-12-19):
 * while this viewer's cooldown for the ball's set runs, the model's
 * texture answer is the dormant stone texture - only for this viewer,
 * every frame, no chunk re-bake and no global state.
 *
 * <p>The look itself is DMZ Sparking's stone ball (owner ruling: reuse
 * Sparking's stone look): when {@code dmzsparking} is on the classpath
 * the stable {@code dmzsparking:textures/block/stone_dball*.png} paths
 * answer, per set; the referenced classes load only behind the
 * {@code isLoaded} branch. Packs without Sparking get this mod's own
 * minimal dormant texture. Runtime reference only - no asset or code
 * copying from Sparking (All Rights Reserved).</p>
 */
@Mixin(value = com.dragonminez.client.init.blocks.model.DragonBallBlockModel.class,
        remap = false)
public abstract class DormantBallTextureMixin {

    /**
     * Answers the dormant texture instead of the living ball's.
     *
     * @param blockEntity the ball being drawn
     * @param cir the callback (the texture the GeckoLib model binds)
     */
    @Inject(method = "getTextureResource(Lcom/dragonminez/common/init/block/"
            + "entity/DragonBallBlockEntity;)Lnet/minecraft/resources/"
            + "ResourceLocation;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void overhaul$dormantTexture(DragonBallBlockEntity blockEntity,
            CallbackInfoReturnable<ResourceLocation> cir) {
        if (!DormantState.isDormant(blockEntity.getBallSetId())) {
            return;
        }
        ResourceLocation dormant = DormantBallTextureMixin.dormantTexture(
                blockEntity.getBallSetId());
        if (dormant != null) {
            cir.setReturnValue(dormant);
        }
    }

    /**
     * Resolves the dormant texture for one set: Sparking's stone ball
     * where Sparking ships it, this mod's fallback elsewhere.
     *
     * @param ballSetId the ball's set id
     * @return the dormant texture to bind
     */
    private static ResourceLocation dormantTexture(String ballSetId) {
        return org.bitwisemadness.dragonminezoverhaul.client.DormantTextures
                .dormant(ballSetId, ModList.get().isLoaded("dmzsparking"));
    }
}
//?}
