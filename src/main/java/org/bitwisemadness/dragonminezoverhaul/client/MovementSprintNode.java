//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.client.gui.radial.RadialNode;
import com.dragonminez.client.gui.radial.nodes.SkillToggleNode;
import com.dragonminez.common.network.C2S.UpdateSkillC2S;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.stats.StatsData;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The movement radial's sprint entry carrying the speed limiter as
 * its child (overhaul issue #1 WP4): derived from DragonMineZ-
 * Overhaul by Lirou Mage (GPL-3.0) - see CREDITS.txt. The toggle is
 * exactly what {@code MovementNode} builds inline - same label, icon,
 * predicates and packet - so replacing the stock entry changes nothing
 * until the limiter has something to show; with the feature off the
 * child list is empty and the entry behaves like the original.
 */
public final class MovementSprintNode extends SkillToggleNode {

    /**
     * The stock sprint toggle, plus the limiter child.
     */
    public MovementSprintNode() {
        super(Component.translatable("skill.dragonminez.sprint"), icon("sprint"),
                stats -> stats.getSkills().hasSkill("sprint"),
                stats -> stats.getSkills().isSkillActive("sprint"),
                (stats, was) -> NetworkHandler.sendToServer(new UpdateSkillC2S(
                        UpdateSkillC2S.SkillAction.TOGGLE, "sprint", 0)));
    }

    @Override
    protected List<RadialNode> buildChildren(StatsData stats) {
        if (!OverhaulConfig.speedLimitEnabled()) {
            return List.of();
        }
        return List.of(new SpeedLimitNode());
    }
}
//?}
