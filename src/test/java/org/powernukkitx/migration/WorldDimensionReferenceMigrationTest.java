package org.powernukkitx.migration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldDimensionReferenceMigrationTest {
    @Test
    void replacesInlineDataAndKeepsGeneratorSettings() {
        JsonObject config = legacyConfig();

        assertTrue(MigrationService.migrateDimensionReferences(config));
        var generator = config.getAsJsonObject("generators").getAsJsonObject("3");
        assertEquals("pnx:custom", generator.get("dimension").getAsString());
        assertEquals("flat", generator.get("name").getAsString());
        assertEquals(42, generator.get("seed").getAsLong());
        assertFalse(generator.has("dimensionData"));
        assertFalse(MigrationService.migrateDimensionReferences(config));
    }

    @Test
    void usesStoredNameWhenReferenceAlreadyExists() {
        JsonObject config = legacyConfig();
        var generator = config.getAsJsonObject("generators").getAsJsonObject("3");
        generator.addProperty("dimension", "pnx:other");

        assertTrue(MigrationService.migrateDimensionReferences(config));
        assertEquals("pnx:custom", generator.get("dimension").getAsString());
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
