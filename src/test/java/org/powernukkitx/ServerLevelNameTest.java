package org.powernukkitx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerLevelNameTest {

    @Test
    void onlyParentFolderComponentsAreRejected() {
        for (String name : new String[]{"world", "arena..backup", "..arena", "arena..", "maps/arena..backup", "C:\\worlds\\arena"}) {
            assertFalse(Server.isUnsafeLevelName(name), name);
        }
        for (String name : new String[]{"..", "../world", "worlds/../../etc", "worlds\\..\\x", "world/..", ".. /world", "wor\0ld"}) {
            assertTrue(Server.isUnsafeLevelName(name), name);
        }
    }
}
