package org.powernukkitx.item;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpearRulesTest {

    @Test
    void jabReachMatchesBedrockItemComponents() {
        // mojang/bedrock-samples wooden_spear: piercing_weapon reach 2.0 to 4.5, creative 7.5, hitbox_margin 0.25
        assertEquals(2.0, SpearRules.JAB_MIN_REACH, 0.0);
        assertEquals(4.5, SpearRules.JAB_MAX_REACH, 0.0);
        assertEquals(7.5, SpearRules.CREATIVE_REACH, 0.0);
        assertEquals(0.25, SpearRules.HITBOX_MARGIN, 0.0);
    }

    @Test
    void jabCooldownsMatchWiki() {
        assertEquals(13, SpearRules.jabCooldownTicks(ItemTool.TIER_WOODEN));
        assertEquals(15, SpearRules.jabCooldownTicks(ItemTool.TIER_STONE));
        assertEquals(17, SpearRules.jabCooldownTicks(ItemTool.TIER_COPPER));
        assertEquals(19, SpearRules.jabCooldownTicks(ItemTool.TIER_GOLD));
        assertEquals(19, SpearRules.jabCooldownTicks(ItemTool.TIER_IRON));
        assertEquals(21, SpearRules.jabCooldownTicks(ItemTool.TIER_DIAMOND));
        assertEquals(23, SpearRules.jabCooldownTicks(ItemTool.TIER_NETHERITE));
    }

    @Test
    void chargeMultipliersMatchWiki() {
        assertEquals(0.7, SpearRules.chargeMultiplier(ItemTool.TIER_WOODEN), 1e-9);
        assertEquals(0.7, SpearRules.chargeMultiplier(ItemTool.TIER_GOLD), 1e-9);
        assertEquals(0.82, SpearRules.chargeMultiplier(ItemTool.TIER_STONE), 1e-9);
        assertEquals(0.82, SpearRules.chargeMultiplier(ItemTool.TIER_COPPER), 1e-9);
        assertEquals(0.95, SpearRules.chargeMultiplier(ItemTool.TIER_IRON), 1e-9);
        assertEquals(1.075, SpearRules.chargeMultiplier(ItemTool.TIER_DIAMOND), 1e-9);
        assertEquals(1.2, SpearRules.chargeMultiplier(ItemTool.TIER_NETHERITE), 1e-9);
    }

    @Test
    void damageNeedsClosingSpeedOf46BlocksPerSecond() {
        assertTrue(SpearRules.dealsDamage(4.6));
        assertFalse(SpearRules.dealsDamage(4.59));
    }

    @Test
    void knockbackNeedsClosingSpeedOf51BlocksPerSecond() {
        assertTrue(SpearRules.dealsKnockback(5.1));
        assertFalse(SpearRules.dealsKnockback(5.09));
    }

    @Test
    void dismountUsesTierSpeed() {
        assertTrue(SpearRules.dismounts(ItemTool.TIER_DIAMOND, 10.0));
        assertFalse(SpearRules.dismounts(ItemTool.TIER_DIAMOND, 9.9));
        assertTrue(SpearRules.dismounts(ItemTool.TIER_NETHERITE, 9.0));
        assertFalse(SpearRules.dismounts(ItemTool.TIER_WOODEN, 13.9));
    }

    @Test
    void activationDelayIsPerTier() {
        assertFalse(SpearRules.activated(0, 14, ItemTool.TIER_WOODEN));
        assertTrue(SpearRules.activated(0, 15, ItemTool.TIER_WOODEN));
        assertFalse(SpearRules.activated(0, 7, ItemTool.TIER_NETHERITE));
        assertTrue(SpearRules.activated(0, 8, ItemTool.TIER_NETHERITE));
    }

    @Test
    void jabRayHitsTargetInsideBandOnly() {
        // Ray along +z from the origin. Box at z 3..4, x -0.5..0.5, y 0..1.
        assertTrue(SpearRules.rayHitsBox(0, 0.5, 0, 0, 0, 1, -0.5, 0, 3, 0.5, 1, 4, 2.0, 4.5));
        // Box at z 5..6 is past the 4.5 band: not hit.
        assertFalse(SpearRules.rayHitsBox(0, 0.5, 0, 0, 0, 1, -0.5, 0, 5, 0.5, 1, 6, 2.0, 4.5));
        // Box at z 0.5..1 is inside the 2.0 minimum: not hit.
        assertFalse(SpearRules.rayHitsBox(0, 0.5, 0, 0, 0, 1, -0.5, 0, 0.5, 0.5, 1, 1, 2.0, 4.5));
    }

    @Test
    void jabRayUsesHitboxMarginWidth() {
        // Box offset 0.6 to the side of the ray: a plain box misses, a box grown by the 0.25 margin also misses.
        assertFalse(SpearRules.rayHitsBox(0, 0.5, 0, 0, 0, 1, 0.6, 0, 3, 1.6, 1, 4, 2.0, 4.5));
        // Box offset 0.2 to the side: grown by 0.25 it reaches the ray.
        assertTrue(SpearRules.rayHitsBox(0, 0.5, 0, 0, 0, 1, 0.2 - 0.25, 0, 3 - 0.25, 1.2 + 0.25, 1, 4 + 0.25, 2.0, 4.5));
    }

    @Test
    void repeatDelayIsTenTicksPerEntity() {
        assertTrue(SpearRules.repeatAllowed(null, 100));
        assertFalse(SpearRules.repeatAllowed(100, 109));
        assertTrue(SpearRules.repeatAllowed(100, 110));
    }
}
