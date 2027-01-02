//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.client.gui.buttons.TexturedTextButton;
import com.dragonminez.client.gui.character.util.ScaledScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;
import org.bitwisemadness.dragonminezoverhaul.network.PrestigeC2S;

/**
 * The prestige confirmation dialog (design derived from
 * DragonMineZ-Overhaul by lirou-coder, GPL-3.0 - see CREDITS.txt): the
 * warning text DragonMineZ's own menu font renders, and the two textured
 * buttons at the absorbed mod's coordinates. Confirm sends this mod's
 * prestige request on our own channel; both paths return to the parent
 * screen.
 *
 * <p>Sparking opens this class by name and constructor signature
 * ({@code org.bitwisemadness.dragonminezoverhaul.client.PrestigeConfirmationScreen(Screen)}), so
 * the package, class name and public {@code (Screen)} constructor are a
 * contract, not a choice.</p>
 */
public final class PrestigeConfirmationScreen extends ScaledScreen {

    private static final ResourceLocation BUTTONS = new ResourceLocation(
            "dragonminez", "textures/gui/buttons/characterbuttons.png");

    private final Screen parent;

    public PrestigeConfirmationScreen(Screen parent) {
        super(Component.translatable(
                "gui.dragonminez_overhaul.prestige.confirmation.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int uiWidth = getUiWidth();
        int y = getUiHeight() / 2 + 42;
        addRenderableWidget(button(uiWidth / 2 - 79, y,
                Component.translatable(
                        "gui.dragonminez_overhaul.prestige.confirmation.cancel"),
                ignored -> minecraft.setScreen(parent)));
        addRenderableWidget(button(uiWidth / 2 + 5, y,
                Component.translatable(
                        "gui.dragonminez_overhaul.prestige.confirmation.confirm"),
                ignored -> {
                    OverhaulNetwork.CHANNEL.sendToServer(
                            new PrestigeC2S());
                    minecraft.setScreen(parent);
                }));
    }

    /**
     * One textured menu button at the absorbed mod's texture slice.
     *
     * @param x the ui-space x
     * @param y the ui-space y
     * @param text the button label
     * @param action the press handler
     * @return the built button
     */
    private TexturedTextButton button(int x, int y, Component text,
            Button.OnPress action) {
        return new TexturedTextButton.Builder()
                .position(x, y).size(74, 20).texture(BUTTONS)
                .textureCoords(0, 28, 0, 48).textureSize(74, 20)
                .message(text).onPress(action).build();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
            float partialTick) {
        graphics.fill(0, 0, width, height, 0xE0000000);
        int uiMouseX = (int) Math.round(toUiX(mouseX));
        int uiMouseY = (int) Math.round(toUiY(mouseY));
        int uiWidth = getUiWidth();
        int y = getUiHeight() / 2 - 62;
        Component warning = Component.translatable(
                "gui.dragonminez_overhaul.prestige.confirmation.warning")
                .withStyle(style -> style.withFont(DMZ_FONT));
        beginUiScale(graphics);
        for (var line : font.split(warning, Math.min(360, uiWidth - 40))) {
            graphics.drawCenteredString(font, line, uiWidth / 2, y, 0xFFFFFF);
            y += 11;
        }
        super.render(graphics, uiMouseX, uiMouseY, partialTick);
        endUiScale(graphics);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
//?}
