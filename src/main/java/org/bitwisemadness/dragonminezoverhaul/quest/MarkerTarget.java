//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * A resolved objective anchor: where the marker points and in which
 * dimension (charter issue #28 step 1, issue #29). A target with a
 * dimension other than the player's own still syncs - the client decides
 * how to present cross-dimension markers.
 *
 * @param dimension the dimension the target lives in
 * @param pos the target's anchor block
 */
public record MarkerTarget(ResourceLocation dimension, BlockPos pos) {
}
//?}
