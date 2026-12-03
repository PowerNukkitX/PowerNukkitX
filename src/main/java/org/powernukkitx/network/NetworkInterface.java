package org.powernukkitx.network;

import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.network.process.NetworkState;
import org.powernukkitx.network.security.BotnetDetector;
import org.cloudburstmc.protocol.bedrock.BedrockPong;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import oshi.hardware.NetworkIF;
import org.jetbrains.annotations.Nullable;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;

/**
 * Interfaces for network classes
 *
 * @see org.powernukkitx.event.network.NetworkRegisterEvent
 * @since 20/02/2026
 */
public interface NetworkInterface {

    NetworkState getState();

    void setState(NetworkState state);

    void shutdown();

    /**
     * @return bytes per second sent by the host's network interfaces, averaged between the last two
     * {@link #resetStatistics()} samples, or {@code 0} until two samples exist. Covers the whole machine,
     * not only this server's traffic. Safe to call from any thread.
     */
    double getUpload();

    /**
     * @return bytes per second received by the host's network interfaces, with the same sampling as
     * {@link #getUpload()}
     */
    double getDownload();

    /**
     * Takes a new sample of the host's network counters for {@link #getUpload()} and {@link #getDownload()}.
     * This is slow, so the watchdog calls it periodically off the main thread.
     */
    void resetStatistics();

    void process();

    void processInterfaces();

    Server getServer();

    @Nullable
    List<NetworkIF> getHardWareNetworkInterfaces();

    BedrockServerSession getSession(InetSocketAddress address);

    void replaceSessionAddress(InetSocketAddress oldAddress, InetSocketAddress newAddress, BedrockServerSession newSession);

    void onSessionDisconnect(InetSocketAddress address);

    int getNetworkLatency(Player player);

    /**
     * Returns transport-specific outbound pressure for a player.
     *
     * @param player player whose connection is sampled
     * @return current network pressure
     */
    NetworkPressure getNetworkPressure(Player player);

    /**
     * Transport-neutral outbound network pressure.
     */
    enum NetworkPressure {
        UNKNOWN,
        UNRESTRICTED,
        LOW,
        MEDIUM,
        HIGH
    }

    void blockAddress(InetAddress address);

    void blockAddress(InetAddress address, int timeout);

    void unblockAddress(InetAddress address);

    boolean isAddressBlocked(InetSocketAddress address);

    BedrockPong getPong();

    void updatePong(BedrockPong pong);

    BotnetDetector getBotnetDetector();
}
