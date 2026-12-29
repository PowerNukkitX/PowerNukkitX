package org.powernukkitx;

import org.junit.jupiter.api.Test;
import org.powernukkitx.level.Level;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

class PlayerCreditsDeathTest {

    @Test
    void deathEndsTheCredits() {
        TestPlayer player = PlayerFixture.get();
        player.spawned = true;
        player.adventureSettings = new AdventureSettings(player);
        player.setHealthCurrent(20);
        player.showingCredits = true;
        player.pendingEndPortalDestination = mock(Level.class);

        try {
            player.kill();

            assertFalse(player.isShowingCredits());
            assertNull(player.pendingEndPortalDestination);
        } finally {
            player.showingCredits = false;
            player.pendingEndPortalDestination = null;
            player.setHealthCurrent(20);
        }
    }
}
