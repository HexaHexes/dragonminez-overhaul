//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat;

import com.yami.dmzsparking.compat.OverhaulGate;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Sparking replacement seam (overhaul#1's rule: wire the overlap
 * explicitly through their switches or a mixin seam): Sparking's
 * compat gate looks for the original overhaul's mod id
 * ({@code dmzrevamp}), which this pack does not carry, so every
 * {@code OverhaulStats} branch stayed dormant and the frame's
 * statistics band kept showing "Strike DMG" (the owner's report).
 * This injection opens the gate when <b>our</b>
 * {@code dragonminez_overhaul} is present instead - Sparking then
 * sheds the duplicate speed row (seven rows), re-keys the strike row
 * to Speed and routes its value/tooltip through the same branches it
 * wrote for the original.
 *
 * <p>Safe by construction: every gated path degrades when the
 * reflective {@code com.dmzrevamp.*} classes are absent - {@code flag}
 * reads null as false (prestige stays off), {@code cost} falls back to
 * -1 (the DMZ display) and {@code number} returns the DMZ default it
 * is handed (the strike getters, which our channel mixin already
 * points at melee). Frame routing is untouched: {@code takeOver} only
 * diverges for {@code OVERHAUL_EXTENDS} pages, an empty set here. The
 * class lives in Sparking, so without Sparking installed the mixin
 * simply never applies - the family precedent cultivation already
 * ships by.</p>
 */
@Mixin(value = OverhaulGate.class, remap = false)
public final class OverhaulGateSeamMixin {

    private OverhaulGateSeamMixin() {
    }

    /**
     * @param cir the callback (forced true with our overhaul present)
     */
    @Inject(method = "loaded", at = @At("HEAD"), cancellable = true,
            remap = false)
    private static void overhaul$present(
            CallbackInfoReturnable<Boolean> cir) {
        if (ModList.get() != null
                && ModList.get().isLoaded("dragonminez_overhaul")) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }
}
//?}
