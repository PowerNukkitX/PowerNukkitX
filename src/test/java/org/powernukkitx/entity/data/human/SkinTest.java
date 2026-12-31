package org.powernukkitx.entity.data.human;

import org.cloudburstmc.protocol.bedrock.data.payload.skin.AnimatedImageData;
import org.cloudburstmc.protocol.bedrock.data.payload.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.data.payload.skin.SkinImage;
import org.cloudburstmc.protocol.bedrock.data.skin.ImageData;
import org.jose4j.jwt.JwtClaims;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.powernukkitx.network.process.auth.ClientSkinData;
import org.powernukkitx.utils.SkinConverter;
import org.powernukkitx.utils.SkinUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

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
    void acceptsPersonaLoginWithTintedPiece() {
        JwtClaims claims = loginClaims(128);
        claims.setClaim("PersonaSkin", true);
        claims.setClaim("PersonaPieces", List.of(Map.of(
                "PieceId", "test-hair", "PieceType", "persona_hair", "PackId", "test-pack",
                "IsDefault", false, "ProductId", "test-product")));
        claims.setClaim("PieceTintColors", List.of(Map.of(
                "PieceType", "persona_hair", "Colors", List.of("#ff663300"))));

        var skin = ClientSkinData.readSkin(claims);

        Assertions.assertNotNull(skin);
        Assertions.assertTrue(skin.isPersona());
        Assertions.assertEquals(1, skin.getPersonaPieces().size());
        Assertions.assertEquals(1, skin.getTintColors().size());
        Assertions.assertTrue(SkinUtils.isValid(skin));
    }

    @Test
    void acceptsPremiumLoginWith256PixelSkinAndCape() {
        JwtClaims claims = loginClaims(256);
        claims.setClaim("PremiumSkin", true);
        claims.setClaim("CapeImageWidth", 64);
        claims.setClaim("CapeImageHeight", 32);
        claims.setClaim("CapeData", Base64.getEncoder().encodeToString(new byte[64 * 32 * 4]));

        var skin = ClientSkinData.readSkin(claims);

        Assertions.assertNotNull(skin);
        Assertions.assertTrue(skin.isPremium());
        Assertions.assertEquals(256, skin.getSkinData().getWidth());
        Assertions.assertEquals(64, skin.getCapeData().getWidth());
        Assertions.assertTrue(SkinUtils.isValid(skin));
    }

    private static JwtClaims loginClaims(int size) {
        JwtClaims claims = new JwtClaims();
        claims.setClaim("SkinId", "test-skin");
        claims.setClaim("SkinImageWidth", size);
        claims.setClaim("SkinImageHeight", size);
        claims.setClaim("SkinData", Base64.getEncoder().encodeToString(new byte[size * size * 4]));
        String patch = "{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}";
        claims.setClaim("SkinResourcePatch", Base64.getEncoder().encodeToString(patch.getBytes(StandardCharsets.UTF_8)));
        return claims;
    }

    @Test
    void validatesSkinDimensionBoundary() {
        Assertions.assertTrue(SkinUtils.isValid(protocolSkin()));
        Assertions.assertTrue(SkinUtils.isValid(protocolSkin(256, 256)));
        Assertions.assertFalse(SkinUtils.isValid(protocolSkin(512, 64)));
        Assertions.assertFalse(SkinUtils.isValid(protocolSkin(64, 512)));
    }

    @Test
    void rejectsOversizedAnimatedImagesBeforeAndAfterConversion() {
        SerializedSkin skin = SkinConverter.toSerializedSkin(protocolSkin(), true);
        AnimatedImageData animation = new AnimatedImageData();
        animation.setSkinImage(new SkinImage(512, 512, new byte[512 * 512 * 4]));
        animation.setAnimatedTextureType(org.cloudburstmc.protocol.bedrock.data.payload.skin.AnimatedTextureType.FACE);
        skin.getAnimatedImageData().add(animation);

        Assertions.assertFalse(SkinUtils.hasValidImages(skin));
        Assertions.assertFalse(SkinUtils.isValid(SkinConverter.fromSerializedSkin(skin)));
    }
    @Test
    void validatesSkinAndCapeBeforeAndAfterConversion() {
        SerializedSkin skin = SkinConverter.toSerializedSkin(protocolSkin(256, 256), true);
        assertImagesValid(skin, true);
        skin.setCapeImageData(new SkinImage(64, 32, new byte[64 * 32 * 4]));
        assertImagesValid(skin, true);
        skin.setCapeImageData(new SkinImage(257, 1, new byte[257 * 4]));
        assertImagesValid(skin, false);
        skin.setCapeImageData(new SkinImage(64, 32, new byte[4]));
        assertImagesValid(skin, false);
        skin.setCapeImageData(new SkinImage(0, 0, new byte[0]));
        skin.setImageData(new SkinImage(128, 128, new byte[64 * 64 * 4]));
        assertImagesValid(skin, false);
    }

    private static void assertImagesValid(SerializedSkin skin, boolean expected) {
        Assertions.assertEquals(expected, SkinUtils.hasValidImages(skin));
        Assertions.assertEquals(expected, SkinUtils.isValid(SkinConverter.fromSerializedSkin(skin)));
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
