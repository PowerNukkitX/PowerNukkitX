package org.powertodium.protocol;
import io.netty.buffer.ByteBuf;
/** Reads the unsigned VarInt packet ID from a de-framed Bedrock packet. */
public final class BedrockPacketHeader {
    private BedrockPacketHeader() {}
    public static int readPacketId(ByteBuf input) {
        ByteBuf buffer=input.duplicate(); int value=0, shift=0;
        while (shift<35) {
            if (!buffer.isReadable()) throw new IllegalArgumentException("Truncated Bedrock packet ID");
            int b=buffer.readUnsignedByte(); value|=(b&0x7f)<<shift;
            if ((b&0x80)==0) return value;
            shift+=7;
        }
        throw new IllegalArgumentException("Bedrock packet ID VarInt is too long");
    }
}
