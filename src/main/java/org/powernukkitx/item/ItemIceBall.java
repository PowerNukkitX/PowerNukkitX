package org.powernukkitx.item;

/**
 * Thrown like a snowball, but this one hurts.
 */
public class ItemIceBall extends ProjectileItem {
    public ItemIceBall() {
        this(0, 1);
    }

    public ItemIceBall(Integer meta) {
        this(meta, 1);
    }

    public ItemIceBall(Integer meta, int count) {
        super(ICE_BALL, 0, count, "Ice Ball");
    }

    @Override
    public int getMaxStackSize() {
        return 16;
    }

    @Override
    public String getProjectileEntityType() {
        return ICE_BALL;
    }

    @Override
    public float getThrowForce() {
        return 1.5f;
    }
}
