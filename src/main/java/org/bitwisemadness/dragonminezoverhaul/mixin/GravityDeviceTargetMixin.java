//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.init.block.entity.GravityDeviceBlockEntity;
import com.dragonminez.common.init.menu.menutypes.GravityDeviceMenu;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BalanceFixes;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.OverhaulConfigAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The gravity device menu's true target (charter issue #42, step 4; the
 * parity companion of the gravity balance fix): when the balance fix
 * pushes a machine's target gravity beyond the display's int clamp, the
 * menu answers the full target instead - client side only, so the
 * server's own training maths are untouched.
 */
@Mixin(value = GravityDeviceMenu.class, remap = false)
public abstract class GravityDeviceTargetMixin {

    @Shadow(remap = false)
    public GravityDeviceBlockEntity blockEntity;

    /**
     * Answers the full target gravity past the display clamp.
     *
     * @param cir the callback (the displayed target gravity)
     */
    @Inject(method = "getTargetGravity()I", at = @At("HEAD"),
            cancellable = true, remap = false, require = 1, allow = 1)
    private void overhaul$fullTarget(CallbackInfoReturnable<Integer> cir) {
        GravityDeviceBlockEntity entity = this.blockEntity;
        if (entity == null || entity.getLevel() == null
                || !entity.getLevel().isClientSide()) {
            return;
        }
        if (!BalanceFixes.active(
                OverhaulConfigAccess::fixGravityScaling)) {
            return;
        }
        int target = entity.getTargetGravity();
        if (target > Short.MAX_VALUE) {
            cir.setReturnValue(target);
        }
    }
}
//?}
