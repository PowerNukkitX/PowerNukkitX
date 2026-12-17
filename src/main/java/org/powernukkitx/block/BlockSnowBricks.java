package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.item.ItemTool;

public class BlockSnowBricks extends BlockSolid {
    public static final BlockProperties PROPERTIES = new BlockProperties(SNOW_BRICKS);

    public BlockSnowBricks() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockSnowBricks(BlockState blockState) {
        super(blockState);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getName() {
        return "Snow Bricks";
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
        return ItemTool.TYPE_SHOVEL;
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
