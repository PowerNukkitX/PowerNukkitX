package org.powernukkitx.entity;

/**
 * Pure decision rules for entity fire. Kept free of world state so they can be unit tested.
 */
public final class FireRules {

    private FireRules() {
    }

    /**
     * Whether a periodic fire check should put out a burning player.
     * <p>
     * A player still touching a fire block is re-ignited on every tick, so a timed extinguish would
     * switch the burning flag off and on again. Players standing in fire therefore stay lit.
     *
     * @param insideFire  the player is touching a fire block
     * @param creative    the player is in creative mode
     * @param rainExposed it is raining and the player can see the sky
     * @return {@code true} if the player should be extinguished
     */
    public static boolean extinguishOnPeriodicCheck(boolean insideFire, boolean creative, boolean rainExposed) {
        return !insideFire && (creative || rainExposed);
    }

    /**
     * Whether water puts out a burning entity (vanilla parity: entering water extinguishes fire).
     *
     * @param touchingWater the entity's body touches water
     * @return {@code true} if the entity should be extinguished
     */
    public static boolean shouldExtinguishInWater(boolean touchingWater) {
        return touchingWater;
    }
}
