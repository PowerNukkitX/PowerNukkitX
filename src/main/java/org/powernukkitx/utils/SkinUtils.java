package org.powernukkitx.utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.protocol.bedrock.data.payload.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.data.payload.skin.SkinImage;
import org.cloudburstmc.protocol.bedrock.data.skin.ImageData;
import org.cloudburstmc.protocol.bedrock.data.skin.Skin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@UtilityClass
public class SkinUtils {

    /** Largest accepted skin or cape dimension in pixels. */
    public static final int MAX_SKIN_DIMENSION = 256;

    public SerializedImage getImage(JsonObject token, String name) {
        if (token.has(name + "Data")) {
            byte[] skinImage = Base64.getDecoder().decode(token.get(name + "Data").getAsString());
            if (token.has(name + "ImageHeight") && token.has(name + "ImageWidth")) {
                int width = token.get(name + "ImageWidth").getAsInt();
                int height = token.get(name + "ImageHeight").getAsInt();
                return new SerializedImage(width, height, skinImage);
            } else {
                return SerializedImage.fromLegacy(skinImage);
            }
        }
        return SerializedImage.EMPTY;
    }

    public PersonaPiece getPersonaPiece(JsonObject object) {
        String pieceId = object.get("PieceId").getAsString();
        String pieceType = object.get("PieceType").getAsString();
        String packId = object.get("PackId").getAsString();
        boolean isDefault = object.get("IsDefault").getAsBoolean();
        String productId = object.get("ProductId").getAsString();
        return new PersonaPiece(pieceId, pieceType, packId, isDefault, productId);
    }

    public PersonaPieceTint getTint(JsonObject object) {
        String pieceType = object.get("PieceType").getAsString();
        List<String> colors = new ArrayList<>();
        for (JsonElement element : object.get("Colors").getAsJsonArray()) {
            colors.add(element.getAsString()); // remove #
        }
        return new PersonaPieceTint(pieceType, colors);
    }

    /**
     * Checks the RGBA images before converting a skin update.
     * @param skin decoded packet skin, possibly absent
     * @return true for a complete skin image and an absent, empty, or complete cape
     */
    public boolean hasValidImages(@Nullable SerializedSkin skin) {
        if (skin == null || skin.getImageData() == null) {
            return false;
        }
        SkinImage image = skin.getImageData();
        SkinImage cape = skin.getCapeImageData();
        if (!validSkinImage(image.getWidth(), image.getHeight(), image.getImageBytes()) ||
                (cape != null && !validCapeImage(cape.getWidth(), cape.getHeight(), cape.getImageBytes()))) {
            return false;
        }
        for (var animation : skin.getAnimatedImageData()) {
            SkinImage animationImage = animation.getSkinImage();
            if (animationImage == null || !validImage(animationImage.getWidth(), animationImage.getHeight(), animationImage.getImageBytes())) {
                return false;
            }
        }
        return true;
    }

    private boolean validSkinImage(int width, int height, byte[] bytes) {
        return width >= 32 && height >= 32 && validImage(width, height, bytes) &&
                bytes.length >= Skin.SINGLE_SKIN_SIZE;
    }

    private boolean validCapeImage(int width, int height, byte[] bytes) {
        return (width == 0 && height == 0 && bytes != null && bytes.length == 0) ||
                validImage(width, height, bytes);
    }

    private boolean validImage(int width, int height, byte[] bytes) {
        return width > 0 && width <= MAX_SKIN_DIMENSION && height > 0 && height <= MAX_SKIN_DIMENSION &&
                bytes != null && bytes.length == width * height * 4;
    }

    public boolean isValid(Skin skin) {
        ImageData image = skin.getSkinData();
        ImageData cape = skin.getCapeData();
        if (skin.getAnimations() != null) {
            for (var animation : skin.getAnimations()) {
                ImageData animationImage = animation.getImage();
                if (animationImage == null || !validImage(animationImage.getWidth(), animationImage.getHeight(), animationImage.getImage())) {
                    return false;
                }
            }
        }
        return skin.getSkinId() != null && !skin.getSkinId().trim().isEmpty() && skin.getSkinId().length() < 100 &&
                image != null && validSkinImage(image.getWidth(), image.getHeight(), image.getImage()) &&
                (cape == null || validCapeImage(cape.getWidth(), cape.getHeight(), cape.getImage())) &&
                (skin.getPlayFabId() == null || skin.getPlayFabId().length() < 100) &&
                (skin.getCapeId() == null || skin.getCapeId().length() < 100) &&
                (skin.getSkinColor() == null || skin.getSkinColor().length() < 100) &&
                (skin.getArmSize() == null || skin.getArmSize().length() < 100) &&
                (skin.getFullSkinId() == null || skin.getFullSkinId().length() < 200) &&
                (skin.getGeometryDataEngineVersion() == null || skin.getGeometryDataEngineVersion().length() < 100) &&
                (skin.getAnimationData() == null || skin.getAnimationData().length() < 1000) &&
                skin.getAnimations().size() <= 100 &&
                skin.getPersonaPieces().size() <= 100 &&
                skin.getTintColors().size() <= 100 && isValidResourcePatch(skin.getSkinResourcePatch());
    }

    public boolean isValidResourcePatch(String skinResourcePatch) {
        if (skinResourcePatch == null || skinResourcePatch.length() > 1000) {
            return false;
        }
        try {
            JsonObject object = Utils.GSON.fromJson(skinResourcePatch, JsonObject.class);
            JsonObject geometry = object.getAsJsonObject("geometry");
            return geometry.has("default") && geometry.get("default").isJsonPrimitive() && geometry.get("default").getAsJsonPrimitive().isString();
        } catch (ClassCastException | NullPointerException | JsonSyntaxException e) {
            return false;
        }
    }

    public static String convertGeometryName(String geometryName) {
        return "{\"geometry\" : {\"default\" : \"" + geometryName + "\"}}";
    }
}
