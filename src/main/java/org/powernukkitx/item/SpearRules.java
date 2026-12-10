package org.powernukkitx.item;

/**
 * Bedrock spear numbers and gates, kept free of server objects so they can be unit tested.
 * Source for every value: the Minecraft Wiki Spear page, Bedrock Edition sections
 * (https://minecraft.wiki/w/Spear?action=raw).
 */
public final class SpearRules {

    /**
     * Reach band in blocks, from the authoritative Mojang bedrock-samples wooden_spear item:
     * piercing_weapon (jab) and kinetic_weapon (charge) both use reach min 2.0, max 4.5.
     * Creative reach max is 7.5. hitbox_margin is 0.25.
     */
    public static final double JAB_MIN_REACH = 2.0;
    public static final double JAB_MAX_REACH = 4.5;
    public static final double CREATIVE_REACH = 7.5;
    /** Extra width added to every target's collision box when a jab ray is tested. */
    public static final double HITBOX_MARGIN = 0.25;

    /** Closing speed (blocks per second) needed for a charge attack to deal damage. */
    public static final double CHARGE_DAMAGE_MIN_BPS = 4.6;
    /** Closing speed (blocks per second) needed for a charge attack to also deal knockback. */
    public static final double CHARGE_KNOCKBACK_MIN_BPS = 5.1;
    /** Ticks between two charge hits on the same entity. */
    public static final int CHARGE_REPEAT_DELAY_TICKS = 10;
    /** If the player has not held the charge for more than this many ticks, the next hold is a new charge. */
    public static final int CHARGE_HOLD_GAP_TICKS = 2;
    /** Blocks per second per unit of movement attribute. Sprint 0.13 is about 5.6 blocks per second. */
    public static final double BLOCKS_PER_SECOND_PER_SPEED = 43.17;

    private SpearRules() {
    }

    /** Bedrock jab use cooldown in ticks: 0.65 s, 0.75 s, 0.85 s, 0.95 s, 1.05 s, 1.15 s by tier. */
    public static int jabCooldownTicks(int tier) {
        return switch (tier) {
            case ItemTool.TIER_WOODEN -> 13;
            case ItemTool.TIER_GOLD -> 19;
            case ItemTool.TIER_STONE -> 15;
            case ItemTool.TIER_COPPER -> 17;
            case ItemTool.TIER_IRON -> 19;
            case ItemTool.TIER_DIAMOND -> 21;
            case ItemTool.TIER_NETHERITE -> 23;
            default -> 20;
        };
    }

    /** Charge damage multiplier. Damage = multiplier * closing speed in blocks per second. */
    public static double chargeMultiplier(int tier) {
        return switch (tier) {
            case ItemTool.TIER_WOODEN, ItemTool.TIER_GOLD -> 0.7;
            case ItemTool.TIER_STONE, ItemTool.TIER_COPPER -> 0.82;
            case ItemTool.TIER_IRON -> 0.95;
            case ItemTool.TIER_DIAMOND -> 1.075;
            case ItemTool.TIER_NETHERITE -> 1.2;
            default -> 1.0;
        };
    }

    /** Charge activation delay before the charge can hit, in ticks (0.75 s, 0.7 s, ..., 0.4 s by tier). */
    public static int chargeActivationDelayTicks(int tier) {
        return switch (tier) {
            case ItemTool.TIER_WOODEN -> 15;
            case ItemTool.TIER_GOLD, ItemTool.TIER_STONE -> 14;
            case ItemTool.TIER_COPPER -> 13;
            case ItemTool.TIER_IRON -> 12;
            case ItemTool.TIER_DIAMOND -> 10;
            case ItemTool.TIER_NETHERITE -> 8;
            default -> 12;
        };
    }

    /** Closing speed (blocks per second) at which the engaged stage dismounts a riding target, by tier. */
    public static double dismountSpeedBps(int tier) {
        return switch (tier) {
            case ItemTool.TIER_WOODEN -> 14;
            case ItemTool.TIER_GOLD, ItemTool.TIER_STONE -> 13;
            case ItemTool.TIER_COPPER -> 12;
            case ItemTool.TIER_IRON -> 11;
            case ItemTool.TIER_DIAMOND -> 10;
            case ItemTool.TIER_NETHERITE -> 9;
            default -> 11;
        };
    }

    /** A charge deals damage when its closing speed reaches the damage threshold. */
    public static boolean dealsDamage(double closingBps) {
        return closingBps >= CHARGE_DAMAGE_MIN_BPS;
    }

    /** A charge also deals knockback at the higher threshold. */
    public static boolean dealsKnockback(double closingBps) {
        return closingBps >= CHARGE_KNOCKBACK_MIN_BPS;
    }

    /** The engaged stage dismounts a riding target when the closing speed reaches the tier's dismount speed. */
    public static boolean dismounts(int tier, double closingBps) {
        return closingBps >= dismountSpeedBps(tier);
    }

    /** True once the charge has been held for the tier's activation delay. */
    public static boolean activated(int chargeStartTick, int nowTick, int tier) {
        return nowTick - chargeStartTick >= chargeActivationDelayTicks(tier);
    }

    /**
     * Piercing jab test. The wiki and the item component say the jab "damages all entities in a straight line
     * from the player's view direction". A target is hit when the view ray, between tMin and tMax blocks from the
     * eye, passes through its collision box grown by HITBOX_MARGIN. Direction must be normalized.
     */
    public static boolean rayHitsBox(double ox, double oy, double oz,
                                     double dx, double dy, double dz,
                                     double minX, double minY, double minZ,
                                     double maxX, double maxY, double maxZ,
                                     double tMin, double tMax) {
        double[] o = {ox, oy, oz};
        double[] d = {dx, dy, dz};
        double[] lo = {minX, minY, minZ};
        double[] hi = {maxX, maxY, maxZ};
        double t0 = tMin;
        double t1 = tMax;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < lo[i] || o[i] > hi[i]) return false;
            } else {
                double inv = 1.0 / d[i];
                double a = (lo[i] - o[i]) * inv;
                double b = (hi[i] - o[i]) * inv;
                if (a > b) {
                    double tmp = a;
                    a = b;
                    b = tmp;
                }
                t0 = Math.max(t0, a);
                t1 = Math.min(t1, b);
                if (t0 > t1) return false;
            }
        }
        return true;
    }

    /** True if the entity was not hit by this charge within the repeat delay. A null last hit means never hit. */
    public static boolean repeatAllowed(Integer lastHitTick, int nowTick) {
        return lastHitTick == null || nowTick - lastHitTick >= CHARGE_REPEAT_DELAY_TICKS;
    }
}
