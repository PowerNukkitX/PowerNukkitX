package org.powernukkitx.network;

import com.google.common.base.Strings;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelConfig;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannelFactory;
import org.cloudburstmc.netty.channel.nethernet.config.NetherChannelOption;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetHTTPServerSignaling;
import org.cloudburstmc.netty.channel.nethernet.signaling.IceServerInfo;
import org.cloudburstmc.netty.channel.nethernet.signaling.JoinRefusal;
import org.cloudburstmc.netty.channel.nethernet.signaling.PongData;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetSignaling;
import org.cloudburstmc.netty.util.nethernet.IpRangeSet;
import org.cloudburstmc.netty.util.nethernet.NetherNetLogging;
import org.cloudburstmc.netty.util.nethernet.OperatorIdentity;
import org.cloudburstmc.netty.util.nethernet.TokenTrust;
import org.cloudburstmc.netty.util.nethernet.TrustedProxies;
import org.cloudburstmc.protocol.bedrock.BedrockPong;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.batch.BedrockBatchEncoder;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.config.category.NetworkSettings;
import org.powernukkitx.config.category.network.NetherNetSettings;
import org.powernukkitx.event.server.ServerBotnetAttackEvent;
import org.powernukkitx.network.nethernet.GameOutcomeReporter;
import org.powernukkitx.network.nethernet.NetherNetProvider;
import org.powernukkitx.network.nethernet.NetherNetServerInitializer;
import org.powernukkitx.network.nethernet.SignalingService;
import org.powernukkitx.network.nethernet.ServerIdentityProvider;
import org.powernukkitx.network.process.BadPacketHandler;
import org.powernukkitx.network.process.NetworkPacketHandler;
import org.powernukkitx.network.process.NetworkState;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.powernukkitx.network.query.codec.QueryPacketCodec;
import org.powernukkitx.network.query.handler.QueryPacketHandler;
import org.powernukkitx.network.security.BotnetDetector;
import org.powernukkitx.plugin.InternalPlugin;
import org.powernukkitx.utils.Utils;
import oshi.SystemInfo;
import oshi.hardware.NetworkIF;
import tel.schich.libdatachannel.LibDataChannelArchDetect;

import java.net.URI;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToLongFunction;

/**
 * @author MagicDroidX (Nukkit Project)
 */
@Slf4j
public class Network implements NetworkInterface, SignalingService {
    private static final int GAME_TYPE_SURVIVAL = 0;
    private static final int GAME_TYPE_CREATIVE = 1;
    private static final int GAME_TYPE_ADVENTURE = 2;

    private final Server server;
    /**
     * The two latest samples of the host's network counters. Taken on the watchdog thread and read on
     * others, so both samples are published together and a reader never pairs ones from different refreshes.
     */
    private volatile NetWorkStatisticWindow netWorkStatistics = NetWorkStatisticWindow.EMPTY;
    private final AtomicReference<List<NetworkIF>> hardWareNetworkInterfaces = new AtomicReference<>(null);
    private final Map<InetSocketAddress, BedrockServerSession> sessionMap = new ConcurrentHashMap<>();
    private final Map<InetAddress, LocalDateTime> blockIpMap = new ConcurrentHashMap<>();
    private final EventLoopGroup eventLoopGroup;
    private final @Nullable NetherNetHTTPServerSignaling signaling;
    private final @Nullable Channel channel;
    private final @Nullable Channel queryChannel;
    private final @Nullable NetherNetProvider provider;
    private final ChannelHandler sessionInitializer;
    @Getter(onMethod_ = {@Override})
    private final BotnetDetector botnetDetector;
    private BedrockPong pong;
    @Getter
    @Setter
    private NetworkState state = NetworkState.STARTING;

    public Network(Server server) {
        this(server, Utils.backgroundPoolThreads(server.isLevelThreadMode()), new ThreadFactoryBuilder().setNameFormat("Netty Server IO #%d").build());
    }

    @SuppressWarnings("deprecation")
    public Network(Server server, int nettyThreadNumber, ThreadFactory threadFactory) {
        this.server = server;
        var bns = server.getSettings().networkSettings().botnetSettings();
        this.botnetDetector = bns.detectionEnabled()
            ? new BotnetDetector(bns.suspiciousThreshold(), bns.minSuspiciousIps(), bns.minScore())
            : null;
        server.getScheduler().scheduleTask(InternalPlugin.INSTANCE, () -> {
            List<NetworkIF> tmpIfs = null;
            try {
                tmpIfs = new SystemInfo().getHardware().getNetworkIFs();
            } catch (Throwable t) {
                log.warn(Server.getInstance().getLanguage().get("nukkit.start.hardwareMonitorDisabled"));
            }
            hardWareNetworkInterfaces.set(tmpIfs);
        }, true);

        final NetworkSettings net = server.getSettings().networkSettings();
        final BedrockCodec codec = NetworkConstants.CODEC;
        final InetSocketAddress bindAddress = new InetSocketAddress(
            Strings.isNullOrEmpty(this.server.getIp()) ? "0.0.0.0" : this.server.getIp(), this.server.getPort());

        this.pong = new BedrockPong()
            .edition("MCPE")
            .motd(server.getMotd())
            .subMotd(server.getSubMotd())
            .playerCount(server.getOnlinePlayers().size())
            .maximumPlayerCount(server.getMaxPlayers())
            .serverId(UUID.randomUUID().getMostSignificantBits())
            .gameType(Server.getGamemodeString(server.getDefaultGamemode(), true))
            .nintendoLimited(false)
            .protocolVersion(codec.getProtocolVersion())
            .version(codec.getMinecraftVersion())
            .ipv4Port(server.getPort())
            .ipv6Port(server.getPort());

        // Signalling binds NIO channels of its own, so the group has to be NIO. Nothing hot runs on
        // it: the media is carried by the native ICE and DTLS stack on its own threads.
        this.eventLoopGroup = new NioEventLoopGroup(nettyThreadNumber, threadFactory);

        final NetherNetSettings settings = net.netherNetSettings();

        this.initNative(settings);

        final NetherNetSettings.SignalingMode mode = settings.resolvedSignalingMode();
        final boolean queryEnabled = server.getSettings().networkSettings().enableQuery();
        final int icePort = this.icePort(bindAddress, settings);
        // Query keeps the UDP side of the listener port, so ICE can only have it when query is off
        final boolean iceOnListenerPort = icePort <= 0 && !queryEnabled;
        if (mode.binds() && icePort <= 0 && !iceOnListenerPort) {
            log.debug("Query holds udp/{}, so NetherNet media falls back to an ephemeral port per peer. "
                + "Set network-settings.nethernet.udpPort to give it a fixed one", bindAddress.getPort());
        }

        this.sessionInitializer = this.netherNetInitializer(null);

        if (mode.binds()) {
            this.signaling = this.buildSignaling(settings, bindAddress, icePort, iceOnListenerPort, mode.builtin());

            final InetSocketAddress signalingAddress = settings.signalingPort() > 0
                ? new InetSocketAddress(bindAddress.getAddress(), settings.signalingPort())
                : bindAddress;

            final List<URI> iceServers = iceServers(settings);
            final ServerBootstrap bootstrap = new ServerBootstrap()
                .group(this.eventLoopGroup)
                .channelFactory(NetherNetChannelFactory.server(this.signaling))
                .option(NetherChannelOption.NETHER_SERVER_RTC_HANDSHAKE_TIMEOUT_SECONDS, settings.handshakeTimeout())
                .handler(new ChannelInitializer<>() {
                    @Override
                    protected void initChannel(Channel channel) {
                        if (iceServers.isEmpty()) {
                            return;
                        }
                        // Runs before the first connection, so every peer gathers through them
                        ChannelConfig options = channel.config();
                        options.setOption(NetherChannelOption.NETHER_PEER_CONNECTION_CONFIG,
                            options.getOption(NetherChannelOption.NETHER_PEER_CONNECTION_CONFIG)
                                .withIceServers(iceServers));
                    }
                })
                .childHandler(this.sessionInitializer);
            if (icePort > 0) {
                // The channel pins ICE here and hands it to signalling, which STUN discovery needs
                bootstrap.option(NetherChannelOption.NETHER_SERVER_ICE_ADDRESS,
                    new InetSocketAddress(bindAddress.getAddress(), icePort));
            }
            this.channel = bootstrap
                .bind(signalingAddress)
                .syncUninterruptibly()
                .channel();

            if (mode.builtin()) {
                log.debug("NetherNet signalling listening on tcp/{}{}", signalingAddress.getPort(),
                    icePort > 0 ? ", with WebRTC on udp/" + icePort : "");
            } else {
                log.debug("NetherNet is bound but serves no endpoint, offers must arrive through the signalling API");
            }
        } else {
            this.signaling = null;
            this.channel = null;
        }

        this.provider = mode.nxs()
            ? this.startProvider(settings, bindAddress, this.providerPort(bindAddress, settings, icePort, queryEnabled))
            : null;

        this.queryChannel = this.bindQuery(bindAddress);
    }

    /**
     * The Bedrock pipeline as NetherNet carries it. Only the provider passes a reporter, builtin
     * signalling has nobody to tell how a join went.
     */
    private ChannelHandler netherNetInitializer(@Nullable GameOutcomeReporter outcomes) {
        return new NetherNetServerInitializer(NetworkConstants.CODEC.getRaknetProtocolVersion(), log.isDebugEnabled(),
            outcomes) {
            @Override
            protected void initSession(BedrockServerSession session) {
                Network.this.initSession(session);
            }
        };
    }

    /**
     * Registers with the provider, which then admits players onto a port of its own. A provider
     * that cannot be reached leaves the rest of the server alone, the same way signalling does.
     */
    private @Nullable NetherNetProvider startProvider(NetherNetSettings settings, InetSocketAddress address,
                                                      int udpPort) {
        if (udpPort <= 0) {
            log.error("NetherNet provider registration needs a fixed nethernet.udpPort, "
                + "no players will arrive through it");
            return null;
        }
        NetherNetProvider provider = new NetherNetProvider(this.server, this::netherNetInitializer);
        try {
            provider.start(settings, address, udpPort);
            return provider;
        } catch (Throwable t) {
            provider.close();
            log.error("Unable to register with the NetherNet provider, no players will arrive through it", t);
            return null;
        }
    }

    /**
     * The port the provider hands out. It must be fixed, so the listener port stands in when
     * nothing else holds its UDP side.
     */
    private int providerPort(InetSocketAddress listener, NetherNetSettings settings, int icePort,
                             boolean queryEnabled) {
        if (icePort > 0) {
            return icePort;
        }
        return queryEnabled ? 0 : listener.getPort();
    }

    /**
     * Loads the ICE and DTLS native built for this platform, and the identity clients pin.
     */
    private void initNative(NetherNetSettings settings) {
        try {
            LibDataChannelArchDetect.initialize();
            NetherNetLogging.setNativeLogLevel(settings.nativeLogLevel());
            ServerIdentityProvider.identity(this.server);
        } catch (Throwable t) {
            throw new IllegalStateException("Unable to initialise NetherNet. The native ICE and DTLS library "
                + "may be missing for this platform", t);
        }
    }

    private NetherNetHTTPServerSignaling buildSignaling(NetherNetSettings settings, InetSocketAddress address, int icePort,
                                                  boolean iceOnListenerPort, boolean serveHttp) {
        try {
            OperatorIdentity identity = ServerIdentityProvider.identity(this.server);
            log.debug("NetherNet identifies this operator to players as {}", ServerIdentityProvider.domain(this.server));

            IpRangeSet trustedProxies = TrustedProxies.parse(settings.trustedProxies());
            // ok so STUN asks from the ICE port, without a fixed one there is nothing to discover
            boolean fixedIcePort = icePort > 0 || iceOnListenerPort;
            List<String> stunServers = stunServers(settings, fixedIcePort);
            Set<String> advertised = advertisedAddresses(address, settings, !stunServers.isEmpty());

            return new NetherNetHTTPServerSignaling.Builder()
                .setIdentity(identity)
                .setServeHttp(serveHttp)
                .setForwardedForProxies(trustedProxies)
                .setProxyProtocolProxies(settings.proxyProtocol() ? trustedProxies : IpRangeSet.empty())
                .setAdvertisedAddresses(advertised)
                .setStunServers(stunServers)
                // A dedicated media port is handed to the channel as its ICE address instead
                .setIceOnLocalPort(icePort <= 0 && iceOnListenerPort)
                .setTokenTrust(TokenTrust.ANY)
                .setMotdProvider((host, peer, client) -> Network.this.advertisement())
                .setPlayerFilter((host, player) -> Network.this.acceptsConnections() ? null : JoinRefusal.FULL)
                .build();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to configure NetherNet signalling", e);
        }
    }

    /**
     * Query rides its own datagram channel: the listener port is TCP for signalling, so its UDP
     * side is free.
     */
    private @Nullable Channel bindQuery(InetSocketAddress address) {
        if (!this.server.getSettings().networkSettings().enableQuery()) {
            return null;
        }
        return new Bootstrap()
            .group(this.eventLoopGroup)
            .channel(NioDatagramChannel.class)
            .handler(new ChannelInitializer<>() {
                @Override
                protected void initChannel(Channel channel) {
                    channel.pipeline()
                        .addLast("queryPacketCodec", new QueryPacketCodec())
                        .addLast("queryPacketHandler", new QueryPacketHandler(
                            sender -> Network.this.server.getQueryInformation()));
                }
            })
            .bind(address)
            .syncUninterruptibly()
            .channel();
    }

    private void initSession(BedrockServerSession session) {
        session.getPeer().getChannel().pipeline().addAfter(
            BedrockPacketCodec.NAME,
            "badPacketHandler",
            new BadPacketHandler(session)
        );
        session.getPeer().getChannel().pipeline().addAfter(
            BedrockPacketCodec.NAME,
            SharedPacketEncoder.NAME,
            new SharedPacketEncoder()
        );
        if (session.getPeer().getChannel().pipeline().get(BedrockBatchEncoder.NAME) != null) {
            session.getPeer().getChannel().pipeline().replace(
                BedrockBatchEncoder.NAME,
                BedrockBatchEncoder.NAME,
                new FlatBatchEncoder()
            );
        }

        final InetSocketAddress address = (InetSocketAddress) session.getSocketAddress();
        if (this.getState() == NetworkState.STARTING || this.getState() == NetworkState.STOPPING) {
            return;
        }
        if (isAddressBlocked(address)) {
            session.close("Your IP address has been blocked by this server!");
            return;
        }

        session.setCodec(NetworkConstants.CODEC);
        final NetworkSettings networkSettings = this.server.getSettings().networkSettings();
        final PlayerSessionHolder holder = new PlayerSessionHolder(session, networkSettings.rateLimitSettings());
        session.setPacketHandler(new NetworkPacketHandler(this.server, holder));
        holder.startLoginDeadline(networkSettings.loginTimeoutSeconds());
        final Channel sessionChannel = session.getPeer().getChannel();
        this.sessionMap.put(address, session);
        if (this.botnetDetector != null) {
            this.botnetDetector.registerSession(address);
        }
        sessionChannel.closeFuture().addListener(future -> {
            if (this.botnetDetector != null) {
                this.botnetDetector.unregisterSession(address);
            }
            if (!this.sessionMap.remove(address, session)) {
                this.sessionMap.values().remove(session);
            }
        });
    }

    /**
     * The configured STUN and TURN servers, as one entry carrying every URL. Credentials belong in
     * the URL, which is the only place the configuration has to put them.
     */
    private static List<URI> iceServers(NetherNetSettings settings) {
        List<String> urls = settings.iceServers();
        if (urls.isEmpty()) {
            return List.of();
        }
        return new IceServerInfo.Builder().setUrls(List.copyOf(urls)).build().toUris();
    }

    /**
     * The STUN servers asked for this machine's public address, which then goes into every answer.
     * Advertised addresses already say what they would find, and the signalling refuses both.
     */
    private static List<String> stunServers(NetherNetSettings settings, boolean fixedIcePort) {
        List<String> servers = settings.stunServers().stream()
            .map(String::trim)
            .filter(server -> !server.isEmpty())
            .distinct()
            .toList();
        if (servers.isEmpty() || !settings.advertiseAddresses().isEmpty()) {
            return List.of();
        }
        if (!fixedIcePort) {
            log.debug("NetherNet STUN discovery is off, as ICE has no fixed UDP port to ask from. "
                + "Set network-settings.nethernet.udpPort to enable it");
            return List.of();
        }
        return servers;
    }

    /**
     * The addresses clients are told to connect to. Falling back to the bind address keeps a server
     * bound to one public address from offering the internal addresses of its machine, unless STUN
     * discovery is on, which finds better ones.
     */
    private static Set<String> advertisedAddresses(InetSocketAddress address, NetherNetSettings settings,
                                                   boolean stunDiscovery) {
        if (!settings.advertiseAddresses().isEmpty()) {
            return Set.copyOf(settings.advertiseAddresses());
        }
        if (stunDiscovery) {
            return Set.of();
        }
        InetAddress bound = address.getAddress();
        if (bound == null || bound.isAnyLocalAddress()) {
            return Set.of();
        }
        return Set.of(bound.getHostAddress());
    }

    private int icePort(InetSocketAddress listener, NetherNetSettings settings) {
        int port = settings.udpPort();
        if (port == listener.getPort()) {
            return 0;
        }
        return Math.max(port, 0);
    }

    record NetWorkStatisticData(long upload, long download, long sampledAtNanos) {
    }

    record NetWorkStatisticWindow(@Nullable NetWorkStatisticData previous, @Nullable NetWorkStatisticData latest) {
        static final NetWorkStatisticWindow EMPTY = new NetWorkStatisticWindow(null, null);

        NetWorkStatisticWindow next(NetWorkStatisticData sample) {
            return new NetWorkStatisticWindow(latest, sample);
        }

        double bytesPerSecond(ToLongFunction<NetWorkStatisticData> counter) {
            if (previous == null || latest == null) {
                return 0;
            }
            long elapsedNanos = latest.sampledAtNanos() - previous.sampledAtNanos();
            if (elapsedNanos <= 0) {
                return 0;
            }
            // Counters restart when an interface is reset, which would otherwise show as a negative rate
            long bytes = Math.max(0, counter.applyAsLong(latest) - counter.applyAsLong(previous));
            return bytes * 1_000_000_000d / elapsedNanos;
        }
    }

    public void shutdown() {
        if (this.provider != null) {
            this.provider.close();
        }
        if (this.channel != null) {
            this.channel.close();
        }
        if (this.queryChannel != null) {
            this.queryChannel.close();
        }
        this.eventLoopGroup.shutdownGracefully();
        this.pong = null;
        this.sessionMap.clear();
        this.netWorkStatistics = NetWorkStatisticWindow.EMPTY;
    }

    public double getUpload() {
        return netWorkStatistics.bytesPerSecond(NetWorkStatisticData::upload);
    }

    public double getDownload() {
        return netWorkStatistics.bytesPerSecond(NetWorkStatisticData::download);
    }

    public void resetStatistics() {
        List<NetworkIF> networkInterfaces = this.getHardWareNetworkInterfaces();
        if (networkInterfaces == null) {
            // Still loading: a (0, 0) sample would make the next rate the host's whole byte count since boot
            return;
        }
        long upload = 0;
        long download = 0;
        for (var networkIF : networkInterfaces) {
            networkIF.updateAttributes();
            upload += networkIF.getBytesSent();
            download += networkIF.getBytesRecv();
        }
        this.netWorkStatistics = this.netWorkStatistics.next(new NetWorkStatisticData(upload, download, System.nanoTime()));
    }

    /**
     * process tick for all network interfaces.
     */
    public void processInterfaces() {
        try {
            this.process();
        } catch (Exception e) {
            log.error(this.server.getLanguage().tr("nukkit.server.networkError", this.getClass().getName(), Utils.getExceptionMessage(e)), e);
        }
    }

    public Server getServer() {
        return server;
    }

    public @Nullable List<NetworkIF> getHardWareNetworkInterfaces() {
        return hardWareNetworkInterfaces.get();
    }


    /**
     * Get network latency for specific player.
     *
     * @param player the player
     * @return the network latency
     */
    public int getNetworkLatency(Player player) {
        return -1;
    }

    @Override
    public NetworkPressure getNetworkPressure(Player player) {
        return NetworkPressure.UNKNOWN;
    }

    /**
     * Block an address forever.
     *
     * @param address the address
     */
    public void blockAddress(InetAddress address) {
        blockIpMap.put(address, LocalDateTime.of(9999, 1, 1, 0, 0));
    }

    /**
     * Block an address.
     *
     * @param address the address
     * @param timeout the timeout,unit millisecond
     */
    public void blockAddress(InetAddress address, int timeout) {
        blockIpMap.put(address, LocalDateTime.now().plus(timeout, ChronoUnit.MILLIS));
    }

    /**
     * Recover an address of banned.
     *
     * @param address the address
     */
    public void unblockAddress(InetAddress address) {
        blockIpMap.remove(address);
    }

    /**
     * Get a session of player.
     *
     * @param address the address of session
     * @return the session
     */
    public BedrockServerSession getSession(InetSocketAddress address) {
        return this.sessionMap.get(address);
    }

    /**
     * Replace session address.
     * <p>
     * handle a scenario that the player from proxy
     *
     * @param oldAddress the old address
     * @param newAddress the new address,usually the IP of the proxy
     * @param newSession original session
     */
    @Override
    public void replaceSessionAddress(InetSocketAddress oldAddress, InetSocketAddress newAddress, BedrockServerSession newSession) {
        if (!this.sessionMap.containsKey(oldAddress))
            return;

        if (isAddressBlocked(newAddress))
            return;

        onSessionDisconnect(oldAddress);
        this.sessionMap.put(newAddress, newSession);
    }

    /**
     * whether the address is blocked
     */
    public boolean isAddressBlocked(InetSocketAddress address) {
        InetAddress inetAddress = address.getAddress();
        if (inetAddress == null) {
            return false;
        }
        LocalDateTime until = this.blockIpMap.get(inetAddress);
        if (until == null) {
            return false;
        }
        if (LocalDateTime.now().isBefore(until)) {
            return true;
        }
        this.blockIpMap.remove(inetAddress, until);
        return false;
    }

    /**
     * A function of tick for network session
     */
    public void process() {
        if (botnetDetector != null) {
            var bns = server.getSettings().networkSettings().botnetSettings();
            botnetDetector.tick().ifPresent(report -> {
                ServerBotnetAttackEvent event = new ServerBotnetAttackEvent(
                    report, bns.autoBlock(), bns.autoBlockDurationSeconds());
                server.getPluginManager().callEvent(event);
                if (event.isAutoBlock()) {
                    long durationMs = Math.min((long) event.getBlockDurationSeconds() * 1000L, Integer.MAX_VALUE);
                    for (var ip : event.getSuspiciousAddresses()) {
                        blockAddress(ip, (int) durationMs);
                    }
                }
            });
        }
    }

    /**
     * call on session disconnect.
     */
    public void onSessionDisconnect(InetSocketAddress address) {
        this.sessionMap.remove(address);
    }

    /**
     * Gets the advertisement clients read before they connect.
     */
    public BedrockPong getPong() {
        return pong;
    }

    @Override
    public void updatePong(BedrockPong pong) {
        this.pong = pong;
        if (this.signaling != null) {
            this.signaling.setAdvertisementData(this.advertisement());
        }
    }

    @Override
    public boolean acceptsConnections() {
        return this.state != NetworkState.STARTING && this.state != NetworkState.STOPPING;
    }

    @Override
    public CompletableFuture<String> acceptOffer(String networkId, String offer, InetSocketAddress clientAddress) {
        NetherNetHTTPServerSignaling signaling = this.signaling;
        if (signaling == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("NetherNet is not bound"));
        }
        return signaling.acceptOffer(networkId, offer, clientAddress, null, null);
    }

    /**
     * The status document a client reads before it offers. Built per request, so plugins that
     * rewrite the MOTD through {@link #updatePong(BedrockPong)} are reflected immediately.
     */
    @Override
    public PongData advertisement() {
        BedrockPong current = this.pong;
        if (current == null) {
            return PongData.DEFAULT;
        }
        return new PongData.Builder()
            .setServerName(current.motd())
            .setProtocol(current.protocolVersion())
            .setVersion(current.version())
            .setLevelName(current.subMotd())
            .setPlayerCount(current.playerCount())
            .setMaxPlayerCount(current.maximumPlayerCount())
            .setGameType(gameType(current.gameType()))
            .setOnlineAuth(this.server.getSettings().baseSettings().xboxAuth())
            // Offline mode means the server signs its own chains rather than the auth service
            .setSelfSignedAuth(!this.server.getSettings().baseSettings().xboxAuth())
            .build();
    }

    private static int gameType(String name) {
        if (name == null) {
            return GAME_TYPE_SURVIVAL;
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "creative" -> GAME_TYPE_CREATIVE;
            case "adventure" -> GAME_TYPE_ADVENTURE;
            default -> GAME_TYPE_SURVIVAL;
        };
    }
}
