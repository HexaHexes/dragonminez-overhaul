//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.bitwisemadness.dragonminezoverhaul.util.LangKeyBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Bridges dmzsparking's legacy {@code gui.dmzrevamp.*} keys at component
 * construction (namespace migration).
 *
 * <p>dmzsparking 1.5.1 hardcodes the legacy namespace in
 * {@code OverhaulStats}, {@code StatsPage}, {@code StatsTexts} and
 * {@code OverhaulQuests} while shipping no lang file for it, so the keys
 * resolved only from DragonMineZ-Overhaul's assets. This rewrites the key
 * on the {@link TranslatableContents} constructor - the single choke point
 * every translated component flows through - before it is stored. Verified
 * against dmzsparking 1.5.1 bytecode: those four classes never call
 * {@code Language.getOrDefault}/{@code has} directly, so no resolution-side
 * hook is needed, and no other loaded mod requests the legacy family.</p>
 *
 * <p>{@code ordinal = 0}: the constructor is {@code (key, fallback, args)}
 * and only {@code key} is rewritten; {@code fallback} stays untouched.
 * The handler is static because a constructor's {@code HEAD} sits before
 * the {@code super()} invocation, where no instance is available yet.</p>
 */
@Mixin(TranslatableContents.class)
public abstract class TranslatableKeyBridgeMixin {

    /**
     * Replays the legacy key onto the current namespace.
     *
     * @param key the translation key handed to the constructor
     * @return the bridged key (see {@link LangKeyBridge})
     */
    @ModifyVariable(
            method = "<init>(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private static String overhaul$bridgeLegacyLangKey(String key) {
        return LangKeyBridge.bridge(key);
    }
}
//?}
