//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.client.gui.radial.AbstractRadialNode;
import com.dragonminez.client.gui.radial.RadialNode;
import com.dragonminez.client.gui.radial.nodes.FlightSpeedNode;
import com.dragonminez.common.stats.StatsData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;
import org.bitwisemadness.dragonminezoverhaul.network.SetSpeedLimitC2S;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedLimitState;

/**
 * The speed limiter's radial control (overhaul issue #1 WP4):
 * derived from DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) - see
 * CREDITS.txt. Rides the flight-speed node's UX - a click resets to
 * 100%, the option panel walks 100% down to the floor in steps of
 * five, the wheel nudges - and the face text wears the live percent.
 * The optimistic client mirror is corrected by the server's echo.
 */
public final class SpeedLimitNode extends FlightSpeedNode {

    @Override
    public Component label(StatsData stats) {
        return Component.translatable("gui.dragonminez_overhaul.speed_limit");
    }

    @Override
    public boolean visible(StatsData stats) {
        return OverhaulConfig.speedLimitEnabled()
                && stats.getSkills().hasSkill("sprint");
    }

    @Override
    public boolean active(StatsData stats) {
        return SpeedLimitState.get(current()) < 100;
    }

    @Override
    public String faceText(StatsData stats) {
        return SpeedLimitState.get(current()) + "%";
    }

    @Override
    public int labelColor(StatsData stats) {
        return active(stats) ? GREEN : 0xFFFFFF;
    }

    @Override
    public void onSelect(StatsData stats) {
        setLimit(100);
        playToggle(false);
    }

    @Override
    public List<RadialNode> buildOptions() {
        List<RadialNode> options = new ArrayList<>();
        for (int value = 100; value >= 5; value -= 5) {
            options.add(new Option(value));
        }
        return options;
    }

    @Override
    public void adjustByWheel(StatsData stats, double delta) {
        if (delta == 0.0D) {
            return;
        }
        int current = SpeedLimitState.get(current());
        int next = Math.max(5, Math.min(100, current + (delta > 0.0D ? 5 : -5)));
        if (next != current) {
            setLimit(next);
            playClick();
        }
    }

    /**
     * @return the local player for the client-side mirror (null-safe)
     */
    private static net.minecraft.world.entity.player.Player current() {
        return Minecraft.getInstance().player;
    }

    /**
     * Sends the pick and mirrors it locally until the server echoes.
     *
     * @param value the wanted percent
     */
    private static void setLimit(int value) {
        OverhaulNetwork.CHANNEL.sendToServer(new SetSpeedLimitC2S(value));
        SpeedLimitState.setClient(value);
    }

    /**
     * One percent step in the option panel - green while it is the
     * held limit.
     */
    private static final class Option extends AbstractRadialNode {

        private final int value;

        private Option(int value) {
            this.value = value;
        }

        @Override
        public Component label(StatsData stats) {
            return Component.literal(value + "%");
        }

        @Override
        public ResourceLocation icon(StatsData stats) {
            return null;
        }

        @Override
        public boolean active(StatsData stats) {
            return SpeedLimitState.get(current()) == value;
        }

        @Override
        public int labelColor(StatsData stats) {
            return active(stats) ? GREEN : 0xFFFFFF;
        }

        @Override
        public void onSelect(StatsData stats) {
            setLimit(value);
            playClick();
        }
    }
}
//?}
