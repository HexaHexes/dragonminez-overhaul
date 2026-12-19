//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * One-shot, best-effort read of the source mod's cooldown file (charter
 * issue #36 section 2).
 *
 * <p>Reading another mod's data format is data compatibility, not code
 * copying: the payload keys are pinned from its bytecode so timers set
 * before the jar swap survive. The file itself is never written, so
 * rolling back re-reads it untouched, and it is only read when our own
 * store does not exist yet - hence one shot.</p>
 */
public final class SourceMigration {

    /** The source mod's storage file, without the {@code .dat} suffix. */
    public static final String SOURCE_STORAGE_NAME = "dmz_realtime_cooldowns";

    /** The source mod's payload schema; older ones are upgraded on read. */
    public static final int SOURCE_SCHEMA = 3;

    /** The source mod's 72h super-set default, in milliseconds. */
    private static final long SUPER_DEFAULT_MILLIS = 72L * 3_600_000L;

    /** The super-set hour knob that shipped with the source mod. */
    private static final int SOURCE_SUPER_DEFAULT_HOURS = 72;

    private SourceMigration() {
    }

    /**
     * The timers a source file held, already in our layout.
     *
     * @param scope the scope they ran under
     * @param timeMode the clock they counted against
     * @param deadlines key to lapse moment
     * @param durationOverrides set key to pinned duration
     * @param clocks playtime clock key to banked milliseconds
     * @param inherited set key to a timer waiting to be inherited
     */
    public record State(Scope scope, TimeMode timeMode,
                        Map<String, Long> deadlines, Map<String, Long> durationOverrides,
                        Map<String, Long> clocks, Map<String, Long> inherited) {

        /** @return a store holding exactly these timers */
        public CooldownData toCooldownData() {
            return new CooldownData(scope, timeMode, deadlines, durationOverrides,
                    clocks, inherited);
        }
    }

    /**
     * Reads the source mod's file out of the overworld's data directory.
     *
     * @param worldDataDir {@code <world>/data}
     * @return the timers found, or null when there is nothing to carry over
     */
    public static State read(Path worldDataDir) {
        Path file = worldDataDir.resolve(SOURCE_STORAGE_NAME + ".dat");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            CompoundTag outer = NbtIo.readCompressed(file.toFile());
            CompoundTag payload = outer.contains("data") ? outer.getCompound("data") : outer;
            return fromTag(payload);
        } catch (IOException | RuntimeException unreadable) {
            DragonMineZOverhaul.LOGGER.warn(
                    "Could not read dragon ball cooldowns from {}; starting empty",
                    file, unreadable);
            return null;
        }
    }

    /**
     * Converts one source payload. The schema guards mirror what that mod
     * wrote: below schema 2 the bare set timers become inherited seeds and
     * the super set gets its default pinned, at schema 2 the scope and time
     * mode appear, at schema 3 nothing more changes.
     *
     * @param tag the source payload
     * @return the timers, in our layout
     */
    public static State fromTag(CompoundTag tag) {
        int schema = tag.getInt("schema");
        Map<String, Long> deadlines = longs(tag.getCompound("deadlines"));
        Map<String, Long> overrides = longs(tag.getCompound("durationOverrides"));
        Map<String, Long> clocks = longs(tag.getCompound("onlineClocks"));
        Map<String, Long> inherited = longs(tag.getCompound("inherited"));

        Scope scope = Scope.PERSONAL;
        TimeMode timeMode = TimeMode.REALTIME;
        if (schema >= 2) {
            scope = scopeOf(tag.getString("scope"));
            timeMode = timeModeOf(tag.getString("timeMode"));
        } else {
            seedLegacyTimers(deadlines, overrides, inherited);
        }
        return new State(scope, timeMode, deadlines, overrides, clocks, inherited);
    }

    private static void seedLegacyTimers(Map<String, Long> deadlines,
                                         Map<String, Long> overrides,
                                         Map<String, Long> inherited) {
        for (BallSet set : new BallSet[] {BallSet.EARTH, BallSet.NAMEK}) {
            inherited.put(set.key, deadlines.getOrDefault(set.key, 0L));
            deadlines.remove(set.key);
        }
        // Only while the super knob still sits at the shipped default: an
        // admin who moved it keeps their value instead of being pinned to it.
        if (!overrides.containsKey(BallSet.SUPER.key)
                && OverhaulConfig.superCooldownHours() == SOURCE_SUPER_DEFAULT_HOURS) {
            overrides.put(BallSet.SUPER.key, SUPER_DEFAULT_MILLIS);
        }
    }

    private static Map<String, Long> longs(CompoundTag source) {
        Map<String, Long> values = new HashMap<>();
        for (String key : source.getAllKeys()) {
            values.put(key, source.getLong(key));
        }
        return values;
    }

    private static Scope scopeOf(String name) {
        for (Scope value : Scope.values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return Scope.PERSONAL;
    }

    private static TimeMode timeModeOf(String name) {
        for (TimeMode value : TimeMode.values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return TimeMode.REALTIME;
    }
}
//?}
