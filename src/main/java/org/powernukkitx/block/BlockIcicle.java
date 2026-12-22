package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.Player;
import org.powernukkitx.block.property.enums.DripstoneThickness;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.BlockFace;

import java.util.concurrent.ThreadLocalRandom;

import static org.powernukkitx.block.property.CommonBlockProperties.ATTACHED_BIT;
import static org.powernukkitx.block.property.CommonBlockProperties.DRIPSTONE_THICKNESS;
import static org.powernukkitx.block.property.CommonBlockProperties.HANGING;

/**
 * The ice counterpart of pointed dripstone. It shapes, falls and hurts the same way, but never drips
 * and only grows downwards from packed ice.
 *
 * @author xRookieFight
 * @since 15/10/2026
 */
public class BlockIcicle extends BlockPointedDripstone {
    // hmm, no idea what attached_bit means to the client yet, so it just stays as stored
    public static final BlockProperties PROPERTIES = new BlockProperties(ICICLE, ATTACHED_BIT, DRIPSTONE_THICKNESS, HANGING);

    private static final double GROWTH_CHANCE = 64 / 5625d;
    private static final int MAX_GROWN_LENGTH = 5;

    public BlockIcicle() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockIcicle(BlockState blockState) {
        super(blockState);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getName() {
        return "Icicle";
    }

    @Override
    public double getHardness() {
        return 0.5;
    }

    // Same box as the client: centred, narrower towards the tip, which leaves 5/16 free at its end
    private double halfWidth() {
        return switch (getThickness()) {
            case BASE -> 6.0 / 16;
            case MIDDLE -> 5.0 / 16;
            case FRUSTUM -> 4.0 / 16;
            case TIP, MERGE -> 3.0 / 16;
        };
    }

    @Override
    public double getMinX() {
        return x + 0.5 - halfWidth();
    }

    @Override
    public double getMaxX() {
        return x + 0.5 + halfWidth();
    }

    @Override
    public double getMinZ() {
        return z + 0.5 - halfWidth();
    }

    @Override
    public double getMaxZ() {
        return z + 0.5 + halfWidth();
    }

    @Override
    public double getMinY() {
        return y + (getThickness() == DripstoneThickness.TIP && isHanging() ? 5.0 / 16 : 0);
    }

    @Override
    public double getMaxY() {
        return y + (getThickness() == DripstoneThickness.TIP && !isHanging() ? 11.0 / 16 : 1);
    }

    @Override
    public double getResistance() {
        return 0.5;
    }

    @Override
    public boolean place(@Nullable Item item, @NotNull Block block, @Nullable Block target, @NotNull BlockFace face, double fx, double fy, double fz, Player player) {
        // growing and reshaping come through here too, without a target, and those know what they are doing
        if (target != null && (face.getAxis() != BlockFace.Axis.Y || !isSupported(block, face == BlockFace.DOWN))) {
            return false;
        }
        return super.place(item, block, target, face, fx, fy, fz, player);
    }

    @Override
    public int onUpdate(int type) {
        if (type != Level.BLOCK_UPDATE_RANDOM) {
            return super.onUpdate(type);
        }
        if (isHanging() && getThickness() == DripstoneThickness.TIP
                && ThreadLocalRandom.current().nextDouble() < GROWTH_CHANCE && canGrow()) {
            grow();
        }
        return type;
    }

    private boolean canGrow() {
        if (getLevelBlockAtLayer(1) instanceof BlockLiquid) {
            return false;
        }
        // the length helper counts what is above this tip, so the tip itself comes on top
        int above = getPointedDripStoneLength(getFloorX(), getFloorY(), getFloorZ(), true);
        return above + 1 < MAX_GROWN_LENGTH && up(above + 1).getId().equals(PACKED_ICE);
    }

    private boolean isSupported(Block at, boolean hanging) {
        Block support = hanging ? at.up() : at.down();
        if (support instanceof BlockIcicle icicle) {
            return icicle.isHanging() == hanging;
        }
        return support.isSolid(hanging ? BlockFace.DOWN : BlockFace.UP);
    }
}
