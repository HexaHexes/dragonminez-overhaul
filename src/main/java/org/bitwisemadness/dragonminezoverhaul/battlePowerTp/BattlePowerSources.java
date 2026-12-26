//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.SecondaryStatEffects;
import java.util.Locale;

/**
 * Which battle power a scaling run reads (charter issue #42, step 1),
 * from DragonMine Z's {@link StatsData}.
 *
 * <p>{@code CURRENT_FORM} is DragonMineZ's own exact battle power -
 * {@code getBattlePowerExact()} - guarded against re-entrancy: the
 * accessor walks the very multiplier paths this scaling hooks, so a query
 * inside one of those paths must not recurse (the absorbed mod keeps the
 * same {@code ThreadLocal} guard for the same reason, read from its
 * bytecode).</p>
 *
 * <p><b>{@code BASE_FORM} is mid-absorption.</b> The absorbed mod
 * recomputes the underlying strength from the six raw stats - weighted by
 * DragonMineZ's effect multipliers, then bonus stats, base-form
 * penalties (curios-aware weights and the gravity reduction), a
 * power-release term and - under Noea - absorption power. This class
 * implements the weighted-stat recompute (raw stats times their effective
 * multipliers, honouring DragonMineZ's multiply-instead-of-add switch);
 * the bonus-stat pass, the base-form penalties and the Noea term are
 * <b>not yet transcribed</b> - their pinned notes live on issue #43.
 * Until they land, {@code BASE_FORM} reads the plain weighted strength:
 * exact for a fresh character, low for a developed one (bonus stats and
 * penalties only ever add). The divergence is deliberate and loud - a
 * guessed transcription of the gravity/curios arithmetic would be silent
 * and wrong.</p>
 */
public final class BattlePowerSources {

    private static final String[] STAT_NAMES =
            {"STR", "SKP", "RES", "VIT", "PWR", "ENE"};

    /**
     * Re-entrancy marker: the {@link StatsData} a battle-power query is
     * already running for. Non-null while the query's own multiplier
     * paths call back into {@link #current(StatsData)}.
     */
    private static final ThreadLocal<StatsData> STATISTICAL_QUERY =
            new ThreadLocal<>();

    private BattlePowerSources() {
    }

    /**
     * Whether this query is the one already running - the caller's own
     * multiplier paths answering the question they asked.
     *
     * @param statsData the query's subject
     * @return true when this exact subject is mid-query
     */
    public static boolean isStatisticalQuery(StatsData statsData) {
        return STATISTICAL_QUERY.get() == statsData;
    }

    /**
     * The active battle power including the worn form's transformations:
     * DragonMineZ's exact battle power.
     *
     * @param statsData the player's stats
     * @return the exact battle power, sanitised
     */
    public static double current(StatsData statsData) {
        StatsData prior = STATISTICAL_QUERY.get();
        double exact;
        try {
            STATISTICAL_QUERY.set(statsData);
            exact = statsData.getBattlePowerExact();
        } finally {
            if (prior == null) {
                STATISTICAL_QUERY.remove();
            } else {
                STATISTICAL_QUERY.set(prior);
            }
        }
        return sanitize(exact);
    }

    /**
     * The battle power the configured source reads.
     *
     * @param statsData the player's stats
     * @param source which power to read
     * @return the battle power, sanitised
     */
    public static double getBattlePower(StatsData statsData,
            BattlePowerSource source) {
        if (source == BattlePowerSource.CURRENT_FORM) {
            return current(statsData);
        }
        return base(statsData);
    }

    /**
     * The underlying strength: the six raw stats weighted by their
     * effective multipliers. The bonus-stat pass, the base-form penalties
     * and the Noea term are pending (see the class javadoc) - this reads
     * low for developed characters, never high.
     *
     * @param statsData the player's stats
     * @return the weighted strength, sanitised
     */
    public static double base(StatsData statsData) {
        var stats = statsData.getStats();
        int[] raw = {stats.getStrength(), stats.getStrikePower(),
                stats.getResistance(), stats.getVitality(),
                stats.getKiPower(), stats.getEnergy()};
        double total = 0.0D;
        for (int i = 0; i < STAT_NAMES.length; i++) {
            String name = STAT_NAMES[i];
            double effects = statsData.getEffectsMultiplier(name);
            SecondaryStatEffects secondary =
                    statsData.getSecondaryStatEffects();
            double statEffect = secondary == null ? 0.0D
                    : secondary.getMultiplier(name);
            // DragonMineZ's own switch: true multiplies the two effect
            // layers, false folds them additively around 1.
            boolean multiplyInsteadOfAdd = com.dragonminez.common.config.
                    ConfigManager.getServerConfig().getGameplay()
                    .getMultiplicationInsteadOfAdditionForMultipliers();
            double effective = multiplyInsteadOfAdd
                    ? effects * statEffect
                    : 1.0D + (effects - 1.0D) + (statEffect - 1.0D);
            total += raw[i] * effective;
        }
        return sanitize(total);
    }

    private static double sanitize(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, value);
    }

    /**
     * The source the configured name names, falling back to
     * {@code BASE_FORM} for anything else.
     *
     * @param name the config's source name
     * @return the enum value
     */
    public static BattlePowerSource sourceOf(String name) {
        if (name == null) {
            return BattlePowerSource.BASE_FORM;
        }
        return switch (name.toUpperCase(Locale.ROOT)) {
            case "CURRENT_FORM" -> BattlePowerSource.CURRENT_FORM;
            default -> BattlePowerSource.BASE_FORM;
        };
    }

    /**
     * The curve the configured name names, falling back to
     * {@code PROGRESSIVE_POWER} for anything else.
     *
     * @param name the config's curve name
     * @return the enum value
     */
    public static BattlePowerCurve curveOf(String name) {
        if (name == null) {
            return BattlePowerCurve.PROGRESSIVE_POWER;
        }
        return switch (name.toUpperCase(Locale.ROOT)) {
            case "LEGACY_LINEAR" -> BattlePowerCurve.LEGACY_LINEAR;
            default -> BattlePowerCurve.PROGRESSIVE_POWER;
        };
    }

    /**
     * The stacking the configured name names, falling back to
     * {@code ADDITIVE} for anything else.
     *
     * @param name the config's stacking name
     * @return the enum value
     */
    public static BattlePowerStacking stackingOf(String name) {
        if (name == null) {
            return BattlePowerStacking.ADDITIVE;
        }
        return switch (name.toUpperCase(Locale.ROOT)) {
            case "MULTIPLICATIVE" -> BattlePowerStacking.MULTIPLICATIVE;
            default -> BattlePowerStacking.ADDITIVE;
        };
    }
}
//?}
