//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

/**
 * What each DragonMine Z objective kind means for the marker (issue #29;
 * the kind strings are {@code ObjectiveType} names). Location kinds always
 * resolve; the non-location kinds carry an anchor only for kill and
 * deliver, and only surface behind {@code showNonLocationObjectives}.
 */
public final class ObjectiveKinds {

    /** Kinds the service always resolves into a marker target. */
    private static final String[] LOCATION_KINDS = {
            "STRUCTURE", "BIOME", "DIMENSION", "COORDS", "TALK_TO", "ESCORT",
            "DELIVER"};

    /** Kinds with an anchor that only resolves behind the non-location knob. */
    private static final String[] CONDITIONAL_KINDS = {"KILL"};

    private ObjectiveKinds() {
    }

    /**
     * Whether the kind resolves into a marker target at all.
     *
     * @param kind the objective type name
     * @return true for the location kinds
     */
    public static boolean alwaysResolves(String kind) {
        return matches(LOCATION_KINDS, kind);
    }

    /**
     * Whether the kind resolves behind {@code showNonLocationObjectives}.
     *
     * @param kind the objective type name
     * @return true for the conditional kinds
     */
    public static boolean resolvesWhenNonLocationShown(String kind) {
        return matches(CONDITIONAL_KINDS, kind);
    }

    private static boolean matches(String[] kinds, String kind) {
        for (String candidate : kinds) {
            if (candidate.equals(kind)) {
                return true;
            }
        }
        return false;
    }
}
//?}
