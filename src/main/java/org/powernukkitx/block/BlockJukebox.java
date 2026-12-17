package org.powernukkitx.block;

import org.powernukkitx.block.definition.BlockDefinition;

import org.powernukkitx.Player;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.blockentity.BlockEntityJukebox;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemBlock;
import org.powernukkitx.item.ItemMusicDisc;
import org.powernukkitx.item.ItemTool;
import org.powernukkitx.item.customitem.ItemDataDriven;
import org.powernukkitx.math.BlockFace;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

/**
 * @author CreeperFace
 * @since 7.8.2017
 */
public class BlockJukebox extends BlockSolid implements BlockEntityHolder<BlockEntityJukebox> {
    public static final BlockProperties PROPERTIES = new BlockProperties(JUKEBOX);
    public static final BlockDefinition DEFINITION = SOLID.toBuilder()
            .hardness(1)
            .canBeActivated(true)
            .toolType(ItemTool.TYPE_AXE)
            .build();

    @Override
    @NotNull public BlockProperties getProperties() {
        return PROPERTIES;
    }

    public BlockJukebox() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockJukebox(BlockState blockstate) {
        super(blockstate, DEFINITION);
    }

    @Override
    public String getName() {
        return "Jukebox";
    }

    @Override
    @NotNull public Class<? extends BlockEntityJukebox> getBlockEntityClass() {
        return BlockEntityJukebox.class;
    }

    @Override
    @NotNull public String getBlockEntityType() {
        return BlockEntity.JUKEBOX;
    }

    
    @Override
    public Item toItem() {
        return new ItemBlock(new BlockJukebox(), 0);
    }

    
    @Override
    public boolean onActivate(@NotNull Item item, @Nullable Player player, BlockFace blockFace, float fx, float fy, float fz) {
        BlockEntityJukebox jukebox = getOrCreateBlockEntity();
        if (!jukebox.getRecordItem().isNull()) {
            jukebox.dropItem();
            return true;
        }

        if (!item.isNull() && (item instanceof ItemMusicDisc
                || (item instanceof ItemDataDriven dataDriven && dataDriven.getRecord() != null))) {
            Item record = item.clone();
            record.count = 1;
            item.count--;
            jukebox.setRecordItem(record);
            jukebox.play();
            return true;
        }

        return false;
    }

    @Override
    public boolean place(@NotNull Item item, @NotNull Block block, @NotNull Block target, @NotNull BlockFace face, double fx, double fy, double fz, @Nullable Player player) {
        return BlockEntityHolder.setBlockAndCreateEntity(this) != null;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean canBePulled() {
        return false;
    }
}
