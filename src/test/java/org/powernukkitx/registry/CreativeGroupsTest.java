package org.powernukkitx.registry;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeGroupsTest {

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
        Registries.CREATIVE.init();
    }

    @Test
    void keepsEveryGroupOfTheVanillaData() throws IOException {
        try (var input = CreativeItemRegistry.class.getClassLoader().getResourceAsStream("gamedata/kaooot/creative_items.json");
             var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            int vanillaGroups = new Gson().fromJson(reader, JsonObject.class).getAsJsonArray("groups").size();

            assertEquals(vanillaGroups, CreativeItemRegistry.GROUPS.size());
        }
    }

    @Test
    void everyEntryPointsToAnExistingGroup() {
        int groups = CreativeItemRegistry.GROUPS.size();

        assertTrue(CreativeItemRegistry.ITEM_DATA.stream().allMatch(entry -> entry.getGroupIndex() < groups));
    }
}
