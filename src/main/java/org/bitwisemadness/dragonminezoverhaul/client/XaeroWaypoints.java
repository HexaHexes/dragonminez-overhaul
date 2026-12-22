//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraftforge.fml.ModList;
import org.bitwisemadness.dragonminezoverhaul.client.WaypointLedger.WaypointView;
import org.slf4j.Logger;

/**
 * The Xaero waypoint surface (issue #33): pins our transient waypoints
 * into the session's current waypoint set as temporary
 * destination-purpose waypoints, so they ride Xaero's own rendering and
 * are never written to the saved waypoint list. Xaero ships no maven
 * artifact, so this speaks to the shipped jars' verified surface
 * (xaerominimap 26.6.0, xaeroworldmap 1.47.0) through one guarded
 * reflection helper - resolved only after the loader guard, never when
 * the mod is absent.
 */
public final class XaeroWaypoints implements WaypointLedger.Backend {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<String, Object> live = new HashMap<>();
    private final Map<String, Object> colors = new HashMap<>();
    private boolean resolved;
    private boolean resolvable = true;
    private Method sessionCurrent;
    private Method sessionWaypointsManager;
    private Method managerCurrentWorld;
    private Method managerDivision;
    private Method worldCurrentSet;
    private Constructor<?> waypointConstructor;
    private Method waypointSetTemporary;
    private Method setAdd;
    private Method setRemove;
    private Class<?> colorClass;
    private Object destinationPurpose;

    public XaeroWaypoints() {
    }

    /** @return whether DMZ Sparking's neighbour mod xaerominimap is installed */
    public static boolean installed() {
        return ModList.get().isLoaded("xaerominimap");
    }

    @Override
    public void add(String key, WaypointView view) {
        try {
            if (!resolve()) {
                return;
            }
            Object world = currentWorld();
            if (world == null) {
                return;
            }
            Object set = worldCurrentSet.invoke(world);
            if (set == null) {
                return;
            }
            double division = (Double) managerDivision.invoke(currentManager(), world);
            Object waypoint = waypointConstructor.newInstance(
                    (int) Math.floor(view.x() * division),
                    (int) Math.floor(view.y()),
                    (int) Math.floor(view.z() * division),
                    view.name(), view.symbol(), color(view.color()),
                    destinationPurpose);
            waypointSetTemporary.invoke(waypoint, true);
            setAdd.invoke(set, waypoint);
            live.put(key, waypoint);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            LOG.debug("xaero waypoint add failed for {}", key, broken);
        }
    }

    @Override
    public void update(String key, WaypointView view) {
        remove(key);
        add(key, view);
    }

    @Override
    public void remove(String key) {
        try {
            if (!resolve()) {
                return;
            }
            Object waypoint = live.remove(key);
            if (waypoint == null) {
                return;
            }
            Object world = currentWorld();
            if (world == null) {
                return;
            }
            Object set = worldCurrentSet.invoke(world);
            if (set != null) {
                setRemove.invoke(set, waypoint);
            }
        } catch (ReflectiveOperationException | RuntimeException broken) {
            LOG.debug("xaero waypoint remove failed for {}", key, broken);
        }
    }

    /** Drops the tracked instances without touching Xaero (world changed). */
    public void forgetAll() {
        live.clear();
    }

    private Object currentManager() throws ReflectiveOperationException {
        Object session = sessionCurrent.invoke(null);
        return session == null ? null : sessionWaypointsManager.invoke(session);
    }

    private Object currentWorld() throws ReflectiveOperationException {
        Object manager = currentManager();
        return manager == null ? null : managerCurrentWorld.invoke(manager);
    }

    private boolean resolve() {
        if (resolved) {
            return resolvable;
        }
        resolved = true;
        try {
            Class<?> sessionClass = Class.forName("xaero.common.XaeroMinimapSession");
            Class<?> managerClass =
                    Class.forName("xaero.common.minimap.waypoints.WaypointsManager");
            Class<?> worldClass =
                    Class.forName("xaero.common.minimap.waypoints.WaypointWorld");
            Class<?> setClass =
                    Class.forName("xaero.common.minimap.waypoints.WaypointSet");
            Class<?> waypointClass =
                    Class.forName("xaero.common.minimap.waypoints.Waypoint");
            Class<?> colorClass =
                    Class.forName("xaero.hud.minimap.waypoint.WaypointColor");
            Class<?> purposeClass =
                    Class.forName("xaero.hud.minimap.waypoint.WaypointPurpose");
            sessionCurrent = sessionClass.getMethod("getCurrentSession");
            sessionWaypointsManager = sessionClass.getMethod("getWaypointsManager");
            managerCurrentWorld = managerClass.getMethod("getCurrentWorld");
            managerDivision = managerClass.getMethod("getDimensionDivision", worldClass);
            worldCurrentSet = worldClass.getMethod("getCurrentWaypointSet");
            waypointConstructor = waypointClass.getConstructor(int.class, int.class,
                    int.class, String.class, String.class, colorClass, purposeClass);
            waypointSetTemporary = waypointClass.getMethod("setTemporary",
                    boolean.class);
            setAdd = setClass.getMethod("add", waypointClass);
            setRemove = setClass.getMethod("remove", waypointClass);
            this.colorClass = colorClass;
            destinationPurpose = Enum.valueOf(
                    purposeClass.asSubclass(Enum.class), "DESTINATION");
            return resolvable = true;
        } catch (ReflectiveOperationException | RuntimeException broken) {
            LOG.debug("xaero waypoint surface unavailable", broken);
            return resolvable = false;
        }
    }

    /** The Xaero color for a configured color name, gold as the fallback. */
    private Object color(String colorName) {
        String name = colorName == null || colorName.isBlank() ? "gold" : colorName;
        return colors.computeIfAbsent(name, name2 -> {
            try {
                return Enum.valueOf(colorClass.asSubclass(Enum.class),
                        name2.toUpperCase());
            } catch (RuntimeException unknown) {
                return Enum.valueOf(colorClass.asSubclass(Enum.class), "GOLD");
            }
        });
    }
}
//?}
