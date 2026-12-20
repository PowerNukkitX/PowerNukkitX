package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.item.ItemTool;

public class BlockChiseledSoulshale extends BlockSolid {
    public static final BlockProperties PROPERTIES = new BlockProperties(CHISELED_SOULSHALE);

    public BlockChiseledSoulshale() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockChiseledSoulshale(BlockState blockState) {
        super(blockState);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getName() {
        return "Chiseled Soulshale";
    }

    @Override
    public double getHardness() {
        return 2;
    }

    @Override
    public double getResistance() {
        return 6;
    }

    @Override
    public int getToolType() {
        return ItemTool.TYPE_PICKAXE;
    }
}
