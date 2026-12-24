package dev.sborka.nimbus.config.ui;

import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.config.ConfigFile;
import dev.sborka.nimbus.fog.FogConfig;

import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Shared settings screen body: builds sliders and toggles from the entries declared in nimbus.toml, with tooltips,
 * Done and Reset. Version overlays only draw the title with their GUI graphics API.
 */
public abstract class ConfigScreenBase extends Screen {
    private static final int ROW_HEIGHT = 22;
    private static final int ROW_START = 30;
    private static final int COLUMN_GAP = 10;
    private static final int MAX_COLUMN_WIDTH = 220;
    private static final int SIDE_MARGIN = 12;

    private final Screen parentScreen;
    private final List<ConfigFile.Entry> entries;
    private int page;
    private int pages = 1;
    private int columns = 1;
    private int rowsPerPage = 1;

    protected ConfigScreenBase(Screen parentScreen) {
        super(Component.translatable("nimbus.config.title"));
        this.parentScreen = parentScreen;
        this.entries = FogConfig.configFile().entries();
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        columns = width >= 420 ? 2 : 1;
        rowsPerPage = Math.max(1, (height - ROW_START - 46) / ROW_HEIGHT);
        int pageSize = Math.max(1, rowsPerPage * columns);
        pages = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        if (page >= pages) {
            page = pages - 1;
        }

        int columnWidth = Math.min(MAX_COLUMN_WIDTH,
            Math.max(80, (width - 2 * SIDE_MARGIN - (columns - 1) * COLUMN_GAP) / columns));
        int gridWidth = columns * columnWidth + (columns - 1) * COLUMN_GAP;
        int startX = (width - gridWidth) / 2;
        int first = page * pageSize;
        int last = Math.min(entries.size(), first + pageSize);
        for (int i = first; i < last; i++) {
            int slot = i - first;
            int column = slot % columns;
            int row = slot / columns;
            int x = startX + column * (columnWidth + COLUMN_GAP);
            int y = ROW_START + row * ROW_HEIGHT;
            addEntryWidget(entries.get(i), x, y, columnWidth);
        }
        addBottomButtons();
    }

    private void addEntryWidget(ConfigFile.Entry entry, int x, int y, int width) {
        if (entry.isBool()) {
            ConfigFile config = FogConfig.configFile();
            Checkbox box = Checkbox.builder(Component.translatable(ConfigValues.nameKey(entry)), font)
                .pos(x, y)
                .selected(ConfigValues.readBool(config, entry))
                .onValueChange((checkbox, value) -> setBool(entry, value))
                .build();
            box.setTooltip(Tooltip.create(Component.translatable(ConfigValues.tooltipKey(entry))));
            addRenderableWidget(box);
            return;
        }
        ConfigSlider slider = new ConfigSlider(entry, x, y, width, 20);
        slider.setTooltip(Tooltip.create(Component.translatable(ConfigValues.tooltipKey(entry))));
        addRenderableWidget(slider);
    }

    private void setBool(ConfigFile.Entry entry, boolean value) {
        try {
            FogConfig.configFile().set(entry, value);
        } catch (IOException e) {
            Nimbus.LOGGER.warn("Could not save nimbus.toml", e);
        }
    }

    private void addBottomButtons() {
        int y = height - 28;
        int count = pages > 1 ? 4 : 2;
        int buttonWidth = pages > 1 ? Math.min(90, Math.max(40, (width - 20 - (count - 1) * 4) / count)) : 100;
        int totalWidth = count * buttonWidth + (count - 1) * 4;
        int x = (width - totalWidth) / 2;

        Button done = Button.builder(Component.translatable("nimbus.config.done"),
            button -> ScreenNavigation.setScreen(minecraft, parentScreen))
            .bounds(x, y, buttonWidth, 20).build();
        addRenderableWidget(done);
        x += buttonWidth + 4;

        Button reset = Button.builder(Component.translatable("nimbus.config.reset"), button -> resetConfig())
            .bounds(x, y, buttonWidth, 20).build();
        reset.setTooltip(Tooltip.create(Component.translatable("nimbus.config.reset.tooltip")));
        addRenderableWidget(reset);
        x += buttonWidth + 4;

        if (pages > 1) {
            final int current = page;
            Button previous = Button.builder(Component.translatable("nimbus.config.page.prev"),
                button -> changePage(Math.max(0, current - 1)))
                .bounds(x, y, buttonWidth, 20).build();
            previous.active = current > 0;
            addRenderableWidget(previous);
            x += buttonWidth + 4;
            Button next = Button.builder(Component.translatable("nimbus.config.page.next"),
                button -> changePage(Math.min(pages - 1, current + 1)))
                .bounds(x, y, buttonWidth, 20).build();
            next.active = current < pages - 1;
            addRenderableWidget(next);
        }
    }

    private void changePage(int newPage) {
        page = newPage;
        rebuild();
    }

    private void resetConfig() {
        try {
            FogConfig.configFile().reset();
        } catch (IOException e) {
            Nimbus.LOGGER.warn("Could not save nimbus.toml", e);
        }
        page = 0;
        rebuild();
    }
}
