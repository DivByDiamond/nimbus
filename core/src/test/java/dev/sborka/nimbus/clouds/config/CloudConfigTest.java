package dev.sborka.nimbus.clouds.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sborka.nimbus.clouds.field.BandSpec;
import dev.sborka.nimbus.config.ConfigFile;
import dev.sborka.nimbus.fog.FogConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CloudConfigTest {
    private static Map<String, ConfigFile.Entry> load(Path file) throws IOException {
        FogConfig.load(file);
        return FogConfig.configFile().entries().stream()
            .collect(Collectors.toMap(ConfigFile.Entry::id, Function.identity()));
    }

    @Test
    void newSettingsHaveDefaultsAndRanges(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nimbus.toml");
        Map<String, ConfigFile.Entry> entries = load(file);
        String text = Files.readString(file);
        for (String key : new String[] {
            "showWithShaderPacks", "cover", "cumulusSize", "cumulusAmount",
            "cumulus", "altocumulus", "cirrus", "windSpeed", "brightness", "followFarTerrain", "farDrawDistance"
        }) {
            assertTrue(entries.containsKey("clouds." + key), "missing entry " + key);
            assertTrue(text.contains("\t" + key + " = "), "missing key in file " + key);
        }
        assertTrue(text.contains("pack's own clouds off"), "shader pack description");
        assertEquals(false, CloudConfig.showWithShaderPacks());
        assertEquals(1.0, CloudConfig.cover());
        assertEquals(1.0, CloudConfig.cumulusSize());
        assertEquals(1.0, CloudConfig.cumulusAmount());
        assertEquals(1.0, CloudConfig.windSpeed());
        assertTrue(CloudConfig.bandEnabled(BandSpec.Style.CUMULUS));
        assertTrue(CloudConfig.bandEnabled(BandSpec.Style.ALTOCUMULUS));
        assertTrue(CloudConfig.bandEnabled(BandSpec.Style.CIRRUS));
        assertEquals(0.25, entries.get("clouds.cover").min());
        assertEquals(2.0, entries.get("clouds.cover").max());
        assertEquals(0.0, entries.get("clouds.windSpeed").min());
        assertEquals(3.0, entries.get("clouds.windSpeed").max());
        assertEquals(1.0, CloudConfig.brightness());
        assertTrue(CloudConfig.followFarTerrain());
        assertEquals(6144, CloudConfig.farDrawDistance());
        assertEquals(8192.0, entries.get("clouds.farDrawDistance").max());
    }

    @Test
    void settingsApplyImmediatelyAndReset(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nimbus.toml");
        Map<String, ConfigFile.Entry> entries = load(file);
        ConfigFile config = FogConfig.configFile();
        config.set(entries.get("clouds.showWithShaderPacks"), true);
        config.set(entries.get("clouds.cover"), 1.5);
        config.set(entries.get("clouds.cumulusSize"), 1.25);
        config.set(entries.get("clouds.cumulusAmount"), 0.75);
        config.set(entries.get("clouds.cumulus"), false);
        config.set(entries.get("clouds.windSpeed"), 2.25);
        assertTrue(CloudConfig.showWithShaderPacks());
        assertEquals(1.5, CloudConfig.cover());
        assertEquals(1.25, CloudConfig.cumulusSize());
        assertEquals(0.75, CloudConfig.cumulusAmount());
        assertFalse(CloudConfig.bandEnabled(BandSpec.Style.CUMULUS));
        assertEquals(2.25, CloudConfig.windSpeed());
        CloudSettings snapshot = CloudSettings.fromConfig();
        assertEquals(1.5f, snapshot.cover());
        assertFalse(snapshot.bandEnabled(BandSpec.Style.CUMULUS));
        config.reset();
        assertTrue(CloudConfig.bandEnabled(BandSpec.Style.CUMULUS));
        assertEquals(1.0, CloudConfig.cover());
        assertEquals(1.0, CloudConfig.windSpeed());
    }
}
