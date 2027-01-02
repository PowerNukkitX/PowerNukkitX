package org.powernukkitx.network.process.handler;

import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.payload.command.CommandBlockMode;
import org.cloudburstmc.protocol.bedrock.data.payload.command.BlockCommandData;
import org.cloudburstmc.protocol.bedrock.packet.CommandBlockUpdatePacket;
import org.cloudburstmc.protocol.bedrock.packet.StructureBlockUpdatePacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.Player;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.blockentity.BlockEntityCommandBlock;
import org.powernukkitx.blockentity.BlockEntityStructureBlock;
import org.powernukkitx.inventory.StructBlockInventory;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.BlockVector3;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.network.process.PlayerSessionHolder;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class BlockEditorUpdateHandlerTest {

    private Player player;
    private PlayerSessionHolder holder;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        player = mock(Player.class);
        player.spawned = true;
        player.level = mock(Level.class);
        doReturn(ServerMockFixture.server).when(player).getServer();
        doReturn(true).when(player).isAlive();
        doReturn(true).when(player).isOp();
        doReturn(true).when(player).isCreative();
        holder = mock(PlayerSessionHolder.class);
        doReturn(new PlayerHandle(player)).when(holder).getPlayerHandle();
    }

    private BlockEntityCommandBlock updateCommandBlock(int tickDelay) {
        BlockEntityCommandBlock commandBlock = mock(BlockEntityCommandBlock.class);
        doReturn(Block.get(BlockID.COMMAND_BLOCK)).when(commandBlock).getLevelBlock();
        doReturn(commandBlock).when(player.level).getBlockEntity(any(Vector3.class));
        doReturn(true).when(player).canInteract(any());
        BlockCommandData target = new BlockCommandData();
        target.setBlockPosition(Vector3i.from(1, 64, 1));
        target.setCommandBlockMode(CommandBlockMode.REPEATING);
        CommandBlockUpdatePacket packet = new CommandBlockUpdatePacket();
        packet.setTarget(target);
        packet.setCommand("say hi");
        packet.setTickDelay(tickDelay);
        new CommandBlockUpdateHandler().handle(packet, holder, ServerMockFixture.server);
        return commandBlock;
    }

    @Test
    void unsupportedDelayLeavesTheCommandBlockUntouched() {
        BlockEntityCommandBlock commandBlock = updateCommandBlock(1_000_001);

        verify(commandBlock, never()).setTickDelay(anyInt());
        verify(commandBlock, never()).setCommand(any());
        verify(commandBlock, never()).scheduleUpdate();
        verify(player.level, never()).setBlock(any(), any(), anyBoolean());
    }

    @Test
    void largestSupportedDelayIsKept() {
        verify(updateCommandBlock(1_000_000)).setTickDelay(1_000_000);
    }

    @Test
    void outOfReachStructureUpdateStillClosesItsEditor() {
        BlockEntityStructureBlock structureBlock = mock(BlockEntityStructureBlock.class);
        doReturn(new BlockVector3(1, 64, 1)).when(structureBlock).asBlockVector3();
        StructBlockInventory editor = new StructBlockInventory(structureBlock);
        doReturn(Optional.of(editor)).when(player).getTopWindow();
        StructureBlockUpdatePacket packet = new StructureBlockUpdatePacket();

        packet.setBlockPosition(Vector3i.from(2, 64, 1));
        new StructureBlockUpdateHandler().handle(packet, holder, ServerMockFixture.server);
        verify(player, never()).finishEditorWindow(any());

        packet.setBlockPosition(Vector3i.from(1, 64, 1));
        new StructureBlockUpdateHandler().handle(packet, holder, ServerMockFixture.server);
        verify(player).finishEditorWindow(editor);
        verify(structureBlock, never()).updateSetting(any(), any());
    }
}
