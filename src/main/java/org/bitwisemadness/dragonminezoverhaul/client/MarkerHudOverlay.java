//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;
import org.joml.Quaternionf;

/**
 * The marker HUD's forge half (issue #32): draws the arrow, label,
 * distance and route progress from the client store, on the chat-panel
 * overlay event so it lands once per frame above the vanilla overlays. A
 * logged-out client drops the store, and a player who changed dimension
 * drops it through the store's own freshness check until the server
 * re-syncs.
 */
@Mod.EventBusSubscriber(modid = DragonMineZOverhaul.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MarkerHudOverlay {

    private static int hopPointer;
    private static List<RouteHopS2C.Hop> drawnHops = List.of();

    private MarkerHudOverlay() {
    }

    /**
     * Draws the marker cluster after the chat overlay, once per frame.
     *
     * @param event the overlay render
     */
    @SubscribeEvent
    public static void onHud(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.CHAT_PANEL.type()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        ClientMarkerStore store = ClientMarkerStore.getInstance();
        ResourceLocation playerDimension = player.level().dimension().location();
        store.keepFresh(playerDimension);
        MarkerPacketS2C marker = store.marker();
        List<RouteHopS2C.Hop> hops = store.hops();
        if (hops != drawnHops) {
            hopPointer = 0;
            drawnHops = hops;
        }
        MarkerHudModel.present(OverhaulConfig.hudEnabled(),
                () -> draw(event.getGuiGraphics(), minecraft, player, marker, hops));
    }

    /**
     * A logged-out client forgets the whole store.
     *
     * @param event the logout
     */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientMarkerStore.getInstance().clear();
        hopPointer = 0;
        drawnHops = List.of();
    }

    private static void draw(GuiGraphics graphics, Minecraft minecraft,
            LocalPlayer player, MarkerPacketS2C marker,
            List<RouteHopS2C.Hop> hops) {
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        MarkerHudModel.Focus focus = MarkerHudModel.focus(marker, hops, hopPointer,
                player.level().dimension().location(), px, py, pz,
                OverhaulConfig.hudArrivalRadiusM());
        hopPointer = focus.hopPointer();
        if (focus.target().isEmpty()) {
            return;
        }
        MarkerHudModel.Target target = focus.target().get();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int[] anchor = anchor(width, height);
        if (!target.here()) {
            double yaw = Math.toRadians(minecraft.gameRenderer.getMainCamera().getYRot());
            double pitch = Math.toRadians(minecraft.gameRenderer.getMainCamera().getXRot());
            MarkerHudModel.Sight sight = MarkerHudModel.sight(yaw, pitch,
                    target.x() - px, target.y() - py, target.z() - pz);
            double[] arrow = arrowPosition(width, height, anchor, sight);
            arrow(graphics, minecraft, arrow[0], arrow[1], sight.angle());
        }
        int y = anchor[1] + 12;
        if (OverhaulConfig.hudShowLabel()) {
            y = line(graphics, minecraft, target.label(), anchor[0], y);
        }
        if (target.hopNumber() > 0) {
            y = line(graphics, minecraft, "hop " + target.hopNumber() + "/"
                    + target.hopTotal(), anchor[0], y);
        }
        if (OverhaulConfig.hudShowDistance()) {
            String distance = target.here() ? "here"
                    : MarkerHudModel.distanceText(distance(player, target),
                            OverhaulConfig.hudDistanceUnit());
            line(graphics, minecraft, distance, anchor[0], y);
        }
    }

    private static double distance(LocalPlayer player, MarkerHudModel.Target target) {
        return Math.sqrt(player.distanceToSqr(target.x(), target.y(), target.z()));
    }

    /** The arrow sits on the anchor, or on the screen edge when off screen. */
    private static double[] arrowPosition(int width, int height, int[] anchor,
            MarkerHudModel.Sight sight) {
        if (!sight.offScreen()) {
            return new double[] {anchor[0], anchor[1]};
        }
        double radius = Math.min(width, height) / 2.0D - 12.0D;
        return new double[] {width / 2.0D + Math.cos(sight.angle()) * radius,
                height / 2.0D + Math.sin(sight.angle()) * radius};
    }

    private static void arrow(GuiGraphics graphics, Minecraft minecraft,
            double x, double y, double angle) {
        float scale = (float) OverhaulConfig.hudArrowScale();
        graphics.pose().pushPose();
        graphics.pose().translate((float) x, (float) y, 0.0F);
        graphics.pose().mulPose(new Quaternionf().rotationZ((float) angle));
        graphics.pose().scale(scale, scale, 1.0F);
        String glyph = ">";
        graphics.drawString(minecraft.font, glyph,
                -minecraft.font.width(glyph) / 2.0F,
                -minecraft.font.lineHeight / 2.0F, 0xFFFFFFFF, true);
        graphics.pose().popPose();
    }

    /** The anchor point from the configured screen position. */
    private static int[] anchor(int width, int height) {
        return switch (OverhaulConfig.hudPosition()) {
            case "top-left" -> new int[] {16, 16};
            case "top-right" -> new int[] {width - 16, 16};
            default -> new int[] {width / 2, 16};
        };
    }

    /** One centered line; returns the y for the next one. */
    private static int line(GuiGraphics graphics, Minecraft minecraft, String text,
            int centerX, int y) {
        if (text == null || text.isEmpty()) {
            return y;
        }
        int x = Mth.clamp(centerX - minecraft.font.width(text) / 2, 2,
                Math.max(2, graphics.guiWidth() - minecraft.font.width(text) - 2));
        graphics.drawString(minecraft.font, text, x, y, 0xFFFFFFFF, true);
        return y + minecraft.font.lineHeight + 2;
    }
}
//?}
