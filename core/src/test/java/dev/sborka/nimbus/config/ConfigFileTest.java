package dev.sborka.nimbus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
    private static ConfigFile declared() {
        return new ConfigFile()
            .bool("", "enabled", "on", true)
            .decimal("clouds", "density", "d", 0.9, 0.2, 1.0)
            .integer("clouds", "drawDistance", "r", 1024, 256, 2048);
    }

    @Test
    void writesDefaultsWhenMissing(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("cfg/nimbus.toml");
        ConfigFile cfg = declared();
        cfg.load(file);
        assertTrue(Files.readString(file).contains("[clouds]"));
        assertEquals(0.9, cfg.getDouble("clouds", "density"));
        assertEquals(1024, cfg.getInt("clouds", "drawDistance"));
    }

    @Test
    void readsValuesAndClamps(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nimbus.toml");
        Files.writeString(file, "enabled = false\n[clouds]\n\tdensity = 5.0 # too high\n\tdrawDistance = abc\n");
        ConfigFile cfg = declared();
        cfg.load(file);
        assertEquals(false, cfg.getBool("", "enabled"));
        assertEquals(1.0, cfg.getDouble("clouds", "density"));
        assertEquals(1024, cfg.getInt("clouds", "drawDistance"));
    }
}
