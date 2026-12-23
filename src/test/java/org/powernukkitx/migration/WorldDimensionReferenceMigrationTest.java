package org.powernukkitx.migration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class WorldDimensionReferenceMigrationTest {
    @Test
    void replacesInlineDataAndKeepsGeneratorSettings(@TempDir Path world) throws IOException {
        Path configPath = world.resolve("config.json");
        Files.writeString(configPath, legacyConfig().toString());

        var config = MigrationService.readLevelConfig(configPath);
        var generator = config.generators().get(3);
        assertEquals("pnx:custom", generator.dimension());
        assertEquals("flat", generator.name());
        assertEquals(42, generator.seed());

        String migrated = Files.readString(configPath);
        var savedGenerator = JsonParser.parseString(migrated).getAsJsonObject()
                .getAsJsonObject("generators").getAsJsonObject("3");
        assertEquals("pnx:custom", savedGenerator.get("dimension").getAsString());
        assertFalse(savedGenerator.has("dimensionData"));
        assertEquals(config, MigrationService.readLevelConfig(configPath));
        assertEquals(migrated, Files.readString(configPath));
    }

    @Test
    void usesStoredNameWhenReferenceAlreadyExists(@TempDir Path world) throws IOException {
        JsonObject config = legacyConfig();
        var generator = config.getAsJsonObject("generators").getAsJsonObject("3");
        generator.addProperty("dimension", "pnx:other");
        Path configPath = world.resolve("config.json");
        Files.writeString(configPath, config.toString());

        assertEquals("pnx:custom", MigrationService.readLevelConfig(configPath).generators().get(3).dimension());
    }

    private static JsonObject legacyConfig() {
        return JsonParser.parseString("""
                {"generators":{"3":{"name":"flat","seed":42,"dimensionData":{
                    "dimensionName":"pnx:custom","dimensionId":1000,"minHeight":-64,"maxHeight":447,
                    "height":512,"chunkSectionCount":32
                }}}}
                """).getAsJsonObject();
    }
}
