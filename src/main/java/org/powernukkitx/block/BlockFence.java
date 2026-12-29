package org.powernukkitx.block;

import org.powernukkitx.Player;
import org.powernukkitx.block.customblock.BlockDataDriven;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLeashKnot;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.Level;
import org.powernukkitx.item.ItemTool;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.SimpleAxisAlignedBB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.powernukkitx.block.definition.BlockDefinition;

import java.util.ArrayList;
import java.util.List;

import static org.powernukkitx.math.VectorMath.calculateFace;

/**
 * @author xtypr
 * @since 2015/12/7
 */
public abstract class BlockFence extends BlockTransparent implements BlockConnectable, StateDeriving {
    public static final BlockDefinition DEFINITION = TRANSPARENT.toBuilder()
            .hardness(2)
            .resistance(3)
            .toolType(ItemTool.TYPE_AXE)
            .burnChance(5)
            .burnAbility(20)
            .waterloggingLevel(1)
            .build();

    public BlockFence(BlockState blockState) {
        this(blockState, DEFINITION);
    }

    public BlockFence(BlockState blockState, BlockDefinition definition) {
        super(blockState, definition);
    }

    @Override
    protected AxisAlignedBB recalculateBoundingBox() {
        boolean north = this.canConnect(this.north());
        boolean south = this.canConnect(this.south());
        boolean west = this.canConnect(this.west());
        boolean east = this.canConnect(this.east());
        double n = north ? 0 : 0.375;
        double s = south ? 1 : 0.625;
        double w = west ? 0 : 0.375;
        double e = east ? 1 : 0.625;
        return new SimpleAxisAlignedBB(
            this.x + w,
            this.y,
            this.z + n,
            this.x + e,
            this.y + 1.5,
            this.z + s
        );
    }

    @Override
    public boolean canBeActivated() {
        return true;
    }

    @Override
    public boolean onActivate(@NotNull Item item, @Nullable Player player, BlockFace blockFace, float fx, float fy, float fz) {
        if (player != null && this.level != null) {
            final AxisAlignedBB search = new SimpleAxisAlignedBB(
                    this.x - 7, this.y - 7, this.z - 7,
                    this.x + 8, this.y + 8, this.z + 8);
            final List<Entity> toTie = new ArrayList<>();
            for (Entity e : this.level.getNearbyEntities(search)) {
                if (e.getLeashedTo() == player) {
                    toTie.add(e);
                }
            }
            if (!toTie.isEmpty()) {
                final EntityLeashKnot knot = EntityLeashKnot.getOrCreate(this);
                if (knot != null) {
                    for (Entity e : toTie) {
                        e.setLeashedTo(knot);
                        e.setPersistent(true);
                    }
                    return true;
                }
            }
        }
        return super.onActivate(item, player, blockFace, fx, fy, fz);
    }

    @Override
    public boolean canConnect(Block block) {
        if (block instanceof BlockDataDriven dataDriven && !dataDriven.acceptsConnectionFrom(this, true)) {
            return false;
        }
        if (block instanceof BlockFence) {
            if (block.getId().equals(NETHER_BRICK_FENCE) || this.getId().equals(NETHER_BRICK_FENCE)) {
                return block.getId().equals(this.getId());
            }
            return true;
        }
        if (block instanceof BlockTrapdoor trapdoor) {
            return trapdoor.isOpen() && trapdoor.getBlockFace() == calculateFace(this, trapdoor);
        }
        return block instanceof BlockFenceGate || block.isSolid() && !block.isTransparent();
    }


    @Override
    public boolean autoConfigureState() {
        return HorizontalConnections.configure(this);
    }

    @Override
    public int onUpdate(int type) {
        if (type == Level.BLOCK_UPDATE_NORMAL) {
            if (autoConfigureState()) {
                level.setBlock(this, this, true);
            }
            return type;
        }
        return super.onUpdate(type);
    }

    @Override
    public boolean place(@NotNull Item item, @NotNull Block block, @NotNull Block target, @NotNull BlockFace face, double fx, double fy, double fz, @Nullable Player player) {
        autoConfigureState();
        return super.place(item, block, target, face, fx, fy, fz, player);
    }
}
