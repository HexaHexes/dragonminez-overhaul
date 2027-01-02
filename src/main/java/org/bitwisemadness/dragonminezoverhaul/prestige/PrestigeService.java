//? if forge {
package org.bitwisemadness.dragonminezoverhaul.prestige;

import com.dragonminez.common.config.ConfigManager;
import com.dragonminez.common.config.RaceCharacterConfig;
import com.dragonminez.common.config.RaceStatsConfig;
import com.dragonminez.common.config.SkillsConfig;
import com.dragonminez.common.init.MainSounds;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.ProgressionSyncS2C;
import com.dragonminez.common.network.S2C.StatsSyncS2C;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.dragonminez.common.stats.character.Stats;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.PacketDistributor;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;
import org.bitwisemadness.dragonminezoverhaul.network.PrestigeFlashS2C;

/**
 * The prestige reset itself (design derived from DragonMineZ-Overhaul
 * by lirou-coder, GPL-3.0 - see CREDITS.txt; the absorbed mod's own
 * racial helpers and class-skill table are dropped per the inventory):
 * party check, authoritative eligibility, then the DMZ-native flow -
 * attribute-point conversion, bonus/racial cleanup, stats to the
 * race/class base, optional skill and form pruning, resources and
 * dynamic growth zeroed, optional quest reset, count advanced, resources
 * restored and both sync packets sent.
 *
 * <p>Every branch reads the {@code prestige.*} knobs directly, so a
 * disabled knob stops the flow at the gate and a tuned pack can keep
 * skills, forms or quests across the rebirth.</p>
 */
public final class PrestigeService {

    private PrestigeService() {
    }

    /**
     * Runs one prestige for the player, or explains why not.
     *
     * @param player the player who confirmed the screen
     */
    public static void tryPrestige(ServerPlayer player) {
        StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player)
                .resolve()
                .orElse(null);
        if (data == null || !PrestigeSystem.enabled()) {
            return;
        }
        if (data.getPlayerQuestData().isInParty()) {
            player.sendSystemMessage(Component.translatable(
                    "message.dragonminez_overhaul.prestige.party"));
            return;
        }
        if (!PrestigeSystem.canPrestigeAuthoritative(data)) {
            return;
        }

        int previousCount = PrestigeSystem.count(data);
        int nextCount = previousCount == Integer.MAX_VALUE
                ? Integer.MAX_VALUE : previousCount + 1;
        int converted = convertedAttributePoints(data,
                OverhaulConfig.prestigeStatPercentageConvert());
        resetBonusesAndRacials(data, OverhaulConfig.prestigeBonusesLost());
        resetStatsToRaceAndClass(data);
        if (!OverhaulConfig.prestigeKeepSkills()) {
            removeNonPassiveSkills(data, OverhaulConfig.prestigeKeepForms());
        }
        if (!OverhaulConfig.prestigeKeepForms()) {
            clearForms(player, data);
        }
        data.getResources().setTrainingPoints(0F);
        data.getResources().setPendingAttributePoints(converted);
        data.getResources().setPowerRelease(0);
        data.getResources().setRelease(0);
        data.getDynamicGrowth().clear();
        if (OverhaulConfig.prestigeResetQuests()) {
            data.getPlayerQuestData().resetAll();
            data.getPlayerQuestData().requestDifficultyReselect();
        }
        PrestigeSystem.setCount(data, nextCount);

        data.getResources().setCurrentEnergy(data.getMaxEnergy());
        data.getResources().setCurrentStamina(data.getMaxStamina());
        data.getResources().setCurrentPoise(data.getMaxPoise());
        player.setHealth(Math.min(data.getMaxHealth(), player.getMaxHealth()));
        NetworkHandler.sendToTrackingEntityAndSelf(new StatsSyncS2C(player),
                player);
        NetworkHandler.sendToPlayer(new ProgressionSyncS2C(player), player);
        playPrestigeFusionEffects(player);
    }

    /**
     * Bonus stats clear when configured; the DMZ-native zenkai state
     * resets either way - racial progression always restarts on rebirth.
     *
     * @param data the player's stats
     * @param loseBonuses whether the bonus stats clear too
     */
    private static void resetBonusesAndRacials(StatsData data,
            boolean loseBonuses) {
        if (loseBonuses) {
            data.getBonusStats().clearAllStats();
        }
        data.getRacialData().setZenkaiPermanentUses(0);
        data.getRacialData().setZenkaiReleaseBonus(0.0D);
    }

    /**
     * The six core stats return to the race/class starting values; a
     * missing race or class config leaves them untouched (DragonMineZ
     * cannot say what the base would be).
     *
     * @param data the player's stats
     */
    private static void resetStatsToRaceAndClass(StatsData data) {
        RaceStatsConfig.BaseStats base = initialBaseStats(data);
        if (base == null) {
            return;
        }
        Stats stats = data.getStats();
        stats.setStrength(value(base.getStrength()));
        stats.setStrikePower(value(base.getStrikePower()));
        stats.setResistance(value(base.getResistance()));
        stats.setVitality(value(base.getVitality()));
        stats.setKiPower(value(base.getKiPower()));
        stats.setEnergy(value(base.getEnergy()));
    }

    /**
     * Drops every skill the config does not preserve: the racial skill,
     * DragonMineZ's own Ki/Strike techniques (their XP records live in
     * {@code Techniques}, untouched) and - when forms are kept - the form
     * and stack-form skills.
     *
     * @param data the player's stats
     * @param preserveForms whether form skills survive
     */
    private static void removeNonPassiveSkills(StatsData data,
            boolean preserveForms) {
        Set<String> preserved = new HashSet<>();
        RaceCharacterConfig race = ConfigManager.getRaceCharacter(
                data.getCharacter().getRaceName());
        if (race != null && race.getRacialSkill() != null) {
            preserved.add(race.getRacialSkill().toLowerCase(Locale.ROOT));
        }
        SkillsConfig skillsConfig = ConfigManager.getSkillsConfig();
        if (preserveForms) {
            skillsConfig.getFormSkills().forEach(
                    skill -> preserved.add(skill.toLowerCase(Locale.ROOT)));
            skillsConfig.getStackSkills().forEach(
                    skill -> preserved.add(skill.toLowerCase(Locale.ROOT)));
        }
        for (String skill : Set.copyOf(
                data.getSkills().getAllSkills().keySet())) {
            if (preserved.contains(skill.toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (skillsConfig.isTechniqueSkill(skill)) {
                continue;
            }
            data.getSkills().removeSkill(skill);
        }
    }

    /**
     * Clears the worn forms and their selections, then parks every
     * configured form skill at level zero - DragonMineZ's purchase
     * screen reads level one again only when the skill stays registered.
     *
     * @param player the player whose forms clear
     * @param data the player's stats
     */
    private static void clearForms(ServerPlayer player, StatsData data) {
        var character = data.getCharacter();
        character.clearActiveForm(player);
        character.clearActiveStackForm(player);
        character.getFormMasteries().clear();
        character.getStackFormMasteries().clear();
        character.getFormsUsedBefore().clear();
        character.getStackFormsUsedBefore().clear();
        character.setSelectedFormGroup("");
        character.setSelectedForm("");
        character.setSelectedStackFormGroup("");
        character.setSelectedStackForm("");
        character.clearPreviousFormRecord();
        character.clearPreviousStackFormRecord();

        SkillsConfig skillsConfig = ConfigManager.getSkillsConfig();
        for (String formSkill : skillsConfig.getFormSkills()) {
            data.getSkills().setSkillLevel(formSkill, 0);
        }
        for (String stackSkill : skillsConfig.getStackSkills()) {
            data.getSkills().setSkillLevel(stackSkill, 0);
        }
    }

    /**
     * The fusion sound plus our flash packet to every viewer.
     *
     * @param player the prestiging player
     */
    private static void playPrestigeFusionEffects(ServerPlayer player) {
        player.level().playSound(null, player.getX(), player.getY(),
                player.getZ(), MainSounds.FUSION.get(), SoundSource.PLAYERS,
                1.0F, 1.0F);
        OverhaulNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF
                        .with(() -> player),
                new PrestigeFlashS2C(player.getId()));
    }

    /**
     * The distributed stats above the race/class base, times the
     * configured share - the points the reset hands back as attribute
     * points.
     *
     * @param data the player's stats
     * @param percentage the configured conversion share
     * @return the converted attribute points
     */
    private static int convertedAttributePoints(StatsData data,
            double percentage) {
        Stats stats = data.getStats();
        long currentTotal = (long) stats.getStrength() + stats.getStrikePower()
                + stats.getResistance() + stats.getVitality()
                + stats.getKiPower() + stats.getEnergy();
        long distributed = Math.max(0L,
                currentTotal - initialStatTotal(data));
        return PrestigeSystem.convertedAttributePoints(distributed,
                percentage);
    }

    /**
     * The race/class starting total - DragonMineZ's own
     * {@code getInitialTotalStats} is private, so the base is re-read
     * from the same config chain it reads.
     *
     * @param data the player's stats
     * @return the starting total, 0 when the config cannot say
     */
    private static long initialStatTotal(StatsData data) {
        RaceStatsConfig.BaseStats base = initialBaseStats(data);
        if (base == null) {
            return 0L;
        }
        return value(base.getStrength()) + value(base.getStrikePower())
                + value(base.getResistance()) + value(base.getVitality())
                + value(base.getKiPower()) + value(base.getEnergy());
    }

    /**
     * The race/class starting stats, following DragonMineZ's null chain.
     *
     * @param data the player's stats
     * @return the base stats, or null when any link is missing
     */
    private static RaceStatsConfig.BaseStats initialBaseStats(
            StatsData data) {
        if (data == null || data.getCharacter() == null) {
            return null;
        }
        RaceStatsConfig race = ConfigManager.getRaceStats(
                data.getCharacter().getRaceName());
        if (race == null) {
            return null;
        }
        RaceStatsConfig.ClassStats classStats = race.getClassStats(
                data.getCharacter().getCharacterClass());
        return classStats == null ? null : classStats.getBaseStats();
    }

    /**
     * DragonMineZ's optional Integer, floored at 0.
     *
     * @param value the config value
     * @return the value as a non-negative int
     */
    private static int value(Integer value) {
        return value == null ? 0 : Math.max(0, value);
    }
}
//?}
