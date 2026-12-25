//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import net.minecraft.resources.ResourceLocation;

/**
 * The dormant texture's resolution order (issue #49, owner ruling
 * 2026-12-19: reuse Sparking's stone look). Where {@code dmzsparking}
 * ships, its stable stone ball textures answer per set - the exact
 * visuals its own stone-ball feature draws; packs without Sparking get
 * this mod's own minimal dormant texture. Runtime reference only: the
 * paths are this mod's strings, no asset or code copying from Sparking
 * (All Rights Reserved), and nothing here loads Sparking classes.
 */
public final class DormantTextures {

    private static final String SPARKING = "dmzsparking";
    private static final String MOD = "dragonminez_overhaul";

    private DormantTextures() {
    }

    /**
     * Resolves the dormant texture for one ball set.
     *
     * @param ballSetId the ball's set id, as the block entity reads it
     * @param sparkingLoaded whether {@code dmzsparking} is on the classpath
     * @return the dormant texture to bind
     */
    public static ResourceLocation dormant(String ballSetId,
            boolean sparkingLoaded) {
        String stone = stonePath(ballSetId);
        if (stone != null && sparkingLoaded) {
            return new ResourceLocation(SPARKING, stone);
        }
        return new ResourceLocation(MOD, "textures/block/dormant_dball.png");
    }

    /**
     * Sparking's stone texture for one set, or null where Sparking ships
     * no stone look for it (its stone feature covers the earth and namek
     * balls).
     *
     * @param ballSetId the ball's set id
     * @return the stone texture path inside Sparking's assets, or null
     */
    public static String stonePath(String ballSetId) {
        if ("namek".equals(ballSetId)) {
            return "textures/block/stone_dballnamekblock.png";
        }
        if ("earth".equals(ballSetId)) {
            return "textures/block/stone_dballblock.png";
        }
        return null;
    }
}
//?}
