package org.powernukkitx.network.compression;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import org.cloudburstmc.protocol.common.util.Zlib;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Synthetic batches on one IO thread; use {@code -prof gc} for JVM allocation measurements.
 * Includes both block-like data and high-entropy input. This measures compression, not server TPS.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 2, time = 1)
@Measurement(iterations = 3, time = 1)
@Fork(1)
public class ZstdCompressionBenchmark {
    @Param({"256", "32768", "262144"})
    public int size;
    @Param({"blocks", "random"})
    public String data;

    private EmbeddedChannel channel;
    private ChannelHandlerContext context;
    private ZstdCompression zstd;
    private SizedZlibCompression zlib;
    private LibdeflateZlibCompression libdeflate;
    private ByteBuf[] batches;
    private int index;

    /** Allocate inputs and one reusable stream per simulated connection. */
    @Setup
    public void setup() {
        this.channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
        this.context = this.channel.pipeline().firstContext();
        this.zstd = new ZstdCompression(1 << 20);
        this.zlib = new SizedZlibCompression(Zlib.RAW);
        this.zlib.setLevel(4);
        this.libdeflate = new LibdeflateZlibCompression(Zlib.RAW);
        this.libdeflate.setLevel(4);
        this.batches = new ByteBuf[64];
        Random random = new Random(421);
        for (int batch = 0; batch < this.batches.length; batch++) {
            byte[] bytes = new byte[this.size];
            random.nextBytes(bytes);
            if (this.data.equals("blocks")) {
                for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) ((i / 64 + batch) % 17);
            }
            this.batches[batch] = this.context.alloc().directBuffer(bytes.length).writeBytes(bytes);
        }
    }

    /** Measure the continuous stream with a flush at every batch boundary. */
    @Benchmark
    public int zstd() {
        ByteBuf output = this.zstd.encode(this.context, this.batches[this.index++ & 63]);
        try {
            return output.readableBytes();
        } finally {
            output.release();
        }
    }

    /** Measure the existing per-batch raw-deflate implementation at the default level. */
    @Benchmark
    public int zlib() throws Exception {
        ByteBuf output = this.zlib.encode(this.context, this.batches[this.index++ & 63].duplicate());
        try {
            return output.readableBytes();
        } finally {
            output.release();
        }
    }

    /** Measure provider 3, including its Java fallback on platforms without libdeflate. */
    @Benchmark
    public int libdeflate() throws Exception {
        ByteBuf output = this.libdeflate.encode(this.context, this.batches[this.index++ & 63].duplicate());
        try {
            return output.readableBytes();
        } finally {
            output.release();
        }
    }

    /** Release all pooled input buffers and both native streaming contexts. */
    @TearDown
    public void teardown() {
        this.zstd.close();
        for (ByteBuf batch : this.batches) batch.release();
        this.channel.finishAndReleaseAll();
    }
}
