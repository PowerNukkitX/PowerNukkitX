package org.powertodium.server.net;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannelFactory;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChildChannel;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetHTTPServerSignaling;
import org.cloudburstmc.netty.channel.nethernet.signaling.PongData;
import org.cloudburstmc.netty.util.nethernet.OperatorIdentity;
import org.powertodium.protocol.BedrockPacketHeader;
import org.powertodium.protocol.BedrockProtocolProfile;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
/** NetherNet listener backed by CloudburstMC's Netty/WebRTC implementation. */
public final class NetherNetTransport implements AutoCloseable {
    private static final Logger LOG=Logger.getLogger("PowerTodiumX/NetherNet");
    private final NioEventLoopGroup boss=new NioEventLoopGroup(1);
    private final NioEventLoopGroup workers=new NioEventLoopGroup();
    private final AtomicBoolean closed=new AtomicBoolean();
    private Channel server;
    public void bind(InetSocketAddress address,String name,int maxPlayers,Path identityPem) throws Exception {
        OperatorIdentity identity=OperatorIdentity.fromPemOrCreate(identityPem.toFile(),"PowerTodiumX");
        PongData status=new PongData.Builder().setServerName(name)
                .setProtocol(BedrockProtocolProfile.PROTOCOL_VERSION)
                .setVersion(BedrockProtocolProfile.GAME_VERSION).setLevelName("Bedrock level")
                .setGameType(0).setPlayerCount(0).setMaxPlayerCount(maxPlayers)
                .setTransportLayer(2).setConnectionType(4).setOnlineAuth(true).build();
        NetherNetHTTPServerSignaling signaling=new NetherNetHTTPServerSignaling.Builder()
                .setIdentity(identity).setMotd(status)
                .setMaxConnectionsPerAddress(Math.max(8,maxPlayers*2)).build();
        ServerBootstrap bootstrap=new ServerBootstrap().group(boss,workers)
                .channelFactory(NetherNetChannelFactory.server(signaling))
                .option(ChannelOption.SO_REUSEADDR,true)
                .childHandler(new ChannelInitializer<NetherNetChildChannel>() {
                    @Override protected void initChannel(NetherNetChildChannel ch) {
                        ch.pipeline().addLast("bedrock-ingress",new SimpleChannelInboundHandler<ByteBuf>() {
                            @Override protected void channelRead0(io.netty.channel.ChannelHandlerContext ctx,ByteBuf packet) {
                                try {
                                    int id=BedrockPacketHeader.readPacketId(packet);
                                    String type=BedrockProtocolProfile.PacketIds.CORE_NAMES.getOrDefault(id,"UnknownPacket");
                                    LOG.info("Bedrock packet id="+id+" ("+type+"), bytes="+packet.readableBytes());
                                } catch (IllegalArgumentException malformed) {
                                    LOG.log(Level.WARNING,"Malformed Bedrock packet header",malformed);
                                    ctx.close();
                                }
                            }
                            @Override public void channelActive(io.netty.channel.ChannelHandlerContext ctx) throws Exception {
                                LOG.info("NetherNet channels active: "+ctx.channel().remoteAddress());
                                super.channelActive(ctx);
                            }
                            @Override public void exceptionCaught(io.netty.channel.ChannelHandlerContext ctx,Throwable cause) {
                                LOG.log(Level.WARNING,"NetherNet child channel failed",cause); ctx.close();
                            }
                        });
                    }
                });
        server=bootstrap.bind(address).sync().channel();
        LOG.info("NetherNet bound at "+address+" for Bedrock "+BedrockProtocolProfile.GAME_VERSION
                +" / protocol "+BedrockProtocolProfile.PROTOCOL_VERSION);
    }
    public void awaitClose() throws InterruptedException {
        if(server==null) throw new IllegalStateException("NetherNet has not been bound");
        server.closeFuture().sync();
    }
    @Override public void close() {
        if(!closed.compareAndSet(false,true)) return;
        if(server!=null) server.close().syncUninterruptibly();
        boss.shutdownGracefully().syncUninterruptibly();
        workers.shutdownGracefully().syncUninterruptibly();
    }
}
