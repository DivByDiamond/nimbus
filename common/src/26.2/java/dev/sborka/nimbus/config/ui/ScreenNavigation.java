package dev.sborka.nimbus.config.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opens the parent screen; 26.2 moved the active screen from Minecraft to its Gui object. */
final class ScreenNavigation {
    private ScreenNavigation() {}

    static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }
}
