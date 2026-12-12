//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.resources;

import com.dragonminez.common.stats.character.Resources;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.util.Precision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Makes DragonMineZ' resource rounding step configurable.
 *
 * <p>Stock {@code Resources.roundToQuarter} rounds ki, stamina and poise to
 * quarter units ({@code round(v * 4) / 4}) inside {@code clampToMax}, which
 * every resource set funnels through. This overwrite rounds to the
 * configured {@code resourceStorageStep} instead - defaulting to the stock
 * quarter, so behaviour is unchanged until a server retunes it, and {@code
 * 0} stores raw floats (the decimal-precision requirement of the stat
 * rework, overhaul issue #1).</p>
 *
 * <p>The target is a private static pure method, so this single overwrite
 * covers every resource set. The mixin config sets {@code require = 1}: if
 * DragonMineZ renames or reshapes the method, the gametest boot fails
 * loudly instead of silently losing precision control.</p>
 */
@Mixin(Resources.class)
public final class ResourcePrecisionMixin {

    /**
     * Replaces stock quarter rounding with the configured step.
     *
     * <p>{@code remap = false}: {@code roundToQuarter} is DragonMineZ' own
     * method, not a Minecraft member - its name is identical in every
     * mapping, so there is nothing for the annotation processor to map.</p>
     *
     * @param value the raw resource value
     * @return the value rounded to the configured step
     */
    @Overwrite(remap = false)
    private static float roundToQuarter(float value) {
        return Precision.roundToStep(value, OverhaulConfig.storageStep());
    }
}
//?}
