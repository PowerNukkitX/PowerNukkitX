package org.powernukkitx;

import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockBed;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.BlockLiquid;
import org.powernukkitx.entity.effect.Effect;
import org.powernukkitx.entity.effect.EffectType;
import org.powernukkitx.level.Location;
import org.powernukkitx.math.BlockFace;

import java.util.Set;

final class ServerMovementValidator {

    private static final double BASE_HORIZONTAL_PER_TICK = 0.75;
    private static final double DEFAULT_MOVEMENT_SPEED = 0.1;
    private static final double ICE_MULTIPLIER = 2.6;
    private static final double BASE_JUMP_HEIGHT = 1.35;
    private static final double JUMP_BOOST_HEIGHT_PER_LEVEL = 0.75;
    private static final int MAX_CATCH_UP_TICKS = 10;
    private static final int SERVER_MOTION_GRACE_TICKS = 40;
    private static final int SURFACE_GRACE_TICKS = 20;

    private static final Set<String> ICE = Set.of(BlockID.ICE, BlockID.PACKED_ICE, BlockID.BLUE_ICE, BlockID.FROSTED_ICE);
    private static final Set<String> LIFTING = Set.of(BlockID.SLIME, BlockID.BUBBLE_COLUMN, BlockID.HONEY_BLOCK, BlockID.SCAFFOLDING, BlockID.POWDER_SNOW);

    private final Player player;
    private int lastCheckTick = -1;
    private int lastServerMotionTick = Integer.MIN_VALUE / 2;
    private int lastLiftingTick = Integer.MIN_VALUE / 2;
    private int lastIceTick = Integer.MIN_VALUE / 2;
    private int lastFreeMoveTick = Integer.MIN_VALUE / 2;
    private double groundY = Double.NaN;

    ServerMovementValidator(Player player) {
        this.player = player;
    }

    void onServerMotion() {
        this.lastServerMotionTick = tick();
    }

    boolean isValid(Location to) {
        int now = tick();
        int elapsed = this.lastCheckTick < 0 ? 1 : Math.max(1, Math.min(now - this.lastCheckTick, MAX_CATCH_UP_TICKS));
        this.lastCheckTick = now;

        scanSurroundings(now);

        if (Double.isNaN(this.groundY) || this.player.isOnGround()) {
            this.groundY = this.player.y;
        }

        if (isExempt(now)) {
            this.groundY = Math.min(this.player.y, to.y);
            return true;
        }

        double dx = to.x - this.player.x;
        double dz = to.z - this.player.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal > maxHorizontalPerTick(now) * elapsed) {
            return false;
        }

        if (to.y > this.player.y && !this.player.isOnGround() && now - this.lastLiftingTick > SURFACE_GRACE_TICKS) {
            return to.y - this.groundY <= maxJumpHeight();
        }
        return true;
    }

    private boolean isExempt(int now) {
        Player p = this.player;
        if (p.isCreative() || p.isSpectator() || p.getAllowFlight()
                || p.getAdventureSettings().get(AdventureSettings.Type.FLYING)
                || p.isGliding() || p.isSpinAttacking() || p.getRiding() != null
                || p.isInTeleportGrace() || p.hasEffect(EffectType.LEVITATION)) {
            this.lastFreeMoveTick = now;
            return true;
        }
        return now - this.lastServerMotionTick <= SERVER_MOTION_GRACE_TICKS
                || now - this.lastFreeMoveTick <= SERVER_MOTION_GRACE_TICKS;
    }

    private void scanSurroundings(int now) {
        Block below = this.player.getLevelBlock().getSide(BlockFace.DOWN);
        if (ICE.contains(below.getId())) {
            this.lastIceTick = now;
        }
        if (LIFTING.contains(below.getId()) || below instanceof BlockBed) {
            this.lastLiftingTick = now;
        }
        for (Block block : this.player.getBlocksAround()) {
            if (block.canBeClimbed() || block instanceof BlockLiquid || LIFTING.contains(block.getId())) {
                this.lastLiftingTick = now;
                this.groundY = this.player.y;
                return;
            }
        }
    }

    private double maxHorizontalPerTick(int now) {
        double speedFactor = Math.max(1.0, this.player.getMovementSpeed() / DEFAULT_MOVEMENT_SPEED);
        double max = BASE_HORIZONTAL_PER_TICK * speedFactor;
        if (now - this.lastIceTick <= SURFACE_GRACE_TICKS) {
            max *= ICE_MULTIPLIER;
        }
        return max;
    }

    private double maxJumpHeight() {
        Effect jumpBoost = this.player.getEffect(EffectType.JUMP_BOOST);
        int levels = jumpBoost == null ? 0 : jumpBoost.getAmplifier() + 1;
        return BASE_JUMP_HEIGHT + levels * JUMP_BOOST_HEIGHT_PER_LEVEL;
    }

    private int tick() {
        return this.player.getServer().getTick();
    }
}
