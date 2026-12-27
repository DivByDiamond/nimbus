package dev.sborka.nimbus.config.ui;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Version adapter for the boolean config toggle; 1.20.1 has no Checkbox builder. */
final class BoolWidget {
    private BoolWidget() {}

    static Checkbox create(Component label, Component tooltip, Font font, boolean selected, int x, int y,
                           Consumer<Boolean> onValueChange) {
        Checkbox box = Checkbox.builder(label, font)
            .pos(x, y)
            .selected(selected)
            .onValueChange((checkbox, value) -> onValueChange.accept(value))
            .build();
        box.setTooltip(Tooltip.create(tooltip));
        return box;
    }
}
