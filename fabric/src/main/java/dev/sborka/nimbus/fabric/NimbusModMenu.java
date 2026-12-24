package dev.sborka.nimbus.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.sborka.nimbus.config.ui.NimbusConfigScreen;
import net.minecraft.client.gui.screens.Screen;

/** ModMenu entry point; only loaded when ModMenu itself is installed. */
public final class NimbusModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return new ConfigScreenFactory<Screen>() {
            @Override
            public Screen create(Screen parent) {
                return new NimbusConfigScreen(parent);
            }
        };
    }
}
