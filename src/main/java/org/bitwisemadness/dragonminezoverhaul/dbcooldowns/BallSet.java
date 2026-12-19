//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The three Dragon Mine Z dragon ball sets a wish cooldown belongs to.
 *
 * <p>The key is the set id DragonMineZ carries on the ball block, so a timer
 * key built here names the set the player actually wished on. Each set reads
 * its own knob out of the {@code dbCooldowns} config section; this enum only
 * knows which knob that is (charter issue #36 step 1).</p>
 */
public enum BallSet {

    /** The Earth balls: the seven a Namekian or human wishes on. */
    EARTH("earth"),

    /** The Namek balls. */
    NAMEK("namek"),

    /** The Super balls. */
    SUPER("super");

    /** The set id string shared with DragonMineZ. */
    public final String key;

    BallSet(String key) {
        this.key = key;
    }

    /**
     * Resolves a DragonMineZ set id to the set this mod times.
     *
     * @param setId the ball block's set id, may be null
     * @return the matching set, or null when this mod does not time that set
     */
    public static BallSet fromSet(String setId) {
        if (setId == null) {
            return null;
        }
        for (BallSet set : values()) {
            if (set.key.equals(setId)) {
                return set;
            }
        }
        return null;
    }

    /**
     * The configured cooldown for this set, in milliseconds.
     *
     * @return the {@code dbCooldowns} hour knob for this set, converted to
     *     milliseconds (0..87600 h is 0..3650 days, the parser's ceiling)
     */
    public long durationMillis() {
        int hours = switch (this) {
            case EARTH -> OverhaulConfig.earthCooldownHours();
            case NAMEK -> OverhaulConfig.namekCooldownHours();
            case SUPER -> OverhaulConfig.superCooldownHours();
        };
        return hours * 3_600_000L;
    }
}
//?}
