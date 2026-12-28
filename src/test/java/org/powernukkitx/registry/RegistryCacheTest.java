package org.powernukkitx.registry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.powernukkitx.network.NetworkConstants;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RegistryCacheTest {
    private static final int SECTIONS = 5;

    @Test
    void aCacheWrittenBeforeTheGroupsWereKeptApartIsRebuilt(@TempDir Path directory) throws IOException {
        assertNull(RegistryCache.tryLoad(writeCache(directory, 2)));
        assertNotNull(RegistryCache.tryLoad(writeCache(directory, 3)));
    }

    private static Path writeCache(Path directory, int schemaVersion) throws IOException {
        Path path = directory.resolve("registry-cache-" + schemaVersion + ".bin");
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(path))) {
            out.writeBytes("PNXC");
            out.writeByte(schemaVersion);
            out.writeUTF(NetworkConstants.CODEC.getMinecraftVersion());
            for (int section = 1; section <= SECTIONS; section++) {
                out.writeByte(section);
                out.writeInt(0);
            }
        }
        return path;
    }
}
