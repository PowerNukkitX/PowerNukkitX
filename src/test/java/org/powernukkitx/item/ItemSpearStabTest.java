package org.powernukkitx.item;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemSpearStabTest {

    @Test
    void standingStabIsAJabNotALunge() {
        // Standing still: speed 0, not sprinting, not riding. This used to return before any target search.
        assertFalse(ItemSpear.isLunge(0.0f, false, false));
    }

    @Test
    void walkingStabIsAJab() {
        assertFalse(ItemSpear.isLunge(0.10f, false, false));
    }

    @Test
    void sprintingAboveMinimumSpeedIsALunge() {
        assertTrue(ItemSpear.isLunge(0.20f, true, false));
    }

    @Test
    void sprintingBelowMinimumSpeedIsAJab() {
        assertFalse(ItemSpear.isLunge(ItemSpear.MIN_LUNGE_SPEED - 0.01f, true, false));
    }

    @Test
    void ridingAboveMinimumSpeedIsALunge() {
        assertTrue(ItemSpear.isLunge(0.20f, false, true));
    }

    @Test
    void jabAndLungeUseTheBedrockReachBand() {
        // Bedrock piercing_weapon and kinetic_weapon share reach 2.0 to 4.5.
        assertEquals(4.5, ItemSpear.JAB_REACH, 0.0);
        assertEquals(2.0, ItemSpear.JAB_MIN_REACH, 0.0);
        assertEquals(4.5, ItemSpear.LUNGE_REACH, 0.0);
    }
}
