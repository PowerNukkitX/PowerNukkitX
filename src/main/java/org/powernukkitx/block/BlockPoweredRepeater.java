package org.powernukkitx.block;

import org.powernukkitx.block.definition.BlockDefinition;

import org.powernukkitx.block.property.CommonBlockProperties;
import org.jetbrains.annotations.NotNull;

public class BlockPoweredRepeater extends BlockRedstoneRepeater {
    public static final BlockProperties PROPERTIES = new BlockProperties(POWERED_REPEATER, CommonBlockProperties.LOCKED, CommonBlockProperties.MINECRAFT_CARDINAL_DIRECTION, CommonBlockProperties.REPEATER_DELAY);
    public static final BlockDefinition DEFINITION = BlockRedstoneDiode.DEFINITION.toBuilder()
            .lightEmission(7)
            .build();

    @Override
    @NotNull public BlockProperties getProperties() {
        return PROPERTIES;
    }

    public BlockPoweredRepeater() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockPoweredRepeater(BlockState blockstate) {
        super(blockstate, DEFINITION);
        isPowered = true;
    }

    @Override
    public String getName() {
        return "Powered Repeater";
    }

    @Override
    public Block getPowered() {
        return this;
    }

    @Override
    public Block getUnpowered() {
        BlockUnpoweredRepeater blockUnpoweredRepeater = new BlockUnpoweredRepeater();
        return blockUnpoweredRepeater.setPropertyValues(blockstate.getBlockPropertyValues());
    }

    }