package org.powernukkitx.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FireRulesTest {

    @Test
    void playerStandingInFireStaysLitEvenWhenCreative() {
        assertFalse(FireRules.extinguishOnPeriodicCheck(true, true, false));
    }

    @Test
    void playerStandingInFireStaysLitWhenRainExposed() {
        assertFalse(FireRules.extinguishOnPeriodicCheck(true, false, true));
    }

    @Test
    void creativePlayerOutsideFireIsExtinguished() {
        assertTrue(FireRules.extinguishOnPeriodicCheck(false, true, false));
    }

    @Test
    void rainExposedPlayerOutsideFireIsExtinguished() {
        assertTrue(FireRules.extinguishOnPeriodicCheck(false, false, true));
    }

    @Test
    void survivalPlayerOutsideFireAndDryIsNotExtinguished() {
        assertFalse(FireRules.extinguishOnPeriodicCheck(false, false, false));
    }

    @Test
    void waterPutsOutBurningEntity() {
        assertTrue(FireRules.shouldExtinguishInWater(true));
    }

    @Test
    void dryEntityKeepsBurning() {
        assertFalse(FireRules.shouldExtinguishInWater(false));
    }
}
