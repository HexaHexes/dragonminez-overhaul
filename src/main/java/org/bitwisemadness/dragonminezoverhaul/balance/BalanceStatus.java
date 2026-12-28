//? if forge {
package org.bitwisemadness.dragonminezoverhaul.balance;

import com.dragonminez.common.config.ConfigManager;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The absorbed mod's {@code /bptp balance status} line (charter issue #42
 * step 3), rebuilt from its {@code BalanceCommands} bytecode so a boot
 * log reports exactly what the command would: the master switch, the
 * reference, DragonMineZ's own cap and the four effective overrides.
 *
 * <p>The line is emitted once the server is up and only while the suite
 * is on - a disabled config answers with silence, the way an absent mod
 * does.</p>
 */
public final class BalanceStatus {

    /** The mod ids the absorbed mod's own status line lists. */
    private static final List<String> SOURCE_MODS = List.of(
            "dragonminez", "dmzultra", "noeabosses", "dmzrevamp");

    private BalanceStatus() {
    }

    /**
     * The balance status line, word for word as the source builds it.
     * The defense slot is a String because the source prints
     * {@code "Revamp"} when dmzrevamp carries the fix instead.
     *
     * @param enabled the master switch
     * @param reference the effective reference level
     * @param dmzMax DragonMineZ's own configured cap
     * @param gravity whether the gravity override is live
     * @param progression whether the progression override is live
     * @param defense how the defense override is reported
     * @param tpCost whether the TP cost override is live
     * @param mods the loaded-mod roster, comma joined
     * @return the status line
     */
    public static String balanceLine(boolean enabled, int reference,
            int dmzMax, boolean gravity, boolean progression,
            String defense, boolean tpCost, String mods) {
        return "Balance enabled=" + enabled + ", reference=" + reference
                + ", DMZ max=" + dmzMax + ", effective overrides: gravity="
                + gravity + ", progression=" + progression + ", defense="
                + defense + ", TP cost=" + tpCost + ". " + mods;
    }

    /**
     * The per-player gravity breakdown, word for word as the source
     * builds it. Step 5's command sends it; nothing at boot can.
     *
     * @param machine the machine gravity the player is under
     * @param machineLimit the configured machine limit
     * @param net the net gravity after every factor
     * @param trainingBonus the training bonus G
     * @param hardStop the configured hard-stop threshold
     * @param tpFactor the TP factor gravity asks for
     * @return the gravity line
     */
    public static String gravityLine(double machine, int machineLimit,
            double net, double trainingBonus, double hardStop,
            double tpFactor) {
        return "Gravity: machine=" + machine + ", configured machine limit="
                + machineLimit + ", net=" + net + ", training bonus G="
                + trainingBonus + ", hard stop at=" + hardStop
                + ", TP factor=" + tpFactor;
    }

    /**
     * Reports the effective overrides once the server is up, so the boot
     * log answers what the source's status command would.
     *
     * @param event the server-started event
     */
    public static void onServerStarted(ServerStartedEvent event) {
        if (!OverhaulConfig.balanceFixesEnabled()) {
            return;
        }
        int dmzMax = ConfigManager.getServerConfig().getGameplay()
                .getMaxValue().intValue();
        boolean defense = OverhaulConfig.balanceFixDefense();
        String defenseLabel = ModList.get().isLoaded("dmzrevamp")
                ? "Revamp" : Boolean.toString(defense);
        DragonMineZOverhaul.LOGGER.info(balanceLine(
                OverhaulConfig.balanceFixesEnabled(),
                BalanceReference.referenceLevel(), dmzMax,
                OverhaulConfig.balanceFixGravity(),
                OverhaulConfig.balanceFixProgression(),
                defenseLabel,
                OverhaulConfig.balanceFixTpCost(), loadedMods()));
    }

    /** @return the absorbed mod's own "id version" roster, comma joined */
    private static String loadedMods() {
        ModList mods = ModList.get();
        return SOURCE_MODS.stream()
                .map(mods::getModContainerById)
                .flatMap(Optional::stream)
                .map(BalanceStatus::label)
                .collect(Collectors.joining(","));
    }

    private static String label(ModContainer container) {
        return container.getModId() + " "
                + container.getModInfo().getVersion();
    }
}
//?}