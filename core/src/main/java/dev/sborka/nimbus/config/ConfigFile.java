package dev.sborka.nimbus.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small TOML subset reader and writer for {@code nimbus.toml}: {@code [section]} headers, {@code key = value} lines
 * and {@code #} comments. Loader independent, so every Minecraft version and loader reads the same file.
 * Missing or invalid values fall back to the defaults; the file is rewritten with comments when keys are missing.
 * Entries carry their type and range so the settings screen can be built from the definitions.
 */
public final class ConfigFile {
    /** One declared key with its description and allowed range. Range is unused for booleans. */
    public record Entry(String section, String key, String comment, Object fallback, double min, double max) {
        public boolean isBool() {
            return fallback instanceof Boolean;
        }

        public boolean isInteger() {
            return fallback instanceof Integer;
        }

        public boolean isDecimal() {
            return fallback instanceof Double;
        }

        /** Unique name of the key within the file, for translation keys and logs. */
        public String id() {
            return section.isEmpty() ? key : section + "." + key;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, String> raw = new LinkedHashMap<>();
    private Path file;

    /** Declares a boolean entry. */
    public ConfigFile bool(String section, String key, String comment, boolean fallback) {
        entries.add(new Entry(section, key, comment, fallback, 0, 0));
        return this;
    }

    /** Declares an integer entry with an inclusive range. */
    public ConfigFile integer(String section, String key, String comment, int fallback, int min, int max) {
        entries.add(new Entry(section, key, comment, fallback, min, max));
        return this;
    }

    /** Declares a decimal entry with an inclusive range. */
    public ConfigFile decimal(String section, String key, String comment, double fallback, double min, double max) {
        entries.add(new Entry(section, key, comment, fallback, min, max));
        return this;
    }

    /** All declared entries in declaration order. */
    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public boolean getBool(String section, String key) {
        Entry e = find(section, key);
        String v = raw.get(id(section, key));
        if (v != null && (v.equals("true") || v.equals("false"))) {
            return v.equals("true");
        }
        return (Boolean) e.fallback();
    }

    public int getInt(String section, String key) {
        Entry e = find(section, key);
        String v = raw.get(id(section, key));
        if (v != null) {
            try {
                return (int) Math.max(e.min(), Math.min(e.max(), Long.parseLong(v)));
            } catch (NumberFormatException ignored) {
                // falls through to the default
            }
        }
        return (Integer) e.fallback();
    }

    public double getDouble(String section, String key) {
        Entry e = find(section, key);
        String v = raw.get(id(section, key));
        if (v != null) {
            try {
                double d = Double.parseDouble(v);
                if (!Double.isNaN(d)) {
                    return Math.max(e.min(), Math.min(e.max(), d));
                }
            } catch (NumberFormatException ignored) {
                // falls through to the default
            }
        }
        return (Double) e.fallback();
    }

    /** Reads the file if it exists, then writes it back when it is missing or lacks a declared key. */
    public void load(Path file) throws IOException {
        this.file = file;
        raw.clear();
        if (Files.exists(file)) {
            parse(Files.readAllLines(file, StandardCharsets.UTF_8));
        }
        boolean complete = Files.exists(file);
        for (Entry e : entries) {
            if (!raw.containsKey(id(e.section(), e.key()))) {
                complete = false;
            }
        }
        if (!complete) {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, render(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Changes a declared entry, clamps it to its range and saves the file when it was loaded. The new value is visible
     * to readers immediately.
     */
    public void set(Entry entry, Object value) throws IOException {
        Entry declared = find(entry.section(), entry.key());
        String text;
        if (declared.isBool()) {
            if (!(value instanceof Boolean bool)) {
                throw new IllegalArgumentException("Expected a boolean for " + declared.id());
            }
            text = bool ? "true" : "false";
        } else if (declared.isInteger()) {
            if (!(value instanceof Number number)) {
                throw new IllegalArgumentException("Expected an integer for " + declared.id());
            }
            long clamped = Math.max((long) declared.min(), Math.min((long) declared.max(), number.longValue()));
            text = Long.toString(clamped);
        } else {
            if (!(value instanceof Number number)) {
                throw new IllegalArgumentException("Expected a number for " + declared.id());
            }
            double d = number.doubleValue();
            if (Double.isNaN(d)) {
                throw new IllegalArgumentException("Not a number for " + declared.id());
            }
            d = Math.max(declared.min(), Math.min(declared.max(), d));
            text = Double.toString(d);
        }
        raw.put(id(declared.section(), declared.key()), text);
        save();
    }

    /** Restores every declared key to its default value and saves the file when it was loaded. */
    public void reset() throws IOException {
        raw.clear();
        save();
    }

    private void save() throws IOException {
        if (file == null) {
            return;
        }
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, render(), StandardCharsets.UTF_8);
    }

    private void parse(List<String> lines) {
        String section = "";
        for (String line : lines) {
            String t = line.strip();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            if (t.startsWith("[") && t.endsWith("]")) {
                section = t.substring(1, t.length() - 1).strip();
                continue;
            }
            int eq = t.indexOf('=');
            if (eq > 0) {
                String value = t.substring(eq + 1).strip();
                int hash = value.indexOf('#');
                if (hash >= 0) {
                    value = value.substring(0, hash).strip();
                }
                raw.put(id(section, t.substring(0, eq).strip()), value);
            }
        }
    }

    private String render() {
        StringBuilder out = new StringBuilder();
        String section = null;
        for (Entry e : entries) {
            if (!e.section().equals(section)) {
                if (section != null) {
                    out.append('\n');
                }
                section = e.section();
                if (!section.isEmpty()) {
                    out.append('[').append(section).append("]\n");
                }
            }
            out.append("\t#").append(e.comment()).append('\n');
            if (e.fallback() instanceof Double || e.fallback() instanceof Integer) {
                out.append("\t#Range: ").append(fmt(e.min())).append(" ~ ").append(fmt(e.max())).append('\n');
            }
            Object current;
            if (e.isBool()) {
                current = getBool(e.section(), e.key());
            } else if (e.isInteger()) {
                current = getInt(e.section(), e.key());
            } else {
                current = getDouble(e.section(), e.key());
            }
            out.append('\t').append(e.key()).append(" = ").append(current).append('\n');
        }
        return out.toString();
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }

    private Entry find(String section, String key) {
        for (Entry e : entries) {
            if (e.section().equals(section) && e.key().equals(key)) {
                return e;
            }
        }
        throw new IllegalArgumentException("Undeclared config key " + section + "." + key);
    }

    private static String id(String section, String key) {
        return section + "." + key;
    }
}
