//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeDataAccess;
import org.bitwisemadness.dragonminezoverhaul.prestige.PrestigeSystem;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prestige's counters on DragonMineZ's {@code StatsData} (issue #1 WP5,
 * design derived from DragonMineZ-Overhaul by lirou-coder, GPL-3.0 -
 * see CREDITS.txt): the count and the cached eligibility ride the
 * native save, so both survive relogs and dimension travel, and a
 * character reset returns the count to zero unless the reset explicitly
 * keeps 100% of progress.
 *
 * <p>The load hook only replaces the count when the tag carries our
 * key: {@code ProgressionSyncS2C} deliberately sends partial tags and
 * reuses {@code StatsData.load()}, where a missing key means
 * "unchanged", not zero.</p>
 */
@Mixin(StatsData.class)
public abstract class StatsDataPrestigeDataMixin
        implements PrestigeDataAccess {

    @Unique
    private static final String OVERHAUL$PRESTIGE_COUNT_KEY =
            "DmzRevampPrestigeCount";

    @Unique
    private static final String OVERHAUL$PRESTIGE_ELIGIBLE_KEY =
            "DmzRevampPrestigeEligible";

    @Unique
    private int overhaul$prestigeCount;

    @Unique
    private boolean overhaul$prestigeEligibilityKnown;

    @Unique
    private boolean overhaul$prestigeEligible;

    @Override
    public int overhaul$getPrestigeCount() {
        return Math.max(0, overhaul$prestigeCount);
    }

    @Override
    public void overhaul$setPrestigeCount(int count) {
        overhaul$prestigeCount = Math.max(0, count);
    }

    @Override
    public boolean overhaul$isPrestigeEligibilityKnown() {
        return overhaul$prestigeEligibilityKnown;
    }

    @Override
    public boolean overhaul$isPrestigeEligible() {
        return overhaul$prestigeEligible;
    }

    @Override
    public void overhaul$setPrestigeEligibility(boolean known,
            boolean eligible) {
        overhaul$prestigeEligibilityKnown = known;
        overhaul$prestigeEligible = eligible;
    }

    /**
     * The save carries both counters, refreshed from the level rule.
     *
     * @param cir the save callback (the tag being written)
     */
    @Inject(method = "save", at = @At("RETURN"), remap = false)
    private void overhaul$savePrestige(
            CallbackInfoReturnable<CompoundTag> cir) {
        StatsData self = (StatsData) (Object) this;
        boolean eligible =
                PrestigeSystem.canPrestigeAuthoritative(self);
        overhaul$setPrestigeEligibility(true, eligible);
        cir.getReturnValue().putInt(OVERHAUL$PRESTIGE_COUNT_KEY,
                overhaul$getPrestigeCount());
        cir.getReturnValue().putBoolean(OVERHAUL$PRESTIGE_ELIGIBLE_KEY,
                eligible);
    }

    /**
     * The load reads only what the tag actually carries (see the class
     * javadoc for the partial-tag rule).
     *
     * @param tag the tag being read
     * @param ci the load callback
     */
    @Inject(method = "load", at = @At("TAIL"), remap = false)
    private void overhaul$loadPrestige(CompoundTag tag, CallbackInfo ci) {
        if (tag != null
                && tag.contains(OVERHAUL$PRESTIGE_COUNT_KEY,
                        Tag.TAG_ANY_NUMERIC)) {
            overhaul$setPrestigeCount(
                    tag.getInt(OVERHAUL$PRESTIGE_COUNT_KEY));
        }
        if (tag != null && tag.contains(OVERHAUL$PRESTIGE_ELIGIBLE_KEY,
                Tag.TAG_BYTE)) {
            overhaul$setPrestigeEligibility(true,
                    tag.getBoolean(OVERHAUL$PRESTIGE_ELIGIBLE_KEY));
        }
    }

    /**
     * A new body inherits the prestige count (respawn, dimension
     * travel, clone).
     *
     * @param oldData the previous body's stats
     * @param ci the copy callback
     */
    @Inject(method = "copyFrom", at = @At("TAIL"), remap = false)
    private void overhaul$copyPrestige(StatsData oldData, CallbackInfo ci) {
        if (oldData instanceof PrestigeDataAccess oldAccess) {
            overhaul$setPrestigeCount(
                    oldAccess.overhaul$getPrestigeCount());
            overhaul$setPrestigeEligibility(
                    oldAccess.overhaul$isPrestigeEligibilityKnown(),
                    oldAccess.overhaul$isPrestigeEligible());
        }
    }

    /**
     * The character reset returns the count to zero - unless the reset
     * keeps 100% of progress, the one variant that preserves rebirth
     * state.
     *
     * @param keepPercentage the reset's keep percentage, if any
     * @param ci the reset callback
     */
    @Inject(method = "resetPlayerProgress", at = @At("TAIL"),
            remap = false)
    private void overhaul$zeroPrestigeOnReset(ServerPlayer player,
            Integer keepPercentage, boolean keepSkills,
            boolean restoreSaiyanTail, CallbackInfo ci) {
        if (keepPercentage == null || keepPercentage != 100) {
            overhaul$setPrestigeCount(0);
            overhaul$setPrestigeEligibility(false, false);
        }
    }
}
//?}
