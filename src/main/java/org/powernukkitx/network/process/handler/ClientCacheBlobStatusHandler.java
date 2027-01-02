package org.powernukkitx.network.process.handler;

import org.powernukkitx.Server;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.powernukkitx.network.process.cache.ClientBlobCacheManager;

import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.packet.ClientCacheBlobStatusPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientCacheMissResponsePacket;

import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import lombok.extern.slf4j.Slf4j;

/**
 * Handles client responses to advertised blob-cache entries.
 *
 * @author Curse
 */
@Slf4j
public class ClientCacheBlobStatusHandler implements PacketHandler<ClientCacheBlobStatusPacket> {

    /**
     * Blobs sent in one response, so a status packet with the protocol maximum of 1536 misses is answered
     * with several packets of a reasonable size.
     */
    private static final int MAX_BLOBS_PER_RESPONSE = 128;

    /**
     * Upper bound on the blobs re-sent for one status packet that are not waiting for an acknowledgement.
     * Without it a client that keeps reporting the same IDs makes the server resend the same subchunk
     * payloads indefinitely. Every blob the server advertised is always sent.
     */
    private static final int MAX_REPEATED_BLOBS_PER_PACKET = 128;

    @Override
    public void handle(ClientCacheBlobStatusPacket packet, PlayerSessionHolder holder, Server server) {
        final BedrockServerSession session = holder.getSession();
        if (!ClientBlobCacheManager.isEnabled(session)) return;

        for (int i = 0; i < packet.getFoundIds().size(); i++) {
            ClientBlobCacheManager.acknowledge(session, packet.getFoundIds().getLong(i));
        }

        ClientCacheMissResponsePacket response = new ClientCacheMissResponsePacket();
        final LongOpenHashSet handledIds = new LongOpenHashSet();
        int repeated = 0;
        for (int i = 0; i < packet.getMissingIds().size(); i++) {
            final long id = packet.getMissingIds().getLong(i);
            if (!handledIds.add(id)) {
                continue;
            }
            if (!ClientBlobCacheManager.isPending(session, id) && ++repeated > MAX_REPEATED_BLOBS_PER_PACKET) {
                continue;
            }

            final byte[] blob = ClientBlobCacheManager.get(session, id);
            if (blob == null) {
                ClientBlobCacheManager.acknowledge(session, id);
                log.debug("Client requested unknown cache blob {}", Long.toUnsignedString(id));
                continue;
            }

            if (response.getMissingBlobs().size() == MAX_BLOBS_PER_RESPONSE) {
                send(session, response);
                response = new ClientCacheMissResponsePacket();
            }
            response.getMissingBlobs().put(id, Unpooled.wrappedBuffer(blob));
        }

        send(session, response);
    }

    private static void send(BedrockServerSession session, ClientCacheMissResponsePacket response) {
        final long[] ids = response.getMissingBlobs().keySet().toLongArray();
        session.sendPacketImmediately(response);
        for (long id : ids) {
            ClientBlobCacheManager.acknowledge(session, id);
        }
    }

    @Override
    public boolean runsOnNetworkThread() {
        return true;
    }
}
