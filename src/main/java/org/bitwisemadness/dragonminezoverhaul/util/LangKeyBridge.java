package org.bitwisemadness.dragonminezoverhaul.util;

/**
 * Rewrites dmzsparking's legacy {@code gui.dmzrevamp.*} translation keys
 * onto this mod's {@code gui.dragonminez_overhaul.*} namespace.
 *
 * <p>dmzsparking 1.5.1 hardcodes the legacy family (statistics rows and
 * quest previews) in its own bytecode while shipping no lang file for it -
 * DragonMineZ-Overhaul's assets were the only provider, so the strings
 * stayed behind when the {@code com.dmzrevamp} namespace migrated to
 * {@code org.bitwisemadness.dragonminezoverhaul}. The bridge keeps those
 * branches resolving against the renamed keys; every translated
 * component crosses it exactly once at construction (see
 * TranslatableKeyBridgeMixin).</p>
 */
public final class LangKeyBridge {

    /** The namespace dmzsparking still requests from its statistics and quest branches. */
    public static final String LEGACY_PREFIX = "gui.dmzrevamp.";

    /** This mod's lang namespace after the package migration. */
    public static final String CURRENT_PREFIX = "gui.dragonminez_overhaul.";

    private LangKeyBridge() {
    }

    /**
     * Maps a legacy key onto the current namespace, leaving every other
     * key (and {@code null}) untouched.
     *
     * @param key the translation key handed to the component constructor
     * @return the bridged key, or the input unchanged
     */
    public static String bridge(String key) {
        if (key != null && key.startsWith(LEGACY_PREFIX)) {
            return CURRENT_PREFIX + key.substring(LEGACY_PREFIX.length());
        }
        return key;
    }
}
