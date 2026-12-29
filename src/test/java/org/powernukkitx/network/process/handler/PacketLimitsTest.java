package org.powernukkitx.network.process.handler;

import io.netty.buffer.Unpooled;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.data.PlayerActionType;
import org.cloudburstmc.protocol.bedrock.data.PlayerBlockActionData;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequest;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ItemStackRequestAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.MineBlockAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackNetResult;
import org.cloudburstmc.protocol.bedrock.data.payload.chunk.SubChunkPacketData;
import org.cloudburstmc.protocol.bedrock.data.payload.common.DimensionType;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientCacheBlobStatusPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientCacheMissResponsePacket;
import org.cloudburstmc.protocol.bedrock.packet.ItemStackResponsePacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkRequestPacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.powernukkitx.Player;
import org.powernukkitx.PlayerFixture;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.Server;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.PlayerChunkManager;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.powernukkitx.network.process.SessionState;
import org.powernukkitx.network.process.cache.ClientBlobCacheManager;
import org.powernukkitx.scheduler.ServerScheduler;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/** The first request over each packet limit still has to be answered completely. */
class PacketLimitsTest {

    private PlayerSessionHolder holder;
    private BedrockServerSession session;
    private Player player;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        session = mock(BedrockServerSession.class);
        player = mock(Player.class);
        holder = mock(PlayerSessionHolder.class);
        doReturn(session).when(holder).getSession();
        doReturn(player).when(holder).getPlayer();
        doReturn(SessionState.CHUNKS).when(holder).getState();
        doReturn(true).when(player).isConnected();
    }

    @Test
    void everyAdvertisedBlobOverOneResponseIsSentAndTheTransferDrains() {
        ClientBlobCacheManager.setEnabled(session, true);
        try {
            ClientCacheBlobStatusPacket status = new ClientCacheBlobStatusPacket();
            try (ClientBlobCacheManager.TransferBuilder transfer = ClientBlobCacheManager.tryStartTransfer(session)) {
                for (int i = 0; i < 129; i++) {
                    status.getMissingIds().add(transfer.remember(Unpooled.copyInt(i)));
                }
            }
            assertEquals(1, ClientBlobCacheManager.getActiveTransferCount(session));

            new ClientCacheBlobStatusHandler().handle(status, holder, ServerMockFixture.server);

            Set<Long> delivered = new HashSet<>();
            for (BedrockPacket packet : sentImmediatelyBySession()) {
                ClientCacheMissResponsePacket response = (ClientCacheMissResponsePacket) packet;
                assertTrue(response.getMissingBlobs().size() <= 128);
                delivered.addAll(response.getMissingBlobs().keySet());
            }
            assertEquals(new HashSet<>(status.getMissingIds()), delivered);
            assertEquals(0, ClientBlobCacheManager.getActiveTransferCount(session));
        } finally {
            ClientBlobCacheManager.removeSession(session);
        }
    }

    private List<BedrockPacket> sentImmediatelyBySession() {
        ArgumentCaptor<BedrockPacket> sent = ArgumentCaptor.forClass(BedrockPacket.class);
        verify(session, atLeastOnce()).sendPacketImmediately(sent.capture());
        return sent.getAllValues();
    }

    private void startSubChunkRequest(ServerScheduler scheduler, int offsets) {
        Level level = ServerMockFixture.level;
        PlayerChunkManager chunkManager = mock(PlayerChunkManager.class);
        doReturn(true).when(chunkManager).isSentChunk(anyLong());
        doReturn(chunkManager).when(player).getPlayerChunkManager();
        doReturn(level).when(player).getLevel();
        doReturn(session).when(player).getSession();
        Server server = mock(Server.class);
        doReturn(scheduler).when(server).getScheduler();

        SubChunkRequestPacket request = new SubChunkRequestPacket();
        request.setDimensionType(DimensionType.from(level.getDimension()));
        request.setCenterPos(Vector3i.from(0, 0, 0));
        List<Vector3i> positions = new ArrayList<>();
        for (int i = 0; i < offsets; i++) {
            positions.add(Vector3i.from(i % 8, i / 64 - 4, i / 8 % 8));
        }
        positions.add(positions.getFirst());
        request.setSubChunkPosOffsetList(positions);
        new SubChunkRequestHandler().handle(request, holder, server);
    }

    private List<SubChunkPacketData> sentSubChunks() {
        ArgumentCaptor<BedrockPacket> sent = ArgumentCaptor.forClass(BedrockPacket.class);
        verify(player, atLeastOnce()).sendPacketImmediately(sent.capture());
        List<SubChunkPacketData> data = new ArrayList<>();
        for (BedrockPacket packet : sent.getAllValues()) {
            data.addAll(((SubChunkPacket) packet).getSubChunkData());
        }
        return data;
    }

    @Test
    void everySubChunkOverOneBatchIsAnswered() {
        ServerScheduler scheduler = new ServerScheduler();
        startSubChunkRequest(scheduler, 1025);
        assertEquals(1024, sentSubChunks().size());

        scheduler.mainThreadHeartbeat(1);

        List<SubChunkPacketData> answers = sentSubChunks();
        Set<Vector3i> answered = new HashSet<>();
        for (SubChunkPacketData answer : answers) {
            answered.add(answer.getSubChunkPosOffset());
        }
        assertEquals(1025, answers.size());
        assertEquals(1025, answered.size());
    }

    @Test
    void remainingSubChunksAreDroppedOnceThePlayerLeftTheLevel() {
        ServerScheduler scheduler = new ServerScheduler();
        startSubChunkRequest(scheduler, 1025);
        doReturn(mock(Level.class)).when(player).getLevel();

        scheduler.mainThreadHeartbeat(1);

        assertEquals(1024, sentSubChunks().size());
    }

    private ItemStackNetResult resultWithTooManyBlockActions(ItemStackRequestAction... actions) throws Exception {
        PlayerAuthInputPacket packet = new PlayerAuthInputPacket();
        for (int i = 0; i < 65; i++) {
            PlayerBlockActionData action = new PlayerBlockActionData();
            action.setPlayerActionType(PlayerActionType.START_DESTROY_BLOCK);
            action.setBlockPosition(Vector3i.ZERO);
            packet.getPlayerBlockActions().add(action);
        }
        packet.setItemStackRequest(new ItemStackRequest(7, actions, new String[0]));
        Player player = spy(PlayerFixture.get());
        player.spawned = true;
        player.setHealthCurrent(20);
        doReturn(new PlayerHandle(player)).when(holder).getPlayerHandle();

        Method method = PlayerAuthInputHandler.class.getDeclaredMethod("handleBlockActionsAndItemStackRequest",
                PlayerAuthInputPacket.class, PlayerSessionHolder.class, Server.class, Player.class);
        method.setAccessible(true);
        method.invoke(null, packet, holder, ServerMockFixture.server, player);

        verify(player, never()).setLastBlockAction(any());
        ArgumentCaptor<ItemStackResponsePacket> sent = ArgumentCaptor.forClass(ItemStackResponsePacket.class);
        verify(player).sendPacket(sent.capture());
        assertEquals(1, sent.getValue().getResponses().size());
        assertEquals(7, sent.getValue().getResponses().getFirst().getClientRequestId().getID());
        return sent.getValue().getResponses().getFirst().getResult();
    }

    @Test
    void stackRequestNextToTooManyBlockActionsIsStillHandled() throws Exception {
        assertEquals(ItemStackNetResult.SUCCESS, resultWithTooManyBlockActions());
    }

    @Test
    void stackRequestOfASkippedBlockActionIsRejected() throws Exception {
        assertEquals(ItemStackNetResult.ERROR, resultWithTooManyBlockActions(new MineBlockAction(0, 0, 0)));
    }
}
