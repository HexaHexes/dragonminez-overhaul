//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.client.render.effects.AuraRenderer;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.Minecraft;

/**
 * The prestige fusion flash (design derived from DragonMineZ-Overhaul
 * by lirou-coder, GPL-3.0 - see CREDITS.txt): stamps DragonMineZ's own
 * aura renderer with the start time for the prestiging entity, so the
 * vanilla fusion flash plays without the absorbed mod's packet layer.
 * The field read is reflective because DragonMineZ keeps it private;
 * a renderer refactor simply skips the flash.
 */
public final class PrestigeFusionFlashClient {

    private PrestigeFusionFlashClient() {
    }

    /**
     * Starts the fusion flash for one entity.
     *
     * @param entityId the prestiging entity's id
     */
    @SuppressWarnings("unchecked")
    public static void trigger(int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || minecraft.level.getEntity(entityId) == null) {
            return;
        }
        try {
            Field startsField = AuraRenderer.class
                    .getDeclaredField("FUSION_START_TIME");
            startsField.setAccessible(true);
            Map<Integer, Long> starts =
                    (Map<Integer, Long>) startsField.get(null);
            starts.put(entityId, minecraft.level.getGameTime());
        } catch (ReflectiveOperationException ignored) {
            // The flash is cosmetic; DragonMineZ changed its internals.
        }
    }
}
//?}
