//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The TP award's battle-power scaling (charter issue #42, step 2): the
 * pure rewrite applied at the return of DragonMineZ's
 * {@code StatsData.calculateTPGain(int, TpSource)}.
 *
 * <p>The composition needs only three numbers - the raw input, the
 * native result and the battle-power factor {@code B} - and never reads
 * the native multiplier {@code N}: cultivation's reflow mixin
 * <em>redirects</em> the {@code getTpSourceMultiplier} call inside this
 * very method, so our hook neither calls it nor redirects it. The folds
 * are exact in integer arithmetic:</p>
 *
 * <ul>
 * <li>{@code MULTIPLICATIVE}: {@code floor(native x B)} - with
 * cultivation on ({@code native = raw}) this is
 * {@code raw x combine(1, B)};</li>
 * <li>{@code ADDITIVE}: {@code native + floor(raw x (B - 1))} - with the
 * native gain standing in for {@code raw x N}, this is
 * {@code floor(raw x (N + B - 1))}, i.e. the base counts once; with
 * cultivation on it collapses to {@code floor(raw x B)}.</li>
 * </ul>
 *
 * <p>The factor applies to all eight {@link TpSource} values alike - the
 * scaling happens at this single grant point, so the resources write
 * downstream receives the already-scaled value and nothing double-applies
 * (the absorbed mod's passive-base preservation exists for its event-level
 * composition; a single-point rewrite has nothing to preserve). The
 * Noea-specific preservation mixin targets a mod this pack does not ship.</p>
 */
public final class TpAwardScaling {

    private TpAwardScaling() {
    }

    /**
     * Scales one native TP gain by the player's battle-power factor.
     *
     * @param raw the raw TP input DragonMineZ received
     * @param nativeGain the native result DragonMineZ computed
     * @param source which of the eight sources the gain came from
     * @param statsData the player's stats (reads the battle power)
     * @return the adjusted gain, byte-equal to the native gain when the
     *     feature is off or the factor is neutral
     */
    public static int scale(int raw, int nativeGain, TpSource source,
            StatsData statsData) {
        if (!OverhaulConfig.battlePowerTpEnabled()) {
            return nativeGain;
        }
        BattlePowerSettings settings = BattlePowerTp.settings();
        double factor = settings.multiplier(BattlePowerSources.getBattlePower(
                statsData, settings.source()));
        return scale(raw, nativeGain, factor, settings.stacking());
    }

    /**
     * The pure fold, explicit in its inputs - the matrix junit pins every
     * cell through this.
     *
     * @param raw the raw TP input
     * @param nativeGain the native result
     * @param factor the battle-power factor
     * @param stacking the configured stacking mode
     * @return the adjusted gain
     */
    public static int scale(int raw, int nativeGain, double factor,
            BattlePowerStacking stacking) {
        double safeFactor = Math.max(1.0D,
                BattlePowerSettings.finiteNonnegative(factor));
        int safeNative = Math.max(0, nativeGain);
        int safeRaw = Math.max(0, raw);
        if (safeFactor == 1.0D) {
            return safeNative;
        }
        if (stacking == BattlePowerStacking.MULTIPLICATIVE) {
            return (int) Math.min(Integer.MAX_VALUE,
                    Math.floor(safeNative * safeFactor));
        }
        long boost = (long) Math.floor(safeRaw * (safeFactor - 1.0D));
        return (int) Math.min(Integer.MAX_VALUE, safeNative + boost);
    }
}
//?}
