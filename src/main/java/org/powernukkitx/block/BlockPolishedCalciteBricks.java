package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.item.ItemTool;

public class BlockPolishedCalciteBricks extends BlockSolid {
    public static final BlockProperties PROPERTIES = new BlockProperties(POLISHED_CALCITE_BRICKS);

    public BlockPolishedCalciteBricks() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockPolishedCalciteBricks(BlockState blockState) {
        super(blockState);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getName() {
        return "Polished Calcite Bricks";
    }

    @Override
    public double getHardness() {
        return 0.75;
    }

    @Override
    public double getResistance() {
        return 0.75;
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
