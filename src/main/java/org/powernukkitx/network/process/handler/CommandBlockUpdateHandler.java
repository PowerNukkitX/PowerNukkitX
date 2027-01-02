package org.powernukkitx.network.process.handler;

import org.powernukkitx.PlayerHandle;
import org.powernukkitx.Server;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.blockentity.BlockEntityCommandBlock;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.payload.command.BlockCommandData;
import org.cloudburstmc.protocol.bedrock.data.payload.command.CommandBlockMode;
import org.cloudburstmc.protocol.bedrock.data.payload.command.CommandBlockUpdateTargetType;
import org.cloudburstmc.protocol.bedrock.packet.CommandBlockUpdatePacket;

/**
 * @author Kaooot
 */
@Slf4j
public class CommandBlockUpdateHandler implements PacketHandler<CommandBlockUpdatePacket> {

    @Override
    public void handle(CommandBlockUpdatePacket packet, PlayerSessionHolder holder, Server server) {
        final PlayerHandle playerHandle = holder.getPlayerHandle();
        if (playerHandle == null || playerHandle.player == null) {
            log.debug("Command block update from {} before the player was created", holder.getSession().getSocketAddress());
            return;
        }
        if (!playerHandle.player.spawned || !playerHandle.player.isAlive()) {
            log.debug("Player {} tried to update a command block while not spawned or dead", playerHandle.getUsername());
            return;
        }
        if (playerHandle.player.isOp() && playerHandle.player.isCreative()) {
            if (packet.getTarget().getType().equals(CommandBlockUpdateTargetType.BLOCK)) {
                final BlockCommandData blockCommandData = (BlockCommandData) packet.getTarget();
                Vector3 cmdBlockPos = new Vector3(blockCommandData.getBlockPosition().getX(), blockCommandData.getBlockPosition().getY(), blockCommandData.getBlockPosition().getZ());
                if (!playerHandle.player.canInteract(cmdBlockPos.add(0.5, 0.5, 0.5))) {
                    return;
                }
                BlockEntity blockEntity = playerHandle.player.level.getBlockEntity(cmdBlockPos);
                if (blockEntity instanceof BlockEntityCommandBlock commandBlock) {
                    String cmd = packet.getCommand();
                    if (cmd != null && cmd.length() > 32768) {
                        log.debug("Player {} sent an oversized command block command", playerHandle.getUsername());
                        return;
                    }
                    int tickDelay = packet.getTickDelay();
                    if (tickDelay < 0 || tickDelay > 1_000_000) {
                        log.debug("Player {} sent an unsupported command block delay ({})", playerHandle.getUsername(), tickDelay);
                        return;
                    }
                    Block cmdBlock = commandBlock.getLevelBlock();

                    //change commandblock type
                    switch (blockCommandData.getCommandBlockMode()) {
                        case REPEATING:
                            if (cmdBlock.getId() != BlockID.REPEATING_COMMAND_BLOCK) {
                                cmdBlock = Block.get(BlockID.REPEATING_COMMAND_BLOCK).setPropertyValues(cmdBlock.getPropertyValues());
                                commandBlock.scheduleUpdate();
                            }
                            break;
                        case CHAIN:
                            if (cmdBlock.getId() != BlockID.CHAIN_COMMAND_BLOCK) {
                                cmdBlock = Block.get(BlockID.CHAIN_COMMAND_BLOCK).setPropertyValues(cmdBlock.getPropertyValues());
                            }
                            break;
                        case NORMAL:
                        default:
                            if (cmdBlock.getId() != BlockID.COMMAND_BLOCK) {
                                cmdBlock = Block.get(BlockID.COMMAND_BLOCK).setPropertyValues(cmdBlock.getPropertyValues());
                            }
                            break;
                    }

                    boolean conditional = blockCommandData.isConditional();
                    cmdBlock.setPropertyValue(CommonBlockProperties.CONDITIONAL_BIT, conditional);

                    String name = packet.getName();
                    if (name != null && name.length() > 64) {
                        name = name.substring(0, 64);
                    }
                    commandBlock.setCommand(cmd);
                    commandBlock.setName(name);
                    commandBlock.setTrackOutput(packet.isTrackOutput());
                    commandBlock.setConditional(conditional);
                    commandBlock.setTickDelay(tickDelay);
                    commandBlock.setExecutingOnFirstTick(packet.isExecuteOnFirstTick());

                    //redstone mode / auto
                    boolean isRedstoneMode = blockCommandData.isRedstoneMode();
                    commandBlock.setAuto(!isRedstoneMode);
                    if (!isRedstoneMode && blockCommandData.getCommandBlockMode().equals(CommandBlockMode.NORMAL)) {
                        commandBlock.trigger();
                    }
                    commandBlock.getLevelBlockAround().forEach(b -> b.onUpdate(Level.BLOCK_UPDATE_REDSTONE));//update redstone
                    playerHandle.player.level.setBlock(commandBlock, cmdBlock, true);
                }
            }
        }
    }
}