package org.powernukkitx.item;

import org.powernukkitx.math.AxisAlignedBB;

/**
 * Bedrock melee reach: how far from the attacker's eye the target's hitbox may be and still be hit.
 * <p>
 * Source for the base values: the Minecraft Wiki Interaction range page, Bedrock Edition entity row
 * (3 blocks in survival, 5 blocks in creative). The sword page gives the same 3-block attack range.
 * Each weapon overrides this through {@link Item#getMeleeReach(boolean)}; the spear's jab uses
 * {@link ItemSpear#MELEE_REACH_SURVIVAL}.
 * <p>
 * Kept free of server objects so it can be unit tested.
 */
public final class MeleeReach {

    /** Default melee reach in survival and adventure, in blocks. */
    public static final double SURVIVAL = 3.0;
    /** Default melee reach in creative, in blocks. */
    public static final double CREATIVE = 5.0;
    /**
     * Slack in blocks for latency. The server's copy of the player trails the client by a few ticks, so a
     * hit that was in reach on the client can be a fraction of a block out of reach on the server.
     */
    public static final double LATENCY_TOLERANCE = 0.25;

    private MeleeReach() {
    }

    /**
     * Distance from a point to the nearest point of a box. Zero when the point is inside the box.
     */
    public static double distanceToBox(double px, double py, double pz, AxisAlignedBB box) {
        double dx = gap(px, box.getMinX(), box.getMaxX());
        double dy = gap(py, box.getMinY(), box.getMaxY());
        double dz = gap(pz, box.getMinZ(), box.getMaxZ());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** True when a target at this distance is inside the reach, including the latency slack. */
    public static boolean inReach(double distance, double reach) {
        return distance <= reach + LATENCY_TOLERANCE;
    }

    private static double gap(double value, double min, double max) {
        if (value < min) return min - value;
        if (value > max) return value - max;
        return 0.0;
    }
}
