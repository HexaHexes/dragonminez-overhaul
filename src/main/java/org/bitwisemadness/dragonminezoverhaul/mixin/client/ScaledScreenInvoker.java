//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.client.gui.character.util.ScaledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reaches ScaledScreen's protected UI-size accessors - declared ON
 * ScaledScreen itself, so an invoker is legitimate (mixin rule 1 only
 * forbids reaching members a class inherits). Callers hop through an
 * Object-typed parameter for SpotBugs (the runtime merge is invisible
 * to static analysis, and argument provenance is not tracked across
 * calls).
 */
@Mixin(value = ScaledScreen.class, remap = false)
public interface ScaledScreenInvoker {

    /**
     * @return the UI-space width the menus lay out in
     */
    @Invoker("getUiWidth")
    int cultivation$getUiWidth();

    /**
     * @return the UI-space height the menus lay out in
     */
    @Invoker("getUiHeight")
    int cultivation$getUiHeight();
}
//?}
