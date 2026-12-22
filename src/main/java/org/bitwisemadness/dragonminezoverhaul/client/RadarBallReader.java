//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.slf4j.Logger;

/**
 * The DMZ radar state reader (issue #34): the tracked balls live in
 * DragonMine Z's client radar statics, written by its own radar sync and
 * already scoped to whatever radar the player holds. The statics have no
 * public accessor, so this one guarded helper reads them reflectively -
 * resolved once, byte-quiet when the layout ever differs (logged once at
 * debug, never per tick), and never touched at all while the bridge is
 * disabled.
 */
public final class RadarBallReader {

    private static final Logger LOG = LogUtils.getLogger();

    private static boolean resolved;
    private static boolean resolvable = true;
    private static Field earthPositions;
    private static Field namekPositions;
    private static Field positionsBySet;

    private RadarBallReader() {
    }

    /**
     * @return the tracked balls per ball set, empty when the state is
     *     unavailable
     */
    public static Map<String, List<BlockPos>> read() {
        if (!resolve()) {
            return Map.of();
        }
        try {
            Map<String, List<BlockPos>> bySet = readMap();
            if (bySet != null) {
                return bySet;
            }
            List<BlockPos> earth = readList(earthPositions);
            List<BlockPos> namek = readList(namekPositions);
            Map<String, List<BlockPos>> combined = new HashMap<>();
            if (earth != null && !earth.isEmpty()) {
                combined.put("earth", List.copyOf(earth));
            }
            if (namek != null && !namek.isEmpty()) {
                combined.put("namek", List.copyOf(namek));
            }
            return combined;
        } catch (ReflectiveOperationException | RuntimeException broken) {
            LOG.debug("radar state read failed", broken);
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, List<BlockPos>> readMap()
            throws ReflectiveOperationException {
        Map<String, List<BlockPos>> bySet =
                (Map<String, List<BlockPos>>) positionsBySet.get(null);
        return bySet == null ? null : Map.copyOf(bySet);
    }

    @SuppressWarnings("unchecked")
    private static List<BlockPos> readList(Field field)
            throws ReflectiveOperationException {
        List<BlockPos> positions = (List<BlockPos>) field.get(null);
        return positions == null ? null : List.copyOf(positions);
    }

    private static boolean resolve() {
        if (resolved) {
            return resolvable;
        }
        resolved = true;
        try {
            Class<?> event = Class.forName(
                    "com.dragonminez.client.events.RadarRenderEvent");
            earthPositions = event.getDeclaredField("clientEarthPositions");
            namekPositions = event.getDeclaredField("clientNamekPositions");
            positionsBySet = event.getDeclaredField("clientPositionsBySet");
            earthPositions.setAccessible(true);
            namekPositions.setAccessible(true);
            positionsBySet.setAccessible(true);
            return resolvable = true;
        } catch (ReflectiveOperationException | RuntimeException broken) {
            LOG.debug("dragonminez radar state fields unavailable", broken);
            return resolvable = false;
        }
    }
}
//?}
