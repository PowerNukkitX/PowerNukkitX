package org.powernukkitx.block;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.entity.mob.EntityFrostbite;
import org.powernukkitx.entity.mob.EntityStray;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.GameRule;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Sound;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.SimpleAxisAlignedBB;

import java.util.ArrayDeque;
import java.util.Deque;

import static org.powernukkitx.block.property.CommonBlockProperties.AGE_4;

/**
 * Thin ice that cracks under whoever stands on it and gives way after the third crack, passing one
 * crack on to the brittle ice around it. It never melts and leaves no water behind.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public class BlockBrittleIce extends BlockIce {
    public static final BlockProperties PROPERTIES = new BlockProperties(BRITTLE_ICE, AGE_4);

    private static final int CRACK_INTERVAL = 24;

    public BlockBrittleIce() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockBrittleIce(BlockState blockState) {
        super(blockState);
    }

    @Override
    @NotNull
    public BlockProperties getProperties() {
        return PROPERTIES;
    }

    @Override
    public String getName() {
        return "Brittle Ice";
    }

    @Override
    public double getResistance() {
        return 0.5;
    }

    @Override
    public boolean hasEntityStepSensor() {
        return true;
    }

    @Override
    public boolean breaksWhenMoved() {
        return true;
    }

    @Override
    public boolean sticksToPiston() {
        return false;
    }

    public int getAge() {
        return getPropertyValue(AGE_4);
    }

    public void setAge(int age) {
        setPropertyValue(AGE_4, age);
    }

    @Override
    public boolean onBreak(Item item) {
        return this.getLevel().setBlock(this, Block.get(BlockID.AIR), true);
    }

    @Override
    public void onEntityStepOn(Entity entity) {
        if (canCrack(entity)) {
            crackAndReschedule();
        }
    }

    @Override
    public int onUpdate(int type) {
        if (type == Level.BLOCK_UPDATE_SCHEDULED && isStoodOn()) {
            crackAndReschedule();
            return type;
        }
        return 0;
    }

    private void crackAndReschedule() {
        // yeah, vanilla Bedrock really ties this to mob griefing, even for players
        if (!this.getLevel().getGameRules().getBoolean(GameRule.MOB_GRIEFING)) {
            return;
        }
        if (crack()) {
            if(!this.getLevel().isUpdateScheduled(this, this)) {
                this.getLevel().scheduleUpdate(this, CRACK_INTERVAL);
            }
        }
    }

    /**
     * Adds one crack, breaking the block when it can't take any more.
     *
     * @return whether the block is still there
     */
    private boolean crack() {
        if (!isPrimaryStepBlock() || addCrack(this)) {
            return true;
        }
        // a whole sheet can be one crack away from breaking, so walk it with a queue instead of recursing
        Deque<Block> broken = new ArrayDeque<>();
        broken.add(this);
        while (!broken.isEmpty()) {
            Block center = broken.poll();
            for (BlockFace face : BlockFace.values()) {
                if (center.getSide(face) instanceof BlockBrittleIce neighbour && !addCrack(neighbour)) {
                    broken.add(neighbour);
                }
            }
        }
        return false;
    }

    private boolean isPrimaryStepBlock() {
        double topY = this.getMaxY();
        var bounds = new SimpleAxisAlignedBB(this.getMinX(), topY, this.getMinZ(), this.getMaxX(), topY + AxisAlignedBB.collisionEpsilon(topY), this.getMaxZ());
        for (Entity entity : this.getLevel().getCollidingEntities(bounds)) {
            var blocks = entity.getTickCachedStepOnBlocks();
            if (!blocks.isEmpty() && this.equals(blocks.getFirst())) {
                return true;
            }
        }
        return false;
    }

    private static boolean addCrack(BlockBrittleIce ice) {
        Level level = ice.getLevel();
        if (ice.getAge() >= AGE_4.getMax()) {
            level.addSound(ice, Sound.BLOCK_BRITTLE_ICE_BREAK);
            level.useBreakOn(ice);
            return false;
        }
        ice.setAge(ice.getAge() + 1);
        level.addSound(ice, Sound.BLOCK_BRITTLE_ICE_CRACK);
        level.setBlock(ice, ice, true, false);
        return true;
    }

    private boolean isStoodOn() {
        // a quarter block of headroom, so someone standing on a carpet or snow layer still counts
        var above = new SimpleAxisAlignedBB(this.x, this.y + 1, this.z, this.x + 1, this.y + 1.25, this.z + 1);
        for (Entity entity : this.getLevel().getNearbyEntities(above)) {
            if (entity.isOnGround() && canCrack(entity)) {
                return true;
            }
        }
        return false;
    }

    private static boolean canCrack(Entity entity) {
        if (entity instanceof Player player && player.isSpectator()) {
            return false;
        }
        return entity instanceof EntityLiving && !(entity instanceof EntityStray) && !(entity instanceof EntityFrostbite);
    }
}
