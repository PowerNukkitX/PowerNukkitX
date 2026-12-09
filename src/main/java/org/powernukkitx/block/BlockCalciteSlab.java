package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.item.ItemTool;

public class BlockCalciteSlab extends BlockSlab {
    public static final BlockProperties PROPERTIES = new BlockProperties(CALCITE_SLAB, CommonBlockProperties.MINECRAFT_VERTICAL_HALF);

    public BlockCalciteSlab(BlockState blockState) {
        super(blockState, CALCITE_DOUBLE_SLAB);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getSlabName() {
        return "Calcite";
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

    @Override
    public boolean isSameType(BlockSlab slab) {
        return slab.getId().equals(this.getId());
    }
}
