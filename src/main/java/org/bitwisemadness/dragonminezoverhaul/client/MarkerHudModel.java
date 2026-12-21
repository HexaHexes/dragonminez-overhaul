//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;

/**
 * The marker HUD's pure half (issue #32): where the arrow points given a
 * camera and a target direction, how a distance reads, and which of the
 * route hops the player is working through. The forge overlay gathers
 * the numbers and draws; everything decidable without a window is here,
 * so the suite can pin the projection, the formatting and the hop
 * progression with no client in sight.
 */
public final class MarkerHudModel {

    /**
     * Where the arrow points this frame.
     *
     * @param angle radians, measured clockwise from screen right in
     *     screen space (y grows downward)
     * @param offScreen whether the target sits behind or beside the view,
     *     so the arrow belongs at the screen edge
     */
    public record Sight(double angle, boolean offScreen) {
    }

    /**
     * The marker or hop the HUD points at.
     *
     * @param label the display line for the target
     * @param x the target's x
     * @param y the target's y
     * @param z the target's z
     * @param here whether the player stands at the target
     * @param hopNumber the one-based hop the HUD shows, 0 for the marker
     * @param hopTotal the route's hop count, 0 without a route
     */
    public record Target(String label, double x, double y, double z,
                         boolean here, int hopNumber, int hopTotal) {
    }

    /**
     * The target to draw, and the hop pointer to carry into the next
     * frame.
     *
     * @param target the marker or hop to draw, empty when nothing shows
     * @param hopPointer the advanced hop pointer
     */
    public record Focus(Optional<Target> target, int hopPointer) {
    }

    private MarkerHudModel() {
    }

    /**
     * Projects a target direction into screen space for the camera.
     *
     * @param yawRadians the camera yaw (0 is south, positive is west)
     * @param pitchRadians the camera pitch (positive is down)
     * @param dx target direction x, relative to the camera
     * @param dy target direction y, relative to the camera
     * @param dz target direction z, relative to the camera
     * @return the arrow angle and whether the target is off screen
     */
    public static Sight sight(double yawRadians, double pitchRadians,
            double dx, double dy, double dz) {
        double cosYaw = Math.cos(yawRadians);
        double sinYaw = Math.sin(yawRadians);
        double cosPitch = Math.cos(pitchRadians);
        double lookX = -sinYaw * cosPitch;
        double lookY = -Math.sin(pitchRadians);
        double lookZ = cosYaw * cosPitch;
        double rightX = -cosYaw;
        double rightY = 0.0D;
        double rightZ = -sinYaw;
        double upX = rightY * lookZ - rightZ * lookY;
        double upY = rightZ * lookX - rightX * lookZ;
        double upZ = rightX * lookY - rightY * lookX;
        double side = dx * rightX + dy * rightY + dz * rightZ;
        double above = dx * upX + dy * upY + dz * upZ;
        double depth = dx * lookX + dy * lookY + dz * lookZ;
        boolean offScreen = depth <= 0.0D;
        double angle = offScreen && Math.abs(side) < 1.0E-9D
                && Math.abs(above) < 1.0E-9D
                ? Math.PI / 2.0D : Math.atan2(-above, side);
        return new Sight(angle, offScreen);
    }

    /**
     * @param blocks the straight-line distance
     * @param unit the configured unit, "blocks" or "meters"
     * @return the distance line, unknown units falling back to blocks
     */
    public static String distanceText(double blocks, String unit) {
        int rounded = (int) Math.round(Math.max(0.0D, blocks));
        return "meters".equals(unit) ? rounded + " m" : rounded + " blocks";
    }

    /**
     * The target the HUD points at: the first route hop the player has
     * not reached yet, or the marker once every hop is behind them.
     *
     * @param marker the latest marker, or null when none is showing
     * @param hops the latest route, empty without one
     * @param hopPointer the hop pointer carried from the previous frame
     * @param playerDimension the dimension the player stands in
     * @param px the player's x
     * @param py the player's y
     * @param pz the player's z
     * @param arrivalRadius the HUD's "here" radius in blocks
     * @return the target and the pointer to carry forward
     */
    public static Focus focus(MarkerPacketS2C marker, List<RouteHopS2C.Hop> hops,
            int hopPointer, ResourceLocation playerDimension,
            double px, double py, double pz, double arrivalRadius) {
        List<RouteHopS2C.Hop> route = hops == null ? List.of() : hops;
        int pointer = advance(route, hopPointer, playerDimension, px, py, pz,
                arrivalRadius);
        if (pointer < route.size()) {
            RouteHopS2C.Hop hop = route.get(pointer);
            return new Focus(Optional.of(new Target(hopLabel(hop), hop.x(),
                    hop.y(), hop.z(), false, pointer + 1, route.size())), pointer);
        }
        if (marker != null) {
            double dx = px - marker.x();
            double dy = py - marker.y();
            double dz = pz - marker.z();
            boolean sameDimension = playerDimension != null
                    && playerDimension.equals(marker.dimension());
            boolean here = sameDimension
                    && Math.sqrt(dx * dx + dy * dy + dz * dz) <= arrivalRadius;
            return new Focus(Optional.of(new Target(marker.label(), marker.x(),
                    marker.y(), marker.z(), here, 0, 0)), pointer);
        }
        return new Focus(Optional.empty(), pointer);
    }

    /**
     * Draws the HUD this frame unless the switch is off - the renderer is
     * never reached with the switch disabled.
     *
     * @param enabled hud.enabled
     * @param draw the renderer
     */
    public static void present(boolean enabled, Runnable draw) {
        if (enabled) {
            draw.run();
        }
    }

    /**
     * Walks the pointer past reached hops, and past a hop the player has
     * clearly teleported beyond (a later hop already sits in the player's
     * dimension); hops sharing the target's dimension must be walked, not
     * skipped.
     */
    private static int advance(List<RouteHopS2C.Hop> hops, int pointer,
            ResourceLocation playerDimension, double px, double py, double pz,
            double arrivalRadius) {
        int index = Math.max(0, Math.min(pointer, hops.size()));
        while (index < hops.size()) {
            RouteHopS2C.Hop hop = hops.get(index);
            if (reached(hop, playerDimension, px, py, pz, arrivalRadius)) {
                index++;
                continue;
            }
            if (skipped(hops, index, playerDimension)) {
                index++;
                continue;
            }
            break;
        }
        return index;
    }

    private static boolean reached(RouteHopS2C.Hop hop,
            ResourceLocation playerDimension, double px, double py, double pz,
            double arrivalRadius) {
        if (playerDimension == null
                || !playerDimension.toString().equals(hop.dimension())) {
            return false;
        }
        double dx = px - hop.x();
        double dy = py - hop.y();
        double dz = pz - hop.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz) <= arrivalRadius;
    }

    private static boolean skipped(List<RouteHopS2C.Hop> hops, int index,
            ResourceLocation playerDimension) {
        if (playerDimension == null) {
            return false;
        }
        String current = hops.get(index).dimension();
        for (int later = index + 1; later < hops.size(); later++) {
            String hopDimension = hops.get(later).dimension();
            if (playerDimension.toString().equals(hopDimension)
                    && !hopDimension.equals(current)) {
                return true;
            }
        }
        return false;
    }

    /** The hop's display name, honoring its translation flag. */
    private static String hopLabel(RouteHopS2C.Hop hop) {
        if (hop.name() == null || hop.name().isBlank()) {
            return hop.dimension();
        }
        return hop.translate() ? Component.translatable(hop.name()).getString()
                : hop.name();
    }
}
//?}
