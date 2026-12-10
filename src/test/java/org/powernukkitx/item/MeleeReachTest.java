package org.powernukkitx.item;

import org.junit.jupiter.api.Test;
import org.powernukkitx.math.SimpleAxisAlignedBB;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeleeReachTest {

    // A zombie-sized box, 1 block wide, 1.95 tall, standing at x=3 with its near face at x=2.5.
    private static final SimpleAxisAlignedBB ZOMBIE = new SimpleAxisAlignedBB(2.5, 0.0, -0.5, 3.5, 1.95, 0.5);

    @Test
    void baseReachIsThreeInSurvivalAndFiveInCreative() {
        assertEquals(3.0, MeleeReach.SURVIVAL);
        assertEquals(5.0, MeleeReach.CREATIVE);
    }

    @Test
    void distanceToBoxIsZeroInsideAndToTheNearFace() {
        assertEquals(0.0, MeleeReach.distanceToBox(3.0, 1.0, 0.0, ZOMBIE), 1e-9);
        assertEquals(2.0, MeleeReach.distanceToBox(0.5, 1.0, 0.0, ZOMBIE), 1e-9);
    }

    @Test
    void distanceToBoxUsesTheNearestCorner() {
        // Diagonal from the near corner (2.5, 1.95, 0.5): offset (1, 1) in y/z.
        double d = MeleeReach.distanceToBox(1.5, 2.95, 1.5, ZOMBIE);
        assertEquals(Math.sqrt(1.0 + 1.0 + 1.0), d, 1e-9);
    }

    @Test
    void swordHitAtTwoAndAHalfBlocksIsInReach() {
        assertTrue(MeleeReach.inReach(2.5, MeleeReach.SURVIVAL));
    }

    @Test
    void swordHitBeyondLatencySlackIsOutOfReach() {
        // 3.0 reach plus the 0.25 latency slack: 3.3 is out, 3.2 is in.
        assertFalse(MeleeReach.inReach(3.3, MeleeReach.SURVIVAL));
        assertTrue(MeleeReach.inReach(3.2, MeleeReach.SURVIVAL));
    }

    @Test
    void swordDoesNotReachFiveBlocksInSurvival() {
        assertFalse(MeleeReach.inReach(4.5, MeleeReach.SURVIVAL));
    }

    @Test
    void spearJabReachIsFourInSurvivalAndNotFive() {
        assertEquals(ItemSpear.MELEE_REACH_SURVIVAL, 4.0);
        assertTrue(MeleeReach.inReach(4.0, ItemSpear.MELEE_REACH_SURVIVAL));
        assertFalse(MeleeReach.inReach(4.5, ItemSpear.MELEE_REACH_SURVIVAL));
    }

    @Test
    void creativeKeepsFiveBlocks() {
        assertTrue(MeleeReach.inReach(5.2, MeleeReach.CREATIVE));
        assertFalse(MeleeReach.inReach(5.5, MeleeReach.CREATIVE));
    }
}
