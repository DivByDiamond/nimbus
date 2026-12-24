package dev.sborka.nimbus.config.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The settings screen on the 26.1+ GUI extractor API. */
public final class NimbusConfigScreen extends ConfigScreenBase {
    public NimbusConfigScreen(Screen parentScreen) {
        super(parentScreen);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, Component.translatable("nimbus.config.title"), width / 2, 12, 0xFFFFFFFF);
    }
}
