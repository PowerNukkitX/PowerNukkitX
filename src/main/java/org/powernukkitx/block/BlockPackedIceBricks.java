package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.item.ItemTool;

public class BlockPackedIceBricks extends BlockSolid {
    public static final BlockProperties PROPERTIES = new BlockProperties(PACKED_ICE_BRICKS);

    public BlockPackedIceBricks() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockPackedIceBricks(BlockState blockState) {
        super(blockState);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getName() {
        return "Packed Ice Bricks";
    }

    @Override
    public double getHardness() {
        return 0.5;
    }

    @Override
    public double getResistance() {
        return 0.5;
    }

    @Override
    public int getToolType() {
        return ItemTool.TYPE_PICKAXE;
    }

    @Override
    public int getToolTier() {
        return ItemTool.TIER_WOODEN;
    }

    @Override
    public boolean canHarvestWithHand() {
        return false;
    }
}
