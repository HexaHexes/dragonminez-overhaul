//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.client.gui.radial.RadialNode;
import com.dragonminez.client.gui.radial.nodes.MovementNode;
import com.dragonminez.common.stats.StatsData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.bitwisemadness.dragonminezoverhaul.client.MovementSprintNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The movement category's sprint entry grows the speed limiter
 * (overhaul issue #1 WP4): derived from DragonMineZ-Overhaul by
 * Lirou Mage (GPL-3.0) - see CREDITS.txt. The stock entry is a plain
 * {@code SkillToggleNode}; the replacement is the same toggle with a
 * child, found by its translation key exactly like upstream - and
 * with the feature off it has no child, so nothing visible changes.
 */
@Mixin(value = MovementNode.class, remap = false)
public final class MovementNodeSpeedLimitMixin {

    private MovementNodeSpeedLimitMixin() {
    }

    /**
     * Swaps the sprint entry for the limiter-bearing twin.
     *
     * @param stats the viewer's stats
     * @param cir the category's child list
     */
    @Inject(method = "buildChildren", at = @At("RETURN"), cancellable = true,
            remap = false)
    private void cultivation$sprintWithLimiter(StatsData stats,
            CallbackInfoReturnable<List<RadialNode>> cir) {
        List<RadialNode> nodes = new ArrayList<>(cir.getReturnValue());
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).label(stats).getContents()
                    instanceof TranslatableContents translated
                    && "skill.dragonminez.sprint".equals(translated.getKey())) {
                nodes.set(i, new MovementSprintNode());
                break;
            }
        }
        cir.setReturnValue(nodes);
    }
}
//?}
