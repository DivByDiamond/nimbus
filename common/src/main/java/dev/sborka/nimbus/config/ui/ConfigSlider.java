package dev.sborka.nimbus.config.ui;

import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.config.ConfigFile;
import dev.sborka.nimbus.fog.FogConfig;

import java.io.IOException;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** One numeric config entry as a vanilla slider; dragging or keyboard changes save and apply immediately. */
final class ConfigSlider extends AbstractSliderButton {
    private final ConfigFile.Entry entry;

    ConfigSlider(ConfigFile.Entry entry, int x, int y, int width, int height) {
        super(x, y, width, height, Component.empty(), ConfigValues.normalized(FogConfig.configFile(), entry));
        this.entry = entry;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        ConfigFile config = FogConfig.configFile();
        setMessage(Component.translatable(ConfigValues.nameKey(entry))
            .append(": " + ConfigValues.format(config, entry)));
    }

    @Override
    protected void applyValue() {
        try {
            ConfigValues.applyNormalized(FogConfig.configFile(), entry, value);
        } catch (IOException e) {
            Nimbus.LOGGER.warn("Could not save nimbus.toml", e);
        }
        updateMessage();
    }
}
