package org.powernukkitx.network.codec;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.cloudburstmc.protocol.bedrock.codec.v898.serializer.ClientboundDataStoreSerializer_v898;
import org.cloudburstmc.protocol.bedrock.data.ddui.DataStoreChange;
import org.cloudburstmc.protocol.bedrock.data.ddui.DataStoreRemoval;
import org.cloudburstmc.protocol.bedrock.data.ddui.DynamicValue;
import org.cloudburstmc.protocol.bedrock.data.ddui.DynamicValueType;
import org.cloudburstmc.protocol.common.util.VarInts;

/**
 * Encodes protocol 2259 variable changes as primitive variants rather than legacy DynamicValue trees.
 */
public final class ClientboundDataStoreSerializer extends ClientboundDataStoreSerializer_v898 {

    public static final ClientboundDataStoreSerializer INSTANCE = new ClientboundDataStoreSerializer();

    private ClientboundDataStoreSerializer() {}

    @Override
    protected void writeDataStoreChange(ByteBuf buffer, BedrockCodecHelper helper, DataStoreChange change) {
        helper.writeString(buffer, change.getVariableName());
        buffer.writeIntLE(change.getUpdateCount());
        DynamicValue value = change.getTheNewPropertyValue();
        switch (value.getType()) {
            case INTEGER, NUMBER -> {
                VarInts.writeUnsignedInt(buffer, 0);
                buffer.writeDoubleLE(((Number) value.getValue()).doubleValue());
            }
            case BOOLEAN -> {
                VarInts.writeUnsignedInt(buffer, 1);
                buffer.writeBoolean((boolean) value.getValue());
            }
            case STRING -> {
                VarInts.writeUnsignedInt(buffer, 2);
                helper.writeString(buffer, (String) value.getValue());
            }
            default -> throw new IllegalArgumentException("DataStore variables must be primitive values");
        }
    }

    @Override
    protected DataStoreChange readDataStoreChange(ByteBuf buffer, BedrockCodecHelper helper) {
        DataStoreChange change = new DataStoreChange();
        change.setVariableName(helper.readStringMaxLen(buffer, 1000));
        change.setUpdateCount(buffer.readIntLE());
        DynamicValue value = switch (VarInts.readUnsignedInt(buffer)) {
            case 0 -> new DynamicValue(DynamicValueType.NUMBER, buffer.readDoubleLE());
            case 1 -> new DynamicValue(DynamicValueType.BOOLEAN, buffer.readBoolean());
            case 2 -> new DynamicValue(DynamicValueType.STRING, helper.readString(buffer));
            default -> throw new IllegalArgumentException("Unknown DataStore variable type");
        };
        change.setTheNewPropertyValue(value);
        return change;
    }

    @Override
    protected DataStoreRemoval readDataStoreRemoval(ByteBuf buffer, BedrockCodecHelper helper) {
        DataStoreRemoval removal = new DataStoreRemoval();
        removal.setDataStoreName(helper.readStringMaxLen(buffer, 1000));
        return removal;
    }
}
