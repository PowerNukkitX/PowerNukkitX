package org.powernukkitx.entity.data.human;

import org.cloudburstmc.protocol.bedrock.data.payload.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.data.skin.ImageData;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.powernukkitx.utils.SkinConverter;
import org.powernukkitx.utils.SkinUtils;

import java.util.List;

class SkinTest {

    private static org.cloudburstmc.protocol.bedrock.data.skin.Skin protocolSkin() {
        return protocolSkin(64, 64);
    }

    private static org.cloudburstmc.protocol.bedrock.data.skin.Skin protocolSkin(int width, int height) {
        return org.cloudburstmc.protocol.bedrock.data.skin.Skin.builder()
            .skinId("Standard_Custom")
            .playFabId("")
            .geometryName("")
            .skinResourcePatch("{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}")
            .skinData(ImageData.of(width, height, new byte[width * height * 4]))
            .animations(List.of())
            .capeData(ImageData.EMPTY)
            .geometryData("")
            .animationData("")
            .capeId("")
            .fullSkinId("Standard_Custom")
            .armSize("wide")
            .skinColor("#0")
            .personaPieces(List.of())
            .tintColors(List.of())
            .geometryDataEngineVersion("")
            .build();
    }

    @Test
    void validatesSkinDimensionBoundary() {
        Assertions.assertTrue(SkinUtils.isValid(protocolSkin()));
        Assertions.assertTrue(SkinUtils.isValid(protocolSkin(256, 256)));
        Assertions.assertFalse(SkinUtils.isValid(protocolSkin(512, 64)));
        Assertions.assertFalse(SkinUtils.isValid(protocolSkin(64, 512)));
    }

    @Test
    void convertsOnceWhileTrustStaysTheSame() {
        Skin skin = new Skin(protocolSkin(), true);

        SerializedSkin first = skin.toSerializedSkin();

        Assertions.assertSame(first, skin.toSerializedSkin());
        Assertions.assertEquals(SkinConverter.toSerializedSkin(skin.getSkin(), true), first);
    }

    @Test
    void convertsAgainWhenTrustChanges() {
        Skin skin = new Skin(protocolSkin(), true);
        SerializedSkin trusted = skin.toSerializedSkin();

        skin.setTrusted(false);
        SerializedSkin untrusted = skin.toSerializedSkin();

        Assertions.assertNotSame(trusted, untrusted);
        Assertions.assertEquals(SkinConverter.toSerializedSkin(skin.getSkin(), false), untrusted);
    }
}
