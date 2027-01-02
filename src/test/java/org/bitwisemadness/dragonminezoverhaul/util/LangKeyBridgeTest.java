//? if forge {
package org.bitwisemadness.dragonminezoverhaul.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * The dmzsparking lang-key bridge (namespace migration): legacy
 * {@code gui.dmzrevamp.*} keys land on {@code gui.dragonminez_overhaul.*}
 * and every other key - plus {@code null} - passes through untouched.
 */
class LangKeyBridgeTest {

    @Test
    void legacyKeysAreRewrittenOntoTheCurrentNamespace() {
        assertEquals(
                "gui.dragonminez_overhaul.character_stats.speed",
                LangKeyBridge.bridge("gui.dmzrevamp.character_stats.speed"),
                "the statistics-row family Sparking hardcodes");
        assertEquals(
                "gui.dragonminez_overhaul.quest_tree.preview.armor",
                LangKeyBridge.bridge("gui.dmzrevamp.quest_tree.preview.armor"),
                "the quest-preview family Sparking builds by concatenation");
    }

    @Test
    void foreignAndMissingKeysPassThroughUntouched() {
        assertEquals(
                "gui.dragonminez.character_stats.speed",
                LangKeyBridge.bridge("gui.dragonminez.character_stats.speed"),
                "DragonMineZ' own namespace must never be rewritten");
        assertEquals(
                "message.dragonminez.fusion.android_cannot_fuse",
                LangKeyBridge.bridge("message.dragonminez.fusion.android_cannot_fuse"),
                "non-gui keys are untouched");
        assertNull(LangKeyBridge.bridge(null), "null passes through");
    }
}
//?}
