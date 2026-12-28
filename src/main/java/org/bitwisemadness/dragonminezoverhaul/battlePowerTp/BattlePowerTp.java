//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The battle power TP scaling's entry point (charter issue #42, step 1):
 * the multiplier a player's battle power earns under the configured
 * settings.
 *
 * <p>The feature knob lives here: {@code battlePowerTp.enabled=false}
 * answers a neutral factor of 1.0 - every consumer scales by it, so off
 * means DragonMineZ's stock awards with no arithmetic at all. A config
 * whose anchors fail validation falls back to {@link
 * BattlePowerSettings#BALANCED} and says so exactly once - the config
 * file cannot spam the log on every re-read.</p>
 */
public final class BattlePowerTp {

    private static final Logger LOG =
            LoggerFactory.getLogger("dragonminez_overhaul");

    private static final String INVALID_CONFIG =
            "[battlePowerTp] Invalid anchor configuration; using the"
                    + " balanced defaults until the anchors are fixed";

    private static boolean warned;

    private BattlePowerTp() {
    }

    /**
     * The multiplier this player's battle power earns under the current
     * settings - the one number every TP award consumer scales by.
     *
     * @param statsData the player's stats
     * @return the scaling factor; 1.0 when the feature is off or the
     *     query carries no stats
     */
    public static double factor(StatsData statsData) {
        if (!OverhaulConfig.battlePowerTpEnabled() || statsData == null) {
            return 1.0D;
        }
        return settings().multiplier(BattlePowerSources.getBattlePower(
                statsData, settings().source()));
    }

    /**
     * The settings the config assembles, falling back to the balanced
     * defaults - reported once per JVM - when the anchors fail
     * validation.
     *
     * @return the settings to run
     */
    public static BattlePowerSettings settings() {
        BattlePowerSettings.Resolved resolved = BattlePowerSettings.of(
                BattlePowerSources.sourceOf(OverhaulConfig
                        .battlePowerSource()),
                BattlePowerSources.curveOf(OverhaulConfig
                        .battlePowerCurve()),
                BattlePowerSources.stackingOf(OverhaulConfig
                        .battlePowerStacking()),
                OverhaulConfig.bpLowAnchorBattlePower(),
                OverhaulConfig.bpLowAnchorMultiplier(),
                OverhaulConfig.bpMidAnchorBattlePower(),
                OverhaulConfig.bpMidAnchorMultiplier(),
                OverhaulConfig.bpTargetAnchorBattlePower(),
                OverhaulConfig.bpTargetAnchorMultiplier(),
                OverhaulConfig.bpMaxMultiplier());
        if (resolved.rejected() && !warned) {
            warned = true;
            LOG.warn(INVALID_CONFIG);
        }
        return resolved.settings();
    }

    /**
     * Writes one settings record back into the config (the command
     * surface's persistence) and saves the file.
     *
     * @param settings the settings to persist
     */
    public static void save(BattlePowerSettings settings) {
        OverhaulConfig.saveBpSettings(settings.source().name(),
                settings.curve().name(), settings.stacking().name(),
                settings.lowBattlePower(), settings.lowMultiplier(),
                settings.midBattlePower(), settings.midMultiplier(),
                settings.targetBattlePower(), settings.targetMultiplier(),
                settings.cap());
    }
}
//?}
