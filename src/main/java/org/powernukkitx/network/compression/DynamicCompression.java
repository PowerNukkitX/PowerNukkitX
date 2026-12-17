package org.powernukkitx.network.compression;

import io.netty.channel.Channel;
import io.netty.util.concurrent.ScheduledFuture;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannel;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.BatchCompression;

import java.util.concurrent.TimeUnit;

/**
 * Retunes a session's compression level from its ping. Low ping spends less CPU per batch,
 * high ping trades CPU for smaller batches. Runs on the channel's event loop, the same thread
 * that encodes, so the level never changes under a running encode.
 *
 * @author xRookieFight
 * @since 17/12/2026
 */
@UtilityClass
public class DynamicCompression {

    private final long INTERVAL_SECONDS = 5;
    private final long LOW_PING = 50;
    private final long HIGH_PING = 300;
    private final int MIN_LEVEL = 1;
    private final int MAX_LEVEL = 9;

    /**
     * Starts retuning {@code compression} until the channel closes. The compression must belong
     * to this channel alone, a shared instance would be retuned for every session using it.
     */
    public void attach(Channel channel, BatchCompression compression) {
        ScheduledFuture<?> task = channel.eventLoop().scheduleAtFixedRate(
                () -> update(channel, compression), INTERVAL_SECONDS, INTERVAL_SECONDS, TimeUnit.SECONDS
        );
        channel.closeFuture().addListener(future -> task.cancel(false));
    }

    /**
     * Maps a ping in milliseconds linearly onto {@code [MIN_LEVEL, MAX_LEVEL]}.
     */
    public int levelFor(long ping) {
        if (ping <= LOW_PING) {
            return MIN_LEVEL;
        }
        if (ping >= HIGH_PING) {
            return MAX_LEVEL;
        }
        return MIN_LEVEL + (int) ((ping - LOW_PING) * (MAX_LEVEL - MIN_LEVEL) / (HIGH_PING - LOW_PING));
    }

    private void update(Channel channel, BatchCompression compression) {
        if (!(channel instanceof NetherNetChannel netherNet)) {
            return;
        }
        long ping = netherNet.getPing();
        // -1 means no sample yet, keep whatever level is set
        if (ping < 0) {
            return;
        }
        compression.setLevel(levelFor(ping));
    }
}
