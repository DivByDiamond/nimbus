package dev.sborka.nimbus.config.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The settings screen on the 1.20.5 to 1.21.11 GUI API. */
public final class NimbusConfigScreen extends ConfigScreenBase {
    public NimbusConfigScreen(Screen parentScreen) {
        super(parentScreen);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, Component.translatable("nimbus.config.title"), width / 2, 12, 0xFFFFFFFF);
    }
}
