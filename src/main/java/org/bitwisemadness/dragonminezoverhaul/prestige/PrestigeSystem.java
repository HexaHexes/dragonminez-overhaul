//? if forge {
package org.bitwisemadness.dragonminezoverhaul.prestige;

import org.bitwisemadness.dragonminezoverhaul.compat.DmzPrestigeCompat;
import com.dragonminez.common.stats.StatsData;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * Prestige's rules and multipliers (design derived from
 * DragonMineZ-Overhaul by lirou-coder, GPL-3.0 - see CREDITS.txt).
 *
 * <p>Sparking's statistics frame reaches the entry points below by
 * reflection ({@code Class.getMethod} with an exact
 * {@code (StatsData)} parameter), so they are public static with those
 * exact names: {@code count}, {@code canPrestige}, {@code tpMultiplier},
 * {@code scaleMultiplier}, {@code masteryMultiplier},
 * {@code storyDifficultyMultiplier}. Everything funnels through
 * {@link #enabled()} - the config knob plus the foreign-mod check - so a
 * disabled knob answers neutral everywhere: {@code false} for
 * eligibility, 1.0 for every multiplier.</p>
 *
 * <p>Eligibility follows DragonMineZ's own level cap (owner ruling):
 * the stat-derived level against {@code getConfiguredMaxValue()}, guarded
 * by {@code maxValue > 1} because DragonMineZ pins the level at 1
 * whenever the cap is not a real one. The {@code prestige.requiredLevel}
 * knob overrides the cap when set above zero.</p>
 *
 * <p>The award fold ({@link #foldAward(int, StatsData)}) scales real TP
 * gains at the award returns (owner ruling): it composes after
 * cultivation's A40.1 reflow and after the battle-power fold, so the
 * chain reads raw x reflow x battle power x prestige exactly once.</p>
 */
public final class PrestigeSystem {

    private PrestigeSystem() {
    }

    /**
     * The one gate: our knob, and no other prestige mod installed.
     *
     * @return whether prestige runs in this pack
     */
    public static boolean enabled() {
        return OverhaulConfig.prestigeEnabled()
                && !DmzPrestigeCompat.isPresent();
    }

    /**
     * How often this character has prestiged.
     *
     * @param data the player's stats
     * @return the count, never negative
     */
    public static int count(StatsData data) {
        return data instanceof PrestigeDataAccess access
                ? access.overhaul$getPrestigeCount() : 0;
    }

    /**
     * Records a new prestige count.
     *
     * @param data the player's stats
     * @param count the count to store
     */
    public static void setCount(StatsData data, int count) {
        if (data instanceof PrestigeDataAccess access) {
            access.overhaul$setPrestigeCount(count);
        }
    }

    /**
     * The cached eligibility answer (refreshed on every save).
     *
     * @param data the player's stats
     * @return whether prestige is available right now
     */
    public static boolean canPrestige(StatsData data) {
        if (!enabled()) {
            return false;
        }
        if (data instanceof PrestigeDataAccess access
                && access.overhaul$isPrestigeEligibilityKnown()) {
            return access.overhaul$isPrestigeEligible();
        }
        return canPrestigeAuthoritative(data);
    }

    /**
     * Recomputes eligibility from the level rule (no cache).
     *
     * @param data the player's stats
     * @return whether the level rule passes right now
     */
    public static boolean canPrestigeAuthoritative(StatsData data) {
        if (!enabled()) {
            return false;
        }
        return eligible(data.getLevel(),
                OverhaulConfig.prestigeRequiredLevel(),
                data.getConfiguredMaxValue());
    }

    /**
     * The pure level rule, explicit in its inputs - the junit pins the
     * cap, the knob override and the {@code maxValue <= 1} guard.
     *
     * @param level the character's stat-derived level
     * @param configuredRequiredLevel the knob (0 = follow the DMZ cap)
     * @param maxValue DragonMineZ's configured level cap
     * @return whether the level rule passes
     */
    public static boolean eligible(int level, int configuredRequiredLevel,
            int maxValue) {
        if (configuredRequiredLevel > 0) {
            return level >= configuredRequiredLevel;
        }
        if (maxValue <= 1) {
            return false;
        }
        return level >= maxValue;
    }

    /**
     * The TP multiplier: scales real TP gains at the award returns.
     *
     * @param data the player's stats
     * @return 1.0 while disabled, else 1 + count x the knob
     */
    public static double tpMultiplier(StatsData data) {
        return enabled()
                ? fromCount(count(data),
                        OverhaulConfig.prestigeTpBonusPerPrestige())
                : 1.0D;
    }

    /**
     * The scale multiplier shown in Sparking's prestige tip.
     *
     * @param data the player's stats
     * @return 1.0 while disabled, else 1 + count x the knob
     */
    public static double scaleMultiplier(StatsData data) {
        return enabled()
                ? fromCount(count(data),
                        OverhaulConfig.prestigeScaleBonusPerPrestige())
                : 1.0D;
    }

    /**
     * The form-mastery multiplier shown in Sparking's prestige tip.
     *
     * @param data the player's stats
     * @return 1.0 while disabled, else 1 + count x the knob
     */
    public static double masteryMultiplier(StatsData data) {
        return enabled()
                ? fromCount(count(data),
                        OverhaulConfig.prestigeMasteryBonusPerPrestige())
                : 1.0D;
    }

    /**
     * The story-reward multiplier.
     *
     * @param data the player's stats
     * @return 1.0 while disabled, else 1 + count x the knob
     */
    public static double storyRewardMultiplier(StatsData data) {
        return enabled()
                ? fromCount(count(data),
                        OverhaulConfig.prestigeStoryRewardBonusPerPrestige())
                : 1.0D;
    }

    /**
     * The story-difficulty multiplier shown in Sparking's prestige tip.
     *
     * @param data the player's stats
     * @return 1.0 while disabled, else 1 + count x the knob
     */
    public static double storyDifficultyMultiplier(StatsData data) {
        return enabled()
                ? fromCount(count(data),
                        OverhaulConfig
                                .prestigeStoryDifficultyIncreasePerPrestige())
                : 1.0D;
    }

    /**
     * The pure multiplier fold: 1 + count x bonus, count floored at 0.
     *
     * @param count the prestige count
     * @param bonusPerPrestige the per-prestige bonus knob
     * @return the multiplier, at least 1.0 for a sane knob
     */
    public static double fromCount(int count, double bonusPerPrestige) {
        double safeCount = Math.max(0, count);
        double safeBonus = Math.max(0.0D, bonusPerPrestige);
        return 1.0D + safeCount * safeBonus;
    }

    /**
     * DragonMineZ's own difficulty display rounding.
     *
     * @param value the raw difficulty value
     * @return the value rounded to two decimals, 1.0 when not finite
     */
    public static double roundedDifficultyValue(double value) {
        if (!Double.isFinite(value)) {
            return 1.0D;
        }
        return Math.round(value * 100.0D) / 100.0D;
    }

    /**
     * The prestige fold on one TP award, gated: neutral while disabled.
     *
     * @param gain the award after every earlier fold
     * @param data the player's stats (reads the prestige count)
     * @return the gain scaled by the TP multiplier
     */
    public static int foldAward(int gain, StatsData data) {
        if (!enabled() || gain <= 0) {
            return gain;
        }
        return foldAward(gain, tpMultiplier(data));
    }

    /**
     * The pure award fold with DragonMineZ's own truncation: the int
     * narrowing of {@code max(0, gain x multiplier)}, saturating at
     * {@link Integer#MAX_VALUE} like the native d2i does.
     *
     * @param gain the award after every earlier fold
     * @param tpMultiplier the prestige TP multiplier (1.0 = neutral)
     * @return the scaled gain
     */
    public static int foldAward(int gain, double tpMultiplier) {
        if (gain <= 0 || tpMultiplier == 1.0D) {
            return gain;
        }
        return (int) Math.max(0.0D, (double) gain * tpMultiplier);
    }

    /**
     * The pure attribute-point conversion: the floored share of the
     * distributed stats, clamped to the configured 0..1 range.
     *
     * @param distributed the stats above the race/class base
     * @param percentage the configured conversion share
     * @return the attribute points gained on prestige
     */
    public static int convertedAttributePoints(long distributed,
            double percentage) {
        double safeShare = Math.max(0.0D, Math.min(1.0D, percentage));
        double converted = Math.floor(Math.max(0.0D, distributed) * safeShare);
        return (int) Math.min(Integer.MAX_VALUE, converted);
    }
}
//?}
