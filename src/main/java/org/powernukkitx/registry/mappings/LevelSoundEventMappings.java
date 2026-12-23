package org.powernukkitx.registry.mappings;

import com.google.common.collect.HashBiMap;
import org.powernukkitx.registry.mappings.loader.LevelSoundEventRegistryLoader;

/**
 * Holds the level sound event mapping apart from {@link MappingRegistries}, whose initialization also
 * loads the Java Edition block mappings. Those take over a second and are not needed to resolve a sound.
 */
public final class LevelSoundEventMappings {
    /**
     * The registry exposed as {@link MappingRegistries#LEVEL_SOUND_EVENT}: numeric level sound event id
     * to Bedrock string identifier.
     */
    public static final SimpleMappingRegistry<HashBiMap<Integer, String>> REGISTRY = SimpleMappingRegistry.create(
            "mappings/level_sound_id_map.json",
            LevelSoundEventRegistryLoader::new
    );

    private LevelSoundEventMappings() {
    }
}
