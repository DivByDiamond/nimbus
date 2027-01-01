package dev.sborka.nimbus.config.ui;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** 1.20.1 builds the checkbox from its constructor and reports toggles through onPress. */
final class BoolWidget {
    private BoolWidget() {}

    static Checkbox create(Component label, Component tooltip, Font font, boolean selected, int x, int y,
                           Consumer<Boolean> onValueChange) {
        Checkbox box = new Toggle(x, y, label, selected, onValueChange);
        box.setTooltip(Tooltip.create(tooltip));
        return box;
    }

    /** Named on purpose: some javac 17 releases reject the same class written anonymously. */
    private static final class Toggle extends Checkbox {
        private final Consumer<Boolean> onValueChange;

        Toggle(int x, int y, Component label, boolean selected, Consumer<Boolean> onValueChange) {
            super(x, y, 20, 20, label, selected);
            this.onValueChange = onValueChange;
        }

        @Override
        public void onPress() {
            super.onPress();
            onValueChange.accept(selected());
        }
    }
}
