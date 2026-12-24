package dev.sborka.nimbus.config.ui;

import dev.sborka.nimbus.config.ConfigFile;

/** The few platform and version independent operations of the settings screen. */
final class ConfigValues {
    private ConfigValues() {}

    static boolean readBool(ConfigFile config, ConfigFile.Entry entry) {
        return config.getBool(entry.section(), entry.key());
    }

    static double readNumber(ConfigFile config, ConfigFile.Entry entry) {
        if (entry.isInteger()) {
            return config.getInt(entry.section(), entry.key());
        }
        return config.getDouble(entry.section(), entry.key());
    }

    /** Normalized 0..1 value of a numeric entry. */
    static double normalized(ConfigFile config, ConfigFile.Entry entry) {
        double range = entry.max() - entry.min();
        if (range <= 0.0) {
            return 0.0;
        }
        double value = readNumber(config, entry);
        return Math.max(0.0, Math.min(1.0, (value - entry.min()) / range));
    }

    /** Applies a normalized slider value, quantized to a whole number for integer entries and hundredths for decimals. */
    static void applyNormalized(ConfigFile config, ConfigFile.Entry entry, double normalized) throws java.io.IOException {
        double raw = entry.min() + Math.max(0.0, Math.min(1.0, normalized)) * (entry.max() - entry.min());
        if (entry.isInteger()) {
            config.set(entry, (int) Math.round(raw));
        } else {
            config.set(entry, Math.round(raw * 100.0) / 100.0);
        }
    }

    static String format(ConfigFile config, ConfigFile.Entry entry) {
        if (entry.isInteger()) {
            return Integer.toString(config.getInt(entry.section(), entry.key()));
        }
        return formatDecimal(config.getDouble(entry.section(), entry.key()));
    }

    static String formatDecimal(double value) {
        String text = String.format(java.util.Locale.ROOT, "%.2f", value);
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }

    static String nameKey(ConfigFile.Entry entry) {
        return "nimbus.config." + entry.id() + ".name";
    }

    static String tooltipKey(ConfigFile.Entry entry) {
        return "nimbus.config." + entry.id() + ".tooltip";
    }
}
